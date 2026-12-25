package id.biz.skalades.roxy.core.network

import com.google.gson.Gson
import id.biz.skalades.roxy.data.model.ApiEnvelope
import kotlinx.coroutines.CancellationException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

sealed class ApiResult<out T> {
    data class Success<T>(val data: T, val message: String? = null) : ApiResult<T>()
    data class Error(val message: String, val code: Int = 0) : ApiResult<Nothing>()
}

private val errGson = Gson()

suspend fun <T> safeApiCall(block: suspend () -> Response<ApiEnvelope<T>>): ApiResult<T> {
    return try {
        val response = block()
        val body = response.body()
        if (response.isSuccessful && body != null && body.success && body.data != null) {
            ApiResult.Success(body.data, body.message)
        } else if (response.isSuccessful && body != null && !body.success) {
            ApiResult.Error(body.message ?: "Permintaan gagal.", response.code())
        } else if (response.isSuccessful && body == null) {
            ApiResult.Error("Respons server kosong.", response.code())
        } else {
            val rawError = response.errorBody()?.string()
            val parsed = runCatching { errGson.fromJson(rawError, ApiEnvelope::class.java) }.getOrNull()
            val firstFieldError = parsed?.errors?.values?.firstOrNull()?.firstOrNull()
            val msg = firstFieldError ?: parsed?.message ?: when (response.code()) {
                401 -> "Sesi berakhir atau email/password salah."
                403 -> "Anda tidak memiliki akses ke fitur ini."
                404 -> "Data tidak ditemukan."
                422 -> "Periksa kembali input Anda."
                500, 502, 503 -> "Server sedang bermasalah (${response.code()}). Coba lagi nanti."
                else -> "Terjadi kesalahan (${response.code()})."
            }
            ApiResult.Error(msg, response.code())
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: SocketTimeoutException) {
        ApiResult.Error("Koneksi ke server timeout. Periksa jaringan Anda.")
    } catch (_: UnknownHostException) {
        ApiResult.Error("Tidak dapat menjangkau server. Periksa koneksi internet Anda.")
    } catch (e: IOException) {
        ApiResult.Error(e.localizedMessage ?: "Gangguan koneksi jaringan.")
    } catch (e: Exception) {
        ApiResult.Error(e.localizedMessage ?: "Terjadi kesalahan tidak terduga.")
    }
}
