package com.example.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

data class GpsSnapshot(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Double,
    val addressLabel: String
)

object LocationTracker {

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun captureCurrentLocation(context: Context): GpsSnapshot? {
        if (!hasLocationPermission(context)) return null
        val appContext = context.applicationContext
        val fusedClient = LocationServices.getFusedLocationProviderClient(appContext)

        val location: Location? = try {
            val tokenSource = CancellationTokenSource()
            withTimeoutOrNull(7000L) {
                fusedClient.getCurrentLocation(
                    Priority.PRIORITY_HIGH_ACCURACY,
                    tokenSource.token
                ).await()
            } ?: fusedClient.lastLocation.await()
        } catch (_: Exception) {
            null
        } ?: getFallbackLastKnownLocation(appContext)

        if (location == null) return null

        val addressLabel = resolveAddressLabel(appContext, location.latitude, location.longitude)
        return GpsSnapshot(
            latitude = location.latitude,
            longitude = location.longitude,
            accuracyMeters = location.accuracy.toDouble().coerceAtLeast(1.0),
            addressLabel = addressLabel
        )
    }

    @SuppressLint("MissingPermission")
    private fun getFallbackLastKnownLocation(context: Context): Location? {
        return try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
            val gps = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            val net = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            when {
                gps != null && net != null -> if (gps.time >= net.time) gps else net
                gps != null -> gps
                else -> net
            }
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun resolveAddressLabel(
        context: Context,
        lat: Double,
        lng: Double
    ): String = withContext(Dispatchers.IO) {
        val fallback = String.format(Locale.US, "GPS %.5f, %.5f", lat, lng)
        try {
            if (!Geocoder.isPresent()) return@withContext fallback
            val geocoder = Geocoder(context, Locale.getDefault())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                @Suppress("DEPRECATION")
                val list = geocoder.getFromLocation(lat, lng, 1)
                val first = list?.firstOrNull() ?: return@withContext fallback
                listOfNotNull(first.subLocality, first.locality, first.postalCode)
                    .filter { it.isNotBlank() }
                    .joinToString(", ")
                    .ifBlank { first.getAddressLine(0) ?: fallback }
            } else {
                @Suppress("DEPRECATION")
                val list = geocoder.getFromLocation(lat, lng, 1)
                val first = list?.firstOrNull() ?: return@withContext fallback
                listOfNotNull(first.subLocality, first.locality, first.postalCode)
                    .filter { it.isNotBlank() }
                    .joinToString(", ")
                    .ifBlank { first.getAddressLine(0) ?: fallback }
            }
        } catch (_: Exception) {
            fallback
        }
    }
}
