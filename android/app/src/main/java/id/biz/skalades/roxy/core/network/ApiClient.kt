package id.biz.skalades.roxy.core.network

import id.biz.skalades.roxy.core.storage.SessionStore
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

class ApiClient(private val sessionStore: SessionStore) {
    @Volatile
    private var cachedBaseUrl: String? = null

    @Volatile
    private var cachedService: RoxyApiService? = null

    fun service(): RoxyApiService {
        val currentBase = sessionStore.baseUrl
        val existing = cachedService
        if (existing != null && cachedBaseUrl == currentBase) {
            return existing
        }
        val okHttp = OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val reqBuilder = chain.request().newBuilder()
                    .header("Accept", "application/json")
                val token = sessionStore.token
                if (!token.isNullOrBlank()) {
                    reqBuilder.header("Authorization", "Bearer $token")
                }
                chain.proceed(reqBuilder.build())
            }
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl(currentBase)
            .client(okHttp)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        val api = retrofit.create(RoxyApiService::class.java)
        cachedBaseUrl = currentBase
        cachedService = api
        return api
    }

    fun reset() {
        cachedBaseUrl = null
        cachedService = null
    }
}
