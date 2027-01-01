package com.huddlz.app.discover

import android.Manifest
import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.annotation.RequiresPermission
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.huddlz.app.data.Place
import java.io.IOException
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Cities that go by this name, or null when the phone can't look them up right now. */
suspend fun Context.findPlaces(name: String): List<Place>? =
    addresses({ getFromLocationName(name, 5, it) }, { @Suppress("DEPRECATION") getFromLocationName(name, 5) })
        ?.map { Place(it.label(), it.latitude, it.longitude) }
        ?.distinctBy { it.name }

/** Roughly where the phone is, or null when it can't tell. */
@RequiresPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
suspend fun Context.currentPlace(): Place? {
    val location = location() ?: return null
    val address = addresses(
        { getFromLocation(location.latitude, location.longitude, 1, it) },
        { @Suppress("DEPRECATION") getFromLocation(location.latitude, location.longitude, 1) },
    )?.firstOrNull()
    return Place(address?.label() ?: "Current location", location.latitude, location.longitude)
}

@RequiresPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
private suspend fun Context.location(): Location? {
    val manager = getSystemService(LocationManager::class.java)
    val sources = listOf("fused", LocationManager.NETWORK_PROVIDER).filter { it in manager.getProviders(true) }
    return sources.firstNotNullOfOrNull { source ->
        withTimeoutOrNull(10.seconds) {
            suspendCancellableCoroutine { waiting ->
                val cancel = CancellationSignal()
                waiting.invokeOnCancellation { cancel.cancel() }
                LocationManagerCompat.getCurrentLocation(manager, source, cancel, ContextCompat.getMainExecutor(this@location)) { waiting.resume(it) }
            }
        }
    }
}

private suspend fun Context.addresses(
    ask: Geocoder.(Geocoder.GeocodeListener) -> Unit,
    askBeforeAndroid13: Geocoder.() -> List<Address>?,
): List<Address>? {
    if (!Geocoder.isPresent()) return null
    val geocoder = Geocoder(this)
    return withTimeoutOrNull(10.seconds) {
        if (Build.VERSION.SDK_INT >= 33) suspendCancellableCoroutine { waiting ->
            geocoder.ask(object : Geocoder.GeocodeListener {
                override fun onGeocode(addresses: List<Address>) = waiting.resume(addresses)
                override fun onError(message: String?) = waiting.resume(null)
            })
        } else withContext(Dispatchers.IO) {
            try {
                geocoder.askBeforeAndroid13().orEmpty()
            } catch (_: IOException) {
                null
            }
        }
    }
}

/** "St. Augustine, Florida", with the country when it isn't this phone's own. */
private fun Address.label(): String = listOfNotNull(
    locality ?: subLocality ?: subAdminArea ?: featureName,
    adminArea,
    countryName.takeIf { countryCode != Locale.getDefault().country },
).distinct().joinToString(", ")
