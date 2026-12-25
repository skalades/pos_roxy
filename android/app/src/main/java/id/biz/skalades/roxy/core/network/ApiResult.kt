package id.biz.skalades.roxy.core.network

import com.google.gson.Gson
import id.biz.skalades.roxy.data.model.ApiEnvelope
import retrofit2.Response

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
        } else {
            val rawError = response.errorBody()?.string()
            val parsed = runCatching { errGson.fromJson(rawError, ApiEnvelope::class.java) }.getOrNull()
            val firstFieldError = parsed?.errors?.values?.firstOrNull()?.firstOrNull()
            val msg = firstFieldError ?: parsed?.message ?: when (response.code()) {
                401 -> "Sesi berakhir atau email/password salah."
                403 -> "Anda tidak memiliki akses ke fitur ini."
                404 -> "Data tidak ditemukan."
                422 -> "Periksa kembali input Anda."
                else -> "Terjadi kesalahan (${response.code()})."
            }
            ApiResult.Error(msg, response.code())
        }
    } catch (e: Exception) {
        ApiResult.Error(e.localizedMessage ?: "Tidak dapat terhubung ke server.")
    }
}
