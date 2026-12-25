package id.biz.skalades.roxy

import android.app.Application
import id.biz.skalades.roxy.core.network.ApiClient
import id.biz.skalades.roxy.core.storage.SessionStore
import id.biz.skalades.roxy.data.repository.RoxyRepository

class RoxyApplication : Application() {
    lateinit var sessionStore: SessionStore
        private set
    lateinit var repository: RoxyRepository
        private set

    override fun onCreate() {
        super.onCreate()
        sessionStore = SessionStore(this)
        val apiClient = ApiClient(sessionStore)
        repository = RoxyRepository(sessionStore, apiClient)
    }
}
