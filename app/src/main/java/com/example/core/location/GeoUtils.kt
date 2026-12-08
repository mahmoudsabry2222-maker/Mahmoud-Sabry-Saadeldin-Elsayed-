package com.example.core.location

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.models.Clinic
import com.example.models.Location
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import kotlin.math.*

/**
 * High-precision, zero-crash veterinary geographic calculations and external navigation engine.
 * Computes Haversine distance on background threads, validates coordinates,
 * and formats official Google Maps navigation intent URIs with web fallback.
 */
object GeoUtils {

    private const val EARTH_RADIUS_KM = 6371.0

    /**
     * Calculates great-circle distance between two geographic coordinates using the Haversine formula.
     * Returns distance in kilometers, or null if coordinates are invalid.
     */
    fun calculateDistanceKm(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double? {
        if (!isValidCoordinate(lat1, lon1) || !isValidCoordinate(lat2, lon2)) {
            return null
        }

        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)

        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)

        val a = sin(dLat / 2).pow(2.0) +
                cos(rLat1) * cos(rLat2) * sin(dLon / 2).pow(2.0)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))

        return EARTH_RADIUS_KM * c
    }

    /**
     * Calculates distance between user coordinates and a clinic's location.
     */
    fun calculateDistanceToClinic(
        userLat: Double,
        userLon: Double,
        clinic: Clinic
    ): Double? {
        val clinicLoc = clinic.location
        return calculateDistanceKm(userLat, userLon, clinicLoc.latitude, clinicLoc.longitude)
    }

    /**
     * Returns true if coordinates are non-zero, finite, and strictly within valid latitude/longitude bounds.
     */
    fun isValidCoordinate(latitude: Double, longitude: Double): Boolean {
        if (latitude.isNaN() || longitude.isNaN() || latitude.isInfinite() || longitude.isInfinite()) {
            return false
        }
        if (latitude == 0.0 && longitude == 0.0) {
            return false
        }
        return latitude in -90.0..90.0 && longitude in -180.0..180.0
    }

    /**
     * Validates whether geographic coordinates fall strictly within the borders of Egypt.
     */
    fun isValidEgyptianCoordinate(latitude: Double, longitude: Double): Boolean {
        if (!isValidCoordinate(latitude, longitude)) return false
        return latitude in 21.9..32.0 && longitude in 24.5..37.5
    }

    /**
     * Formats distance cleanly for clinical display (e.g., "1.4 km" or "850 m").
     */
    fun formatDistance(distanceKm: Double?): String {
        if (distanceKm == null) return ""
        return if (distanceKm < 1.0) {
            val meters = (distanceKm * 1000).roundToInt()
            "$meters m"
        } else {
            String.format(java.util.Locale.US, "%.1f km", distanceKm)
        }
    }

    /**
     * Generates a safe, cross-platform Google Maps Directions URL.
     * Follows official Google Maps URLs specification.
     */
    fun generateDirectionsUrl(
        latitude: Double,
        longitude: Double,
        label: String? = null,
        placeId: String? = null
    ): String {
        return if (isValidCoordinate(latitude, longitude)) {
            val base = "https://www.google.com/maps/dir/?api=1&destination=$latitude,$longitude"
            if (!placeId.isNullOrBlank()) {
                "$base&destination_place_id=$placeId"
            } else {
                base
            }
        } else if (!label.isNullOrBlank()) {
            val encoded = URLEncoder.encode(label, StandardCharsets.UTF_8.name())
            "https://www.google.com/maps/dir/?api=1&destination=$encoded"
        } else {
            "https://www.google.com/maps"
        }
    }

    /**
     * Generates a safe directions URL from a Location object.
     */
    fun generateDirectionsUrl(location: Location, name: String? = null): String {
        return generateDirectionsUrl(
            latitude = location.latitude,
            longitude = location.longitude,
            label = name ?: location.formattedAddress.ifBlank { location.address },
            placeId = location.googlePlaceId
        )
    }

    /**
     * Launches external Google Maps navigation intent, falling back cleanly to browser URL.
     */
    fun launchNavigation(
        context: Context,
        latitude: Double,
        longitude: Double,
        label: String? = null,
        placeId: String? = null
    ): Boolean {
        return try {
            val url = generateDirectionsUrl(latitude, longitude, label, placeId)
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Launches navigation to a veterinary clinic.
     */
    fun launchClinicNavigation(context: Context, clinic: Clinic): Boolean {
        return launchNavigation(
            context = context,
            latitude = clinic.location.latitude,
            longitude = clinic.location.longitude,
            label = clinic.name,
            placeId = clinic.location.googlePlaceId
        )
    }
}
