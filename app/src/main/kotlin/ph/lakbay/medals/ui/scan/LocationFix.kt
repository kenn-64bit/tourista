package ph.lakbay.medals.ui.scan

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.core.location.LocationCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import ph.lakbay.core.Fix
import kotlin.coroutines.resume

private const val FIX_TIMEOUT_MS = 6_000L

/** Reads the phone's position once. Returns null when there is none: the server then answers `no_location`. */
@SuppressLint("MissingPermission") // MissingPermission: the scanner checks the permission before it reads a position.
suspend fun readFix(context: Context): Fix? {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val provider =
        listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .firstOrNull { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }
            ?: return null
    val location =
        withTimeoutOrNull(FIX_TIMEOUT_MS) {
            suspendCancellableCoroutine<Location?> { cont ->
                val listener =
                    object : LocationListener {
                        override fun onLocationChanged(location: Location) {
                            manager.removeUpdates(this)
                            if (cont.isActive) cont.resume(location)
                        }
                    }
                cont.invokeOnCancellation { manager.removeUpdates(listener) }
                manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
            }
        }
    return location?.let {
        Fix(
            latitude = it.latitude,
            longitude = it.longitude,
            accuracyMetres = if (it.hasAccuracy()) it.accuracy.toDouble() else null,
            mocked = LocationCompat.isMock(it),
        )
    }
}
