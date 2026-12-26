package com.example.ui.store

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

enum class GameLevel(val tier: Int, val label: String, val shortLabel: String) {
    EASY(1, "Level 1 · Easy", "Lv 1"),
    MEDIUM(2, "Level 2 · Medium", "Lv 2"),
    HARD(3, "Level 3 · Hard", "Lv 3");

    fun next(): GameLevel? = when (this) {
        EASY -> MEDIUM
        MEDIUM -> HARD
        HARD -> null
    }

    companion object {
        fun fromTier(tier: Int): GameLevel = entries.firstOrNull { it.tier == tier } ?: EASY
    }
}

data class GamePersonalRecord(
    val wins: Int = 0,
    val bestValue: Long = 0L,
    val bestLabel: String = ""
)

/**
 * 100% offline local persistence for all built-in NOMAD games.
 * Stores serialized state JSON, selected level, and personal records per game in SharedPreferences
 * and exposes a Compose-observable [saveRevision] so the Games launcher and
 * active game headers immediately reflect resumable sessions and personal bests.
 */
object OfflineGameSaveStore {
    private const val PREFS_NAME = "nomad_offline_games_v1"
    private const val KEY_STATE_PREFIX = "state_"
    private const val KEY_RESUMABLE_PREFIX = "resumable_"
    private const val KEY_RECORD_PREFIX = "record_"
    private const val KEY_LEVEL_PREFIX = "level_"

    var saveRevision by mutableIntStateOf(0)
        private set

    fun loadLevel(context: Context, game: OfflineGameId): GameLevel {
        val tier = prefs(context).getInt("$KEY_LEVEL_PREFIX${game.name}", 1)
        return GameLevel.fromTier(tier)
    }

    fun saveLevel(context: Context, game: OfflineGameId, level: GameLevel) {
        prefs(context).edit()
            .putInt("$KEY_LEVEL_PREFIX${game.name}", level.tier)
            .apply()
        saveRevision++
    }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(context: Context, game: OfflineGameId): JSONObject? {
        val raw = prefs(context).getString("$KEY_STATE_PREFIX${game.name}", null) ?: return null
        return runCatching { JSONObject(raw) }.getOrNull()
    }

    fun save(
        context: Context,
        game: OfflineGameId,
        state: JSONObject,
        resumable: Boolean
    ) {
        val p = prefs(context)
        val prevResumable = p.getBoolean("$KEY_RESUMABLE_PREFIX${game.name}", false)
        p.edit()
            .putString("$KEY_STATE_PREFIX${game.name}", state.toString())
            .putBoolean("$KEY_RESUMABLE_PREFIX${game.name}", resumable)
            .apply()
        if (prevResumable != resumable) {
            saveRevision++
        }
    }

    fun isResumable(context: Context, game: OfflineGameId): Boolean =
        prefs(context).getBoolean("$KEY_RESUMABLE_PREFIX${game.name}", false) &&
            prefs(context).contains("$KEY_STATE_PREFIX${game.name}")

    fun resumableGames(context: Context): Set<OfflineGameId> {
        val p = prefs(context)
        return OfflineGameId.entries.filterTo(linkedSetOf()) { game ->
            p.getBoolean("$KEY_RESUMABLE_PREFIX${game.name}", false) &&
                p.contains("$KEY_STATE_PREFIX${game.name}")
        }
    }

    // ---- Personal Records ----

    fun loadRecord(context: Context, game: OfflineGameId): GamePersonalRecord? {
        val raw = prefs(context).getString("$KEY_RECORD_PREFIX${game.name}", null) ?: return null
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val wins = obj.optInt("wins", 0).coerceAtLeast(0)
        val bestValue = obj.optLong("bestValue", 0L).coerceAtLeast(0L)
        val bestLabel = obj.optString("bestLabel", "")
        if (wins == 0 && bestValue == 0L && bestLabel.isBlank()) return null
        return GamePersonalRecord(wins = wins, bestValue = bestValue, bestLabel = bestLabel)
    }

    private fun saveRecord(context: Context, game: OfflineGameId, rec: GamePersonalRecord) {
        val obj = JSONObject()
            .put("wins", rec.wins)
            .put("bestValue", rec.bestValue)
            .put("bestLabel", rec.bestLabel)
        prefs(context).edit()
            .putString("$KEY_RECORD_PREFIX${game.name}", obj.toString())
            .apply()
        saveRevision++
    }

