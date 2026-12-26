package com.example.core

import android.content.ComponentCallbacks2
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class EngineSlot(val displayName: String, val estActiveMb: Int) {
    NONE("Unloaded", 0),
    BM25_RETRIEVER("BM25 Retriever", 28),
    EMBEDDING_MODEL("Semantic Embedder", 160),
    ONLINE_AI("Online Gemini AI", 14),
    LOCAL_GGUF_MODEL("Local GGUF", 420),
    LIBRARY_READER("Library Reader", 52),
    MAP_CANVAS("Topo Map Engine", 46),
    PACK_VERIFIER("SHA-256 Verifier", 18)
}

enum class LeasePhase {
    UNLOADED,
    LOADING,
    ACTIVE,
    DRAINING
}

data class LoadedModelState(
    val packId: String,
    val name: String,
    val filePath: String,
    val fileSizeMb: Int,
    val estRamMb: Int,
    val ggufVersion: Int,
    val architecture: String?,
    val quantization: String?,
    val tensorCount: Long,
    val fitsBudget: Boolean,
    val loadedAtMs: Long,
    val contextSize: Int = 0,
    val threads: Int = 0
)

data class GovernorEvent(
    val timestampMs: Long,
    val message: String
)

data class GovernorState(
    val activeSlot: EngineSlot = EngineSlot.NONE,
    val phase: LeasePhase = LeasePhase.UNLOADED,
    val warmSlots: Set<EngineSlot> = emptySet(),
    val strictMutualExclusion: Boolean = true,
    val estimatedEngineMb: Int = 0,
    val loadedModel: LoadedModelState? = null,
    val lastTrimLevel: String = "None",
    val evictionCount: Int = 0,
    val events: List<GovernorEvent> = emptyList()
)

/**
 * Mutex-guarded Single-Heavy-Engine lease governor mirroring Section 4 of the
 * Project NOMAD for Android architecture plan.
 */
