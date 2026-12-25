package id.biz.skalades.roxy.core.hardware

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.widget.Toast

object FileDownloader {
    fun download(
        context: Context,
        url: String,
        filename: String,
        bearerToken: String?
    ) {
        val parsed = runCatching { Uri.parse(url) }.getOrNull()
        val scheme = parsed?.scheme?.lowercase()
        if (parsed == null || (scheme != "http" && scheme != "https")) {
            Toast.makeText(context, "URL unduhan tidak valid.", Toast.LENGTH_LONG).show()
            return
        }

        val safeFilename = filename
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .ifBlank { "download_${System.currentTimeMillis()}" }

        runCatching {
            val request = DownloadManager.Request(parsed)
                .setTitle(safeFilename)
                .setDescription("Mengunduh file dari Roxy POS")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeFilename)
            if (!bearerToken.isNullOrBlank()) {
                request.addRequestHeader("Authorization", "Bearer $bearerToken")
            }
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(request)
            Toast.makeText(context, "Mengunduh $safeFilename...", Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(context, "Gagal mengunduh file: ${it.message}", Toast.LENGTH_LONG).show()
        }
    }
}