    /**
     * Records a higher-is-better personal best (e.g. 2048 score, Snake score, Simon round, streak).
     * Returns true when a new personal record was set.
     */
    fun recordBestHigh(
        context: Context,
        game: OfflineGameId,
        score: Long,
        formatLabel: (Long) -> String = { "Best $it" }
    ): Boolean {
        if (score <= 0L) return false
        val cur = loadRecord(context, game)
        val prevBest = cur?.bestValue ?: 0L
        if (score > prevBest) {
            saveRecord(
                context,
                game,
                GamePersonalRecord(
                    wins = cur?.wins ?: 0,
                    bestValue = score,
                    bestLabel = formatLabel(score)
                )
            )
            return true
        }
        return false
    }

    /**
     * Records a lower-is-better personal best (e.g. Reaction ms, Minesweeper seconds, Memory moves).
     * Returns true when a new personal record was set.
     */
    fun recordBestLow(
        context: Context,
        game: OfflineGameId,
        value: Long,
        formatLabel: (Long) -> String = { "Best $it" }
    ): Boolean {
        if (value <= 0L) return false
        val cur = loadRecord(context, game)
        val prevBest = cur?.bestValue ?: 0L
        if (prevBest == 0L || value < prevBest) {
            saveRecord(
                context,
                game,
                GamePersonalRecord(
                    wins = cur?.wins ?: 0,
                    bestValue = value,
                    bestLabel = formatLabel(value)
                )
            )
            return true
        }
        return false
    }

    /**
     * Increments the player's win/clear count for [game] and optionally updates a best metric.
     * Returns true when a new personal record (first win or beaten metric) was set.
     */
    fun recordWin(
        context: Context,
        game: OfflineGameId,
        metricValue: Long = 0L,
        lowerIsBetter: Boolean = false,
        higherIsBetter: Boolean = false,
        formatLabel: (wins: Int, best: Long) -> String = { wins, _ ->
            if (wins == 1) "1 win" else "$wins wins"
        }
    ): Boolean {
        val cur = loadRecord(context, game)
        val nextWins = (cur?.wins ?: 0) + 1
        val prevBest = cur?.bestValue ?: 0L
        val beatMetric = when {
            metricValue <= 0L -> false
            lowerIsBetter -> prevBest == 0L || metricValue < prevBest
            higherIsBetter -> metricValue > prevBest
            else -> false
        }
        val nextBest = if (beatMetric) metricValue else prevBest
        saveRecord(
            context,
            game,
            GamePersonalRecord(
                wins = nextWins,
                bestValue = nextBest,
                bestLabel = formatLabel(nextWins, nextBest)
            )
        )
        return beatMetric || (metricValue <= 0L && nextWins == 1)
    }

    fun getRecordLabel(context: Context, game: OfflineGameId): String? {
        val rec = loadRecord(context, game) ?: return null
        return rec.bestLabel.ifBlank {
            when {
                rec.wins > 0 -> if (rec.wins == 1) "1 win" else "${rec.wins} wins"
                rec.bestValue > 0L -> "Best ${rec.bestValue}"
                else -> null
            }
        }
    }

    fun allRecords(context: Context): Map<OfflineGameId, String> {
        val out = LinkedHashMap<OfflineGameId, String>()
        for (game in OfflineGameId.entries) {
            getRecordLabel(context, game)?.let { out[game] = it }
        }
        return out
    }

    // ---- Compact JSON helpers ----

    fun JSONObject.putIntList(key: String, values: List<Int>): JSONObject =
        put(key, values.joinToString(","))

    fun JSONObject.optIntList(key: String, expectedSize: Int = -1): List<Int>? {
        val raw = optString(key, "").takeIf { it.isNotEmpty() } ?: return null
        val parsed = raw.split(',').mapNotNull { it.toIntOrNull() }
        if (expectedSize >= 0 && parsed.size != expectedSize) return null
        return parsed
    }

    fun JSONObject.putLongList(key: String, values: List<Long>): JSONObject =
        put(key, values.joinToString(","))

    fun JSONObject.optLongList(key: String): List<Long>? {
        val raw = optString(key, "").takeIf { it.isNotEmpty() } ?: return null
        return raw.split(',').mapNotNull { it.toLongOrNull() }
    }

    fun JSONObject.putBoolList(key: String, values: List<Boolean>): JSONObject =
        put(key, values.joinToString("") { if (it) "1" else "0" })

    fun JSONObject.optBoolList(key: String, expectedSize: Int = -1): List<Boolean>? {
        val raw = optString(key, "").takeIf { it.isNotEmpty() } ?: return null
        if (expectedSize >= 0 && raw.length != expectedSize) return null
        return raw.map { it == '1' }
    }

    fun JSONObject.putStringList(key: String, values: List<String>): JSONObject =
        put(key, JSONArray(values))

    fun JSONObject.optStringList(key: String, expectedSize: Int = -1): List<String>? {
        val arr = optJSONArray(key) ?: return null
        if (expectedSize >= 0 && arr.length() != expectedSize) return null
        return List(arr.length()) { idx -> arr.optString(idx, "") }
    }
}
