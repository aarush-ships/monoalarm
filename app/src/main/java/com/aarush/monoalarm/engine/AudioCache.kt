package com.aarush.monoalarm.engine

import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.security.MessageDigest

data class SystemToneItem(val title: String, val uri: String)

object AudioCache {

    private val cacheLock = Any()

    fun listSystemAlarmTones(context: Context): List<SystemToneItem> {
        val result = mutableListOf<SystemToneItem>()
        val rm = RingtoneManager(context).apply { setType(RingtoneManager.TYPE_ALARM) }
        try {
            rm.cursor?.use { cursor ->
                while (cursor.moveToNext()) {
                    val title = cursor.getString(RingtoneManager.TITLE_COLUMN_INDEX) ?: "System Tone"
                    val uri = rm.getRingtoneUri(cursor.position)?.toString() ?: continue
                    result.add(SystemToneItem(title, uri))
                }
            }
        } catch (_: Exception) {}
        return result
    }

    private fun cacheDir(context: Context): File {
        val deCtx = context.applicationContext.createDeviceProtectedStorageContext()
        return File(deCtx.filesDir, "custom_tones").apply { mkdirs() }
    }

    fun cachedFileCount(context: Context): Int = synchronized(cacheLock) {
        cacheDir(context).listFiles()?.count { it.isFile && !it.name.startsWith("tmp_") } ?: 0
    }

    fun importLocalAudio(context: Context, uri: Uri): Pair<String, String>? {
        try {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {}

        val displayName = queryDisplayName(context, uri) ?: "Custom Audio"
        val ext = displayName.substringAfterLast('.', "mp3").replace(Regex("[^a-zA-Z0-9]"), "").ifBlank { "mp3" }
        val dir = cacheDir(context)
        val tmp = File(dir, "tmp_${System.nanoTime()}.$ext")

        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            context.contentResolver.openInputStream(uri)?.use { input ->
                tmp.outputStream().use { output ->
                    val buf = ByteArray(8192)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        digest.update(buf, 0, read)
                        output.write(buf, 0, read)
                    }
                }
            } ?: return null

            val hash = digest.digest().joinToString("") { "%02x".format(it) }.take(16)
            synchronized(cacheLock) {
                val target = File(dir, "$hash.$ext")
                if (target.exists()) {
                    tmp.delete()
                } else {
                    if (!tmp.renameTo(target)) {
                        tmp.copyTo(target, overwrite = true)
                        tmp.delete()
                    }
                }
                displayName.substringBeforeLast('.') to target.absolutePath
            }
        } catch (_: Exception) {
            tmp.delete()
            null
        }
    }

    fun pruneUnreferenced(context: Context, referencedPaths: Set<String>) = synchronized(cacheLock) {
        val cutoffMs = System.currentTimeMillis() - 60_000L
        cacheDir(context).listFiles()?.forEach { file ->
            if (file.isFile && !file.name.startsWith("tmp_") && file.lastModified() < cutoffMs && file.absolutePath !in referencedPaths) {
                file.delete()
            }
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }
}
