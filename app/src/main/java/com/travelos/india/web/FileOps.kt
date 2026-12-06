package com.travelos.india.web

import android.content.ClipData
import android.content.ContentValues
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Base64
import android.util.Log
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import com.travelos.india.MainActivity
import com.travelos.india.R
import java.io.File
import java.util.concurrent.Executors

/**
 * Files the website asks the phone to handle:
 *  - "Save"  : the website makes a file (poster, photo, CSV) and clicks a download link -> phone Downloads folder
 *  - "Share" : the website shares a photo or text -> the normal Android share sheet
 */
class FileOps(private val activity: MainActivity) {

    private val io = Executors.newSingleThreadExecutor()
    private val ui = Handler(Looper.getMainLooper())

    /** Saves a file sent from the page (base64) to the public Downloads folder. */
    fun save(name: String, mime: String, base64: String) {
        io.execute {
            val bytes = decode(base64)
            if (bytes == null) { failed(); return@execute }
            val safe = safeName(name)
            val type = safeMime(mime)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                if (!saveToDownloads(safe, type, bytes)) failed()
            } else {
                // Android 9 and older: no write access to Downloads without a risky storage permission,
                // so let the person pick where to put it (works on every version, needs no permission).
                ui.post { activity.saveWithPicker(safe, type, bytes) }
            }
        }
    }

    /** Opens the Android share sheet for text, or for a file (photo) with optional text. */
    fun share(name: String?, mime: String?, base64: String?, text: String?) {
        if (base64.isNullOrEmpty()) {
            if (text.isNullOrBlank()) return
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
            ui.post { startChooser(send) }
            return
        }
        io.execute {
            val bytes = decode(base64)
            if (bytes == null) { failed(); return@execute }
            try {
                val dir = File(activity.cacheDir, "shared").apply { mkdirs() }
                val cutoff = System.currentTimeMillis() - 24L * 60 * 60 * 1000
                dir.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
                val file = File(dir, safeName(name ?: "share"))
                file.writeBytes(bytes)
                val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.files", file)
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = safeMime(mime ?: "")
                    putExtra(Intent.EXTRA_STREAM, uri)
                    if (!text.isNullOrBlank()) putExtra(Intent.EXTRA_TEXT, text)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    clipData = ClipData.newRawUri(file.name, uri)
                }
                ui.post { startChooser(send) }
            } catch (e: Exception) {
                Log.w(TAG, "share failed", e)
                failed()
            }
        }
    }

    /** Writes bytes to the place the person chose (Android 9 and older). */
    fun writeTo(uri: android.net.Uri, bytes: ByteArray) {
        io.execute {
            try {
                activity.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: failed()
            } catch (e: Exception) {
                Log.w(TAG, "write failed", e)
                failed()
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun saveToDownloads(name: String, mime: String, bytes: ByteArray): Boolean {
        val resolver = activity.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, mime)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
        return try {
            resolver.openOutputStream(uri)?.use { it.write(bytes) } ?: throw IllegalStateException("no stream")
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        } catch (e: Exception) {
            Log.w(TAG, "save failed", e)
            resolver.delete(uri, null, null)
            false
        }
    }

    private fun startChooser(send: Intent) {
        try {
            activity.startActivity(Intent.createChooser(send, activity.getString(R.string.share_via)))
        } catch (e: Exception) {
            Log.w(TAG, "no share target", e)
        }
    }

    private fun failed() {
        ui.post { Toast.makeText(activity, R.string.file_saved_failed, Toast.LENGTH_SHORT).show() }
    }

    private fun decode(base64: String): ByteArray? {
        if (base64.length > MAX_BASE64) return null
        return try { Base64.decode(base64, Base64.DEFAULT) } catch (e: IllegalArgumentException) { null }
    }

    /** No folders, no odd characters; keeps whatever extension the page chose. */
    private fun safeName(name: String): String {
        val cleaned = name.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().trimStart('.').take(100)
        return cleaned.ifEmpty { "download" }
    }

    private fun safeMime(mime: String): String =
        if (Regex("^[A-Za-z0-9.+-]+/[A-Za-z0-9.+-]+$").matches(mime)) mime else "application/octet-stream"

    private companion object {
        const val TAG = "TravelOS"
        /** ~25 MB of file data. A phone photo or a poster is far below this. */
        const val MAX_BASE64 = 34_000_000
    }
}
