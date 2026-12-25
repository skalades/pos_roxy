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
        runCatching {
            val request = DownloadManager.Request(Uri.parse(url))
                .setTitle(filename)
                .setDescription("Mengunduh file dari Roxy POS")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, filename)
            if (!bearerToken.isNullOrBlank()) {
                request.addRequestHeader("Authorization", "Bearer $bearerToken")
            }
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(request)
            Toast.makeText(context, "Mengunduh $filename...", Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(context, "Gagal mengunduh file: ${it.message}", Toast.LENGTH_LONG).show()
        }
    }
}
