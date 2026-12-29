package com.example.core

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import java.io.File
import java.io.FileOutputStream

data class StorageVolumeOption(
    val id: String,
    val label: String,
    val subtitle: String,
    val rootDir: File,
    val freeBytes: Long,
    val totalBytes: Long,
    val isRemovableSd: Boolean
) {
    val freeLabel: String
        get() = StorageLocationManager.formatGb(freeBytes)
    val totalLabel: String
        get() = StorageLocationManager.formatGb(totalBytes)
    val packsDir: File
        get() = File(rootDir, "packs")
}

object StorageLocationManager {

    const val PREF_AUTO = "auto"

    fun listWritableVolumes(context: Context): List<StorageVolumeOption> {
        val seenPaths = linkedSetOf<String>()
        val results = mutableListOf<StorageVolumeOption>()

        val externalDirs = context.getExternalFilesDirs(null).filterNotNull()
        externalDirs.forEachIndexed { index, dir ->
            val state = runCatching { Environment.getExternalStorageState(dir) }.getOrDefault(Environment.MEDIA_UNKNOWN)
            if (state != Environment.MEDIA_MOUNTED) return@forEachIndexed
            val canonical = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
            if (!seenPaths.add(canonical)) return@forEachIndexed

            val isRemovable = runCatching { Environment.isExternalStorageRemovable(dir) }.getOrDefault(index > 0)
            val (free, total) = statSpace(dir)
            val id = if (isRemovable) "sd:$index:${dir.absolutePath}" else "ext:$index:${dir.absolutePath}"
            val label = when {
                isRemovable && index <= 1 -> "MicroSD Card"
                isRemovable -> "MicroSD Card $index"
                else -> "Internal Storage"
            }
            val sub = if (isRemovable) {
                "Removable SD · ${formatGb(free)} free of ${formatGb(total)}"
            } else {
                "App-external · ${formatGb(free)} free of ${formatGb(total)}"
            }
            results.add(
                StorageVolumeOption(
                    id = id,
                    label = label,
                    subtitle = sub,
                    rootDir = dir,
                    freeBytes = free,
                    totalBytes = total,
                    isRemovableSd = isRemovable
                )
            )
        }

        val internalDir = context.filesDir
        val internalCanonical = runCatching { internalDir.canonicalPath }.getOrDefault(internalDir.absolutePath)
        if (seenPaths.add(internalCanonical)) {
            val (free, total) = statSpace(internalDir)
            results.add(
                StorageVolumeOption(
                    id = "internal:${internalDir.absolutePath}",
                    label = "Private App Storage",
                    subtitle = "Fallback · ${formatGb(free)} free of ${formatGb(total)}",
                    rootDir = internalDir,
                    freeBytes = free,
                    totalBytes = total,
                    isRemovableSd = false
                )
            )
        }

        return results
    }

    fun resolvePreferredVolume(context: Context, preferredId: String): StorageVolumeOption? {
        val volumes = listWritableVolumes(context)
        if (volumes.isEmpty()) return null
        if (preferredId.isNotBlank() && preferredId != PREF_AUTO) {
            volumes.firstOrNull { it.id == preferredId || it.rootDir.absolutePath == preferredId }?.let { return it }
        }
        // Default preference: mounted MicroSD card if user didn't explicitly pick otherwise? Keep internal primary on AUTO.
        return volumes.firstOrNull { !it.isRemovableSd && it.id.startsWith("ext:") }
            ?: volumes.firstOrNull { it.isRemovableSd }
            ?: volumes.first()
    }

    fun resolveWritablePacksDir(context: Context, subFolder: String, preferredId: String = PREF_AUTO): File {
        val volumes = listWritableVolumes(context)
        val ordered = buildList {
            resolvePreferredVolume(context, preferredId)?.let { add(it.rootDir) }
            volumes.forEach { if (it.rootDir !in this) add(it.rootDir) }
            if (context.filesDir !in this) add(context.filesDir)
        }

        for (root in ordered) {
            val dir = File(root, "packs/$subFolder")
            runCatching {
                if (!dir.exists()) dir.mkdirs()
                if (dir.isDirectory && dir.canWrite()) {
                    val probe = File(dir, ".write_probe")
                    FileOutputStream(probe).use { it.write(0) }
                    probe.delete()
                    return dir
                }
            }
        }
        error("No writable storage directory available for saving packages.")
    }

    fun allPackRoots(context: Context): List<File> {
        val paths = linkedSetOf<String>()
        val roots = mutableListOf<File>()
        context.getExternalFilesDirs(null).filterNotNull().forEach { dir ->
            val p = File(dir, "packs").absolutePath
            if (paths.add(p)) roots.add(File(p))
        }
        val internal = File(context.filesDir, "packs").absolutePath
        if (paths.add(internal)) roots.add(File(internal))
        return roots
    }

    fun formatTreeUriLabel(uriString: String?): String? {
        if (uriString.isNullOrBlank()) return null
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        val docId = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                DocumentsContract.getTreeDocumentId(uri)
            } else uri.lastPathSegment
        }.getOrNull() ?: uri.lastPathSegment ?: return uriString
        return docId
            .replace("primary:", "Internal / ")
            .replace(":", " / ")
    }

    /**
     * Streams a finished verified package into a user-chosen SAF folder (e.g., MicroSD card root folder)
     * without requiring broad storage permissions or extra AndroidX dependencies.
     */
    fun copyFileToTreeUri(context: Context, sourceFile: File, treeUriString: String, mimeType: String = "application/octet-stream"): Result<Uri> =
        runCatching {
            val treeUri = Uri.parse(treeUriString)
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            val createdUri = DocumentsContract.createDocument(
                context.contentResolver,
                parentUri,
                mimeType,
                sourceFile.name
            ) ?: error("Could not create file in selected folder")

            val prevPriority = runCatching { android.os.Process.getThreadPriority(android.os.Process.myTid()) }.getOrNull()
            runCatching { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND) }
            try {
                context.contentResolver.openOutputStream(createdUri)?.use { rawOut ->
                    java.io.BufferedOutputStream(rawOut, 256 * 1024).use { out ->
                        java.io.BufferedInputStream(sourceFile.inputStream(), 256 * 1024).use { input ->
                            val buf = ByteArray(256 * 1024)
                            while (true) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                out.write(buf, 0, read)
                            }
                            out.flush()
                        }
                    }
                } ?: error("Selected folder rejected file write")
            } finally {
                if (prevPriority != null) {
                    runCatching { android.os.Process.setThreadPriority(prevPriority) }
                }
            }
            createdUri
        }

    private fun statSpace(dir: File): Pair<Long, Long> {
        return runCatching {
            val stat = StatFs(dir.absolutePath)
            (stat.availableBlocksLong * stat.blockSizeLong) to (stat.blockCountLong * stat.blockSizeLong)
        }.getOrDefault(0L to 0L)
    }

    internal fun formatGb(bytes: Long): String {
        val gb = bytes / (1024f * 1024f * 1024f)
        return if (gb >= 1f) "%.1f GB".format(gb) else "${(bytes / (1024L * 1024L)).coerceAtLeast(0L)} MB"
    }
}
