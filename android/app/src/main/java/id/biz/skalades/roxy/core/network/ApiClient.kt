package id.biz.skalades.roxy.core.network

import com.google.gson.GsonBuilder
import id.biz.skalades.roxy.core.storage.SessionStore
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

class ApiClient(private val sessionStore: SessionStore) {
    private val _sessionExpired = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val sessionExpired: SharedFlow<Unit> = _sessionExpired.asSharedFlow()

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                val reqBuilder = chain.request().newBuilder()
                    .header("Accept", "application/json")
                val token = sessionStore.token
                if (!token.isNullOrBlank()) {
                    reqBuilder.header("Authorization", "Bearer $token")
                }
                val response = chain.proceed(reqBuilder.build())
                val path = chain.request().url().encodedPath()
                if (response.code() == 401 && !token.isNullOrBlank() && !path.endsWith("/auth/login")) {
                    _sessionExpired.tryEmit(Unit)
                }
                response
            }
            .build()
    }

    private val gson by lazy {
        GsonBuilder()
            .serializeNulls()
            .create()
    }

    @Volatile
    private var cachedBaseUrl: String? = null

    @Volatile
    private var cachedService: RoxyApiService? = null

    @Synchronized
    fun service(): RoxyApiService {
        val currentBase = sessionStore.baseUrl
        val existing = cachedService
        if (existing != null && cachedBaseUrl == currentBase) {
            return existing
        }

        val retrofit = Retrofit.Builder()
            .baseUrl(currentBase)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()

        val api = retrofit.create(RoxyApiService::class.java)
        cachedBaseUrl = currentBase
        cachedService = api
        return api
    }

    @Synchronized
    fun reset() {
        cachedBaseUrl = null
        cachedService = null
    }
}
