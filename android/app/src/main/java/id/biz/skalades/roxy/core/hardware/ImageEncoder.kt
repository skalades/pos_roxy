package id.biz.skalades.roxy.core.hardware

import android.graphics.Bitmap
import android.util.Base64
import java.io.ByteArrayOutputStream

object ImageEncoder {
    fun bitmapToDataUrl(bitmap: Bitmap, maxDimension: Int = 720, quality: Int = 75): String {
        val scaled = scaleDown(bitmap, maxDimension)
        val stream = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, stream)
        val bytes = stream.toByteArray()
        val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        return "data:image/jpeg;base64,$base64"
    }

    private fun scaleDown(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
        return Bitmap.createScaledBitmap(bitmap, (w * ratio).toInt(), (h * ratio).toInt(), true)
    }
}
