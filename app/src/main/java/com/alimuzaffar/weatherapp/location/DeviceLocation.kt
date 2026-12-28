package com.alimuzaffar.weatherapp.location

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/** Where the device is, as far as the user lets the app know. */
interface DeviceLocation {
    val isAllowed: Boolean

    /** Whether location is switched on in the settings of the device. */
    val isSwitchedOn: Boolean

    /** Latitude and longitude, null if they cannot be found out. */
    suspend fun find(): Pair<Double, Double>?
}

/** Weather needs no exact position, so the approximate one is all the app ever asks for. */
class PlatformLocation(private val context: Context) : DeviceLocation {
    private val manager = context.getSystemService(LocationManager::class.java)

    override val isAllowed: Boolean
        get() = ContextCompat.checkSelfPermission(context, ACCESS_COARSE_LOCATION) ==
            PERMISSION_GRANTED

    override val isSwitchedOn: Boolean
        get() = LocationManagerCompat.isLocationEnabled(manager)

    override suspend fun find(): Pair<Double, Double>? = try {
        val lastKnown = lastKnown()
        val location = lastKnown?.takeIf { it.age < RECENT }
            ?: withTimeoutOrNull(TIME_LIMIT) { request() }
            ?: lastKnown
        location?.let { it.latitude to it.longitude }
    } catch (_: SecurityException) {
        // The permission was taken back in the meantime.
        null
    }

    private val Location.age
        get() = SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos

    @SuppressLint("MissingPermission") // find() handles it.
    private fun lastKnown(): Location? =
        manager.getProviders(true)
            .mapNotNull { manager.getLastKnownLocation(it) }
            .maxByOrNull { it.elapsedRealtimeNanos }

    @SuppressLint("MissingPermission") // find() handles it.
    private suspend fun request(): Location? {
        val enabled = manager.getProviders(true)
        val provider = PROVIDERS.firstOrNull { it in enabled } ?: return null
        return suspendCancellableCoroutine { continuation ->
            val cancellation = CancellationSignal()
            continuation.invokeOnCancellation { cancellation.cancel() }
            LocationManagerCompat.getCurrentLocation(
                manager, provider, cancellation, ContextCompat.getMainExecutor(context),
            ) { location -> if (continuation.isActive) continuation.resume(location) }
        }
    }

    private companion object {
        // LocationManager.FUSED_PROVIDER needs Android 12, but the name is the same before that.
        // Before Android 12 gps is not listed for apps that only have the approximate location.
        val PROVIDERS = listOf("fused", LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
        val RECENT = 10.minutes.inWholeNanoseconds
        val TIME_LIMIT = 20.seconds
    }
}
