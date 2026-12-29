package com.example.core

import android.content.Context
import com.example.data.NomadRepository
import com.example.data.PreferencesStore
import com.example.data.db.DocumentChunkEntity
import com.example.data.db.KnowledgeDocEntity
import com.example.data.db.NomadDatabase
import com.example.data.db.PackEntryEntity
import com.example.widgets.CampoLibreWidgetUpdater
import com.example.widgets.WidgetSnapshotStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Process-wide singleton hosting the embedded [NomadFieldServer] so both
 * [NomadViewModel] and the home-screen widget's headless [NomadServerService]
 * toggle share one socket, one live [StateFlow], and zero duplicate bindings.
 */
object SharedFieldServerHost {
    @Volatile
    private var serverInstance: NomadFieldServer? = null

    @Volatile
    private var repoInstance: NomadRepository? = null

    @Volatile
    var onPreferLightTheme: (() -> Boolean)? = null

    @Volatile
    var onFileUploadedCallback: ((name: String) -> Unit)? = null

    fun getOrCreate(context: Context): NomadFieldServer {
        serverInstance?.let { return it }
        synchronized(this) {
            serverInstance?.let { return it }
            val appCtx = context.applicationContext
            val repo = repoInstance ?: NomadRepository(appCtx, NomadDatabase.getInstance(appCtx)).also {
                repoInstance = it
            }
            return NomadFieldServer(
                context = appCtx,
                dataBridge = object : NomadServerDataBridge {
                    override suspend fun getDocs(): List<KnowledgeDocEntity> = repo.getDocsSnapshot()

                    override suspend fun getChunksForDoc(docId: Long): List<DocumentChunkEntity> =
                        repo.getChunksForDocSnapshot(docId)

                    override suspend fun getZimPacks(): List<PackEntryEntity> = repo.getZimPacksSnapshot()

                    override suspend fun getKolibriPacks(): List<PackEntryEntity> = repo.getKolibriPacksSnapshot()

                    override fun preferLightTheme(): Boolean = onPreferLightTheme?.invoke() ?: false

                    override suspend fun onFileUploaded(tempFile: File, originalName: String): Result<String> {
                        val res = repo.importSharedLocalFile(tempFile, originalName, "Uploaded")
                        res.onSuccess { (name, _) ->
                            val cb = onFileUploadedCallback
                            if (cb != null) {
                                cb.invoke(name)
                            } else {
                                NomadNotifications.postAlert(
                                    appCtx,
                                    6,
                                    "Received over Wi-Fi",
                                    "$name added to Library."
                                )
                            }
                        }
                        return res.map { it.first }
                    }
                }
            ).also { serverInstance = it }
        }
    }

    fun existing(): NomadFieldServer? = serverInstance

    fun stopIfRunning() {
        serverInstance?.stop()
    }

    suspend fun loadConfig(context: Context): NomadServerConfig = withContext(Dispatchers.IO) {
        val prefs = PreferencesStore(context.applicationContext)
        NomadServerConfig(
            serverName = prefs.serverName.first(),
            port = prefs.serverPort.first(),
            lockEnabled = prefs.serverLockEnabled.first(),
            passwordSaltHex = prefs.serverPasswordSalt.first(),
            passwordHashHex = prefs.serverPasswordHash.first(),
            allowUploads = prefs.serverAllowUploads.first()
        )
    }

    fun isHotspotAlwaysOnPreferred(context: Context): Boolean =
        WidgetSnapshotStore.loadHotspotAlwaysOn(context.applicationContext)

    fun setHotspotAlwaysOnPreferred(context: Context, enabled: Boolean) {
        val appCtx = context.applicationContext
        WidgetSnapshotStore.saveHotspotAlwaysOn(appCtx, enabled)
        NomadServerService.setHotspotActive(appCtx, enabled)
        val current = WidgetSnapshotStore.load(appCtx)
        WidgetSnapshotStore.save(
            appCtx,
            current.copy(
                hotspotAlwaysOn = enabled,
                hotspotActive = NomadServerService.isHotspotActive,
                hotspotSsid = NomadServerService.activeHotspotSsid,
                updatedAtMs = System.currentTimeMillis()
            )
        )
        CampoLibreWidgetUpdater.refreshAll(appCtx)
    }

    fun syncHotspotState(context: Context, active: Boolean, ssid: String) {
        val appCtx = context.applicationContext
        val current = WidgetSnapshotStore.load(appCtx)
        val updated = current.copy(
            hotspotActive = active,
            hotspotSsid = ssid,
            updatedAtMs = System.currentTimeMillis()
        )
        WidgetSnapshotStore.save(appCtx, updated)
        CampoLibreWidgetUpdater.refreshAll(appCtx)
    }

    fun syncWidgetSnapshot(context: Context, status: NomadServerStatus) {
        val appCtx = context.applicationContext
        val current = WidgetSnapshotStore.load(appCtx)
        val updated = current.copy(
            serverRunning = status.isRunning,
            serverName = status.serverName,
            serverUrl = status.url,
            serverPort = status.port,
            serverLocked = status.isLocked,
            serverRequests = status.requestCount,
            hotspotAlwaysOn = WidgetSnapshotStore.loadHotspotAlwaysOn(appCtx),
            hotspotActive = NomadServerService.isHotspotActive,
            hotspotSsid = NomadServerService.activeHotspotSsid,
            updatedAtMs = System.currentTimeMillis()
        )
        WidgetSnapshotStore.save(appCtx, updated)
        CampoLibreWidgetUpdater.refreshAll(appCtx)
    }
}
