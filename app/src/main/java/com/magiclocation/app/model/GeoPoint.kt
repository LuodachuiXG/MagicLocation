package com.magiclocation.app.model

import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private const val EARTH_RADIUS_METERS = 6_371_000.0

data class GeoPoint(val latitude: Double, val longitude: Double) {
    init {
        require(latitude.isFinite() && latitude in -90.0..90.0) { "纬度应在 -90 到 90 之间" }
        require(longitude.isFinite() && longitude in -180.0..180.0) { "经度应在 -180 到 180 之间" }
    }

    fun moved(distanceMeters: Double, bearingDegrees: Double): GeoPoint {
        val angularDistance = distanceMeters / EARTH_RADIUS_METERS
        val bearing = Math.toRadians(bearingDegrees)
        val startLatitude = Math.toRadians(latitude)
        val startLongitude = Math.toRadians(longitude)
        val endLatitude = kotlin.math.asin(
            sin(startLatitude) * cos(angularDistance) +
                cos(startLatitude) * sin(angularDistance) * cos(bearing)
        )
        val endLongitude = startLongitude + atan2(
            sin(bearing) * sin(angularDistance) * cos(startLatitude),
            cos(angularDistance) - sin(startLatitude) * sin(endLatitude)
        )
        return GeoPoint(
            latitude = Math.toDegrees(endLatitude).coerceIn(-90.0, 90.0),
            longitude = normalizeLongitude(Math.toDegrees(endLongitude))
        )
    }

    fun interpolateTo(target: GeoPoint, fraction: Double): GeoPoint {
        val progress = fraction.coerceIn(0.0, 1.0)
        val longitudeDelta = ((target.longitude - longitude + 540.0) % 360.0) - 180.0
        return GeoPoint(
            latitude = latitude + (target.latitude - latitude) * progress,
            longitude = normalizeLongitude(longitude + longitudeDelta * progress)
        )
    }

    fun distanceTo(other: GeoPoint): Double {
        val latitudeDelta = Math.toRadians(other.latitude - latitude)
        val longitudeDelta = Math.toRadians(other.longitude - longitude)
        val startLatitude = Math.toRadians(latitude)
        val endLatitude = Math.toRadians(other.latitude)
        val a = sin(latitudeDelta / 2) * sin(latitudeDelta / 2) +
            cos(startLatitude) * cos(endLatitude) *
            sin(longitudeDelta / 2) * sin(longitudeDelta / 2)
        return EARTH_RADIUS_METERS * 2 * atan2(kotlin.math.sqrt(a), kotlin.math.sqrt(1 - a))
    }

    fun bearingTo(other: GeoPoint): Float {
        val startLatitude = Math.toRadians(latitude)
        val endLatitude = Math.toRadians(other.latitude)
        val longitudeDelta = Math.toRadians(other.longitude - longitude)
        val y = sin(longitudeDelta) * cos(endLatitude)
        val x = cos(startLatitude) * sin(endLatitude) -
            sin(startLatitude) * cos(endLatitude) * cos(longitudeDelta)
        return ((Math.toDegrees(atan2(y, x)) + 360.0) % 360.0).toFloat()
    }

    fun coordinates(): String = String.format(Locale.US, "%.6f, %.6f", latitude, longitude)

    companion object {
        val Default = GeoPoint(30.243500, 120.150000)

        fun parse(latitude: String, longitude: String): GeoPoint? {
            val lat = latitude.trim().toDoubleOrNull() ?: return null
            val lon = longitude.trim().toDoubleOrNull() ?: return null
            return runCatching { GeoPoint(lat, lon) }.getOrNull()
        }

        fun parseCoordinates(value: String): GeoPoint? {
            val parts = value.replace("(", "").replace(")", "")
                .split(",", "，", " ")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            if (parts.size != 2) return null
            return parse(parts[0], parts[1])
        }

        private fun normalizeLongitude(value: Double): Double = ((value + 540.0) % 360.0) - 180.0
    }
}

enum class MovementMode { JUMP, ROUTE }

enum class SessionStatus { STOPPED, STARTING, RUNNING, ERROR }

enum class Direction(val bearingDegrees: Double) {
    NORTH(0.0),
    EAST(90.0),
    SOUTH(180.0),
    WEST(270.0)
}
