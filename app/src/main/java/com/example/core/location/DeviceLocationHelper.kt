package com.example.core.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class GpsLocationResult(
    val latitude: Double,
    val longitude: Double,
    val resolvedLocality: String?,
    val resolvedPin: String?,
    val matchedNode: IndiaLocationNode
)

object DeviceLocationHelper {
    @SuppressLint("MissingPermission")
    suspend fun detectCurrentLocation(context: Context): Result<GpsLocationResult> = withContext(Dispatchers.IO) {
        try {
            val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                ?: return@withContext Result.failure(IllegalStateException("Location service unavailable"))

            val providers = listOf(
                LocationManager.NETWORK_PROVIDER,
                LocationManager.GPS_PROVIDER,
                LocationManager.PASSIVE_PROVIDER
            )
            var bestLocation: Location? = null
            for (provider in providers) {
                if (runCatching { locationManager.isProviderEnabled(provider) }.getOrDefault(false)) {
                    val loc = runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
                    if (loc != null && (bestLocation == null || loc.accuracy < bestLocation.accuracy)) {
                        bestLocation = loc
                    }
                }
            }

            val loc = bestLocation
                ?: return@withContext Result.failure(
                    IllegalStateException("No GPS fix available yet. Select your Indian State, District, or PIN manually.")
                )

            var locality: String? = null
            var pin: String? = null
            if (Geocoder.isPresent()) {
                runCatching {
                    val geocoder = Geocoder(context, Locale("en", "IN"))
                    @Suppress("DEPRECATION")
                    val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        geocoder.getFromLocation(loc.latitude, loc.longitude, 1)
                    } else {
                        geocoder.getFromLocation(loc.latitude, loc.longitude, 1)
                    }
                    val first = addresses?.firstOrNull()
                    locality = first?.locality ?: first?.subAdminArea ?: first?.adminArea
                    pin = first?.postalCode
                }
            }

            val matched = IndiaLocationDirectory.nearestLocation(loc.latitude, loc.longitude)
            Result.success(
                GpsLocationResult(
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    resolvedLocality = locality,
                    resolvedPin = pin,
                    matchedNode = matched
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
