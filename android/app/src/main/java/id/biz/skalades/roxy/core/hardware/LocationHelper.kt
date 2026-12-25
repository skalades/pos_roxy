package id.biz.skalades.roxy.core.hardware

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.*

data class LocationCheckResult(
    val location: Location? = null,
    val isMocked: Boolean = false,
    val gpsDisabled: Boolean = false,
    val error: String? = null
)

object LocationHelper {
    fun isMockLocation(location: Location): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            location.isMock
        } else {
            @Suppress("DEPRECATION")
            location.isFromMockProvider
        }
    }

    /**
     * Hitung jarak (meter) antara 2 koordinat menggunakan rumus Haversine
     * (sama persis dengan AttendanceService::calculateDistance di backend Laravel).
     */
    fun calculateDistanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadius = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val a = sin(dLat / 2).pow(2.0) + cos(rLat1) * cos(rLat2) * sin(dLon / 2).pow(2.0)
        return earthRadius * 2 * asin(sqrt(a))
    }

    /**
     * Ambil lokasi GPS real-time (fresh) tanpa fallback ke koordinat cabang.
     * Menolak GPS mati atau lokasi palsu (Fake GPS / Mock Location).
     */
    @SuppressLint("MissingPermission")
    suspend fun getFreshLocation(context: Context, timeoutMs: Long = 10_000L): LocationCheckResult {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return LocationCheckResult(error = "Layanan lokasi tidak tersedia di perangkat ini.")

        val gpsEnabled = runCatching { manager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)
        val networkEnabled = runCatching { manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)

        if (!gpsEnabled && !networkEnabled) {
            return LocationCheckResult(
                gpsDisabled = true,
                error = "GPS / Lokasi perangkat belum aktif. Aktifkan Lokasi terlebih dahulu."
            )
        }

        val preferredProvider = if (gpsEnabled) LocationManager.GPS_PROVIDER else LocationManager.NETWORK_PROVIDER

        val fresh = withTimeoutOrNull(timeoutMs) {
            requestSingleLocation(context, manager, preferredProvider)
        } ?: if (gpsEnabled && networkEnabled) {
            withTimeoutOrNull(5_000L) {
                requestSingleLocation(context, manager, LocationManager.NETWORK_PROVIDER)
            }
        } else null

        val resolved = fresh ?: getRecentLastKnownLocation(manager, maxAgeMs = 120_000L)
            ?: return LocationCheckResult(
                error = "Gagal mendapatkan titik GPS yang akurat. Pastikan sinyal GPS aktif di area terbuka lalu coba lagi."
            )

        if (isMockLocation(resolved)) {
            return LocationCheckResult(
                location = resolved,
                isMocked = true,
                error = "Fake GPS / Mock Location terdeteksi. Matikan aplikasi lokasi palsu untuk melakukan absensi."
            )
        }

        return LocationCheckResult(location = resolved)
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleLocation(
        context: Context,
        manager: LocationManager,
        provider: String
    ): Location? = suspendCancellableCoroutine { cont ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val signal = CancellationSignal()
            cont.invokeOnCancellation { signal.cancel() }
            runCatching {
                manager.getCurrentLocation(provider, signal, context.mainExecutor) { loc ->
                    if (cont.isActive) cont.resume(loc)
                }
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
        } else {
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    runCatching { manager.removeUpdates(this) }
                    if (cont.isActive) cont.resume(location)
                }
                override fun onProviderDisabled(provider: String) {
                    runCatching { manager.removeUpdates(this) }
                    if (cont.isActive) cont.resume(null)
                }
            }
            cont.invokeOnCancellation { runCatching { manager.removeUpdates(listener) } }
            runCatching {
                @Suppress("DEPRECATION")
                manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun getRecentLastKnownLocation(manager: LocationManager, maxAgeMs: Long): Location? {
        val now = System.currentTimeMillis()
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER
        )
        var best: Location? = null
        for (provider in providers) {
            val loc = runCatching { manager.getLastKnownLocation(provider) }.getOrNull() ?: continue
            val age = now - loc.time
            if (age > maxAgeMs) continue
            if (best == null || loc.accuracy < best.accuracy) {
                best = loc
            }
        }
        return best
    }
}