class EngineGovernor(
    private val hardwareMonitor: HardwareMonitor
) {
    private val mutex = Mutex()
    private val _state = MutableStateFlow(
        GovernorState(
            strictMutualExclusion = hardwareMonitor.snapshot().tier.strictSingleEngine,
            events = listOf(
                GovernorEvent(System.currentTimeMillis(), "Governor initialized · Ready")
            )
        )
    )
    val state: StateFlow<GovernorState> = _state.asStateFlow()

    suspend fun acquire(slot: EngineSlot, reason: String) {
        mutex.withLock {
            val current = _state.value
            val strict = hardwareMonitor.snapshot().tier.strictSingleEngine
            val now = System.currentTimeMillis()
            val newEvents = ArrayDeque(current.events)

            if (current.activeSlot == slot && current.phase == LeasePhase.ACTIVE) {
                return
            }

            var evicted = current.evictionCount
            var nextModel = current.loadedModel
            val nextWarm = current.warmSlots.toMutableSet()

            if (strict && current.activeSlot != EngineSlot.NONE && current.activeSlot != slot) {
                evicted++
                if (current.activeSlot == EngineSlot.LOCAL_GGUF_MODEL) {
                    nextModel = null
                }
                newEvents.addFirst(
                    GovernorEvent(now, "Evicted ${current.activeSlot.displayName} (4GB mutex)")
                )
                nextWarm.clear()
            } else if (!strict && current.activeSlot != EngineSlot.NONE && current.activeSlot != slot) {
                nextWarm.add(current.activeSlot)
                if (nextWarm.size > 2) {
                    val dropped = nextWarm.first()
                    nextWarm.remove(dropped)
                    if (dropped == EngineSlot.LOCAL_GGUF_MODEL) nextModel = null
                    evicted++
                }
            }

            _state.value = current.copy(
                phase = LeasePhase.LOADING,
                strictMutualExclusion = strict
            )

            nextWarm.remove(slot)
            newEvents.addFirst(GovernorEvent(now, "Loaded ${slot.displayName} · $reason"))
            while (newEvents.size > 14) newEvents.removeLast()

            val activeMb = if (slot == EngineSlot.LOCAL_GGUF_MODEL && nextModel != null) {
                nextModel.estRamMb
            } else slot.estActiveMb
            val estMb = activeMb + nextWarm.sumOf { warm ->
                val warmBase = if (warm == EngineSlot.LOCAL_GGUF_MODEL && nextModel != null) nextModel.estRamMb else warm.estActiveMb
                (warmBase * 0.45f).toInt()
            }
            _state.value = GovernorState(
                activeSlot = slot,
                phase = LeasePhase.ACTIVE,
                warmSlots = nextWarm,
                strictMutualExclusion = strict,
                estimatedEngineMb = estMb,
                loadedModel = nextModel,
                lastTrimLevel = current.lastTrimLevel,
                evictionCount = evicted,
                events = newEvents.toList()
            )
        }
    }

    suspend fun loadGgufModel(model: LoadedModelState) {
        mutex.withLock {
            val current = _state.value
            val strict = hardwareMonitor.snapshot().tier.strictSingleEngine
            val now = System.currentTimeMillis()
            val newEvents = ArrayDeque(current.events)
            var evicted = current.evictionCount
            val nextWarm = current.warmSlots.toMutableSet()

            if (strict && current.activeSlot != EngineSlot.NONE && current.activeSlot != EngineSlot.LOCAL_GGUF_MODEL) {
                evicted++
                newEvents.addFirst(
                    GovernorEvent(now, "Evicted ${current.activeSlot.displayName} for GGUF lease")
                )
                nextWarm.clear()
            } else {
                nextWarm.remove(EngineSlot.LOCAL_GGUF_MODEL)
            }

            newEvents.addFirst(
                GovernorEvent(now, "Staged GGUF ${model.name} (${model.estRamMb} MB est.)")
            )
            while (newEvents.size > 14) newEvents.removeLast()

            _state.value = GovernorState(
                activeSlot = EngineSlot.LOCAL_GGUF_MODEL,
                phase = LeasePhase.ACTIVE,
                warmSlots = nextWarm,
                strictMutualExclusion = strict,
                estimatedEngineMb = model.estRamMb,
                loadedModel = model,
                lastTrimLevel = current.lastTrimLevel,
                evictionCount = evicted,
                events = newEvents.toList()
            )
        }
    }

    suspend fun unloadGgufModel() {
        mutex.withLock {
            val current = _state.value
            val model = current.loadedModel ?: return
            val now = System.currentTimeMillis()
            val newEvents = ArrayDeque(current.events)
            newEvents.addFirst(GovernorEvent(now, "Unloaded GGUF ${model.name}"))
            while (newEvents.size > 14) newEvents.removeLast()
            val nextWarm = current.warmSlots - EngineSlot.LOCAL_GGUF_MODEL
            val nextActive = if (current.activeSlot == EngineSlot.LOCAL_GGUF_MODEL) EngineSlot.NONE else current.activeSlot
            val nextPhase = if (nextActive == EngineSlot.NONE) LeasePhase.UNLOADED else current.phase
            System.gc()
            _state.value = current.copy(
                activeSlot = nextActive,
                phase = nextPhase,
                warmSlots = nextWarm,
                estimatedEngineMb = nextActive.estActiveMb,
                loadedModel = null,
                evictionCount = current.evictionCount + 1,
                events = newEvents.toList()
            )
        }
    }

    suspend fun unloadAll(reason: String = "Manual unload") {
        mutex.withLock {
            val current = _state.value
            if (current.activeSlot == EngineSlot.NONE && current.warmSlots.isEmpty() && current.loadedModel == null) return
            val now = System.currentTimeMillis()
            val newEvents = ArrayDeque(current.events)
            newEvents.addFirst(GovernorEvent(now, "Released all engines · $reason"))
            while (newEvents.size > 14) newEvents.removeLast()

            System.gc()
            _state.value = current.copy(
                activeSlot = EngineSlot.NONE,
                phase = LeasePhase.UNLOADED,
                warmSlots = emptySet(),
                estimatedEngineMb = 0,
                loadedModel = null,
                evictionCount = current.evictionCount + 1,
                events = newEvents.toList()
            )
        }
    }

    @Suppress("DEPRECATION")
    suspend fun onTrimMemory(level: Int) {
        val label = when (level) {
            ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> "RUNNING_CRITICAL"
            ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> "RUNNING_LOW"
            ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> "UI_HIDDEN"
            ComponentCallbacks2.TRIM_MEMORY_MODERATE -> "MODERATE"
            ComponentCallbacks2.TRIM_MEMORY_COMPLETE -> "COMPLETE"
            else -> "LEVEL_$level"
        }
        mutex.withLock {
            val current = _state.value
            val now = System.currentTimeMillis()
            val newEvents = ArrayDeque(current.events)
            val shouldEvict = level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
            newEvents.addFirst(
                GovernorEvent(
                    now,
                    if (shouldEvict) "OS Trim ($label) → forced unload" else "OS Trim ($label)"
                )
            )
            while (newEvents.size > 14) newEvents.removeLast()

            _state.value = if (shouldEvict) {
                current.copy(
                    activeSlot = EngineSlot.NONE,
                    phase = LeasePhase.UNLOADED,
                    warmSlots = emptySet(),
                    estimatedEngineMb = 0,
                    loadedModel = null,
                    lastTrimLevel = label,
                    evictionCount = current.evictionCount + 1,
                    events = newEvents.toList()
                )
            } else {
                current.copy(
                    warmSlots = emptySet(),
                    lastTrimLevel = label,
                    events = newEvents.toList()
                )
            }
        }
    }
}
