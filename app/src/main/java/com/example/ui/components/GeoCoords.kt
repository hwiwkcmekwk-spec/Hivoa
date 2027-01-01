package com.example.ui.components

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Shared geographic coordinate for country-centroid geodesic calculations.
 */
data class GeoCoord(val latDeg: Double, val lonDeg: Double)

/**
 * Approximate country centroid coordinates used strictly for real-geo radar azimuth
 * and map arc rendering. Never used to invent user origin when IP geo is unknown.
 */
object GeoCoords {
    val BY_COUNTRY: Map<String, GeoCoord> = mapOf(
        "IR" to GeoCoord(35.69, 51.39),
        "DE" to GeoCoord(50.11, 8.68),
        "NL" to GeoCoord(52.37, 4.90),
        "FI" to GeoCoord(60.17, 24.94),
        "FR" to GeoCoord(48.86, 2.35),
        "GB" to GeoCoord(51.51, -0.13),
        "UK" to GeoCoord(51.51, -0.13),
        "US" to GeoCoord(38.90, -77.04),
        "CA" to GeoCoord(43.65, -79.38),
        "SE" to GeoCoord(59.33, 18.07),
        "CH" to GeoCoord(47.37, 8.54),
        "AT" to GeoCoord(48.21, 16.37),
        "PL" to GeoCoord(52.23, 21.01),
        "TR" to GeoCoord(41.01, 28.98),
        "AE" to GeoCoord(25.20, 55.27),
        "SG" to GeoCoord(1.35, 103.82),
        "JP" to GeoCoord(35.68, 139.69),
        "KR" to GeoCoord(37.57, 126.98),
        "HK" to GeoCoord(22.32, 114.17),
        "AU" to GeoCoord(-33.87, 151.21),
        "IT" to GeoCoord(41.90, 12.50),
        "ES" to GeoCoord(40.42, -3.70),
        "RO" to GeoCoord(44.43, 26.10),
        "RU" to GeoCoord(55.76, 37.62),
        "IN" to GeoCoord(19.08, 72.88),
        "BR" to GeoCoord(-23.55, -46.63),
        "MX" to GeoCoord(23.63, -102.55),
        "ZA" to GeoCoord(-30.55, 22.93),
        "NO" to GeoCoord(59.91, 10.75),
        "DK" to GeoCoord(55.68, 12.57),
        "BE" to GeoCoord(50.85, 4.35),
        "CZ" to GeoCoord(50.08, 14.44),
        "HU" to GeoCoord(47.50, 19.04),
        "BG" to GeoCoord(42.70, 23.32),
        "UA" to GeoCoord(50.45, 30.52),
        "EE" to GeoCoord(59.44, 24.75),
        "LV" to GeoCoord(56.95, 24.11),
        "LT" to GeoCoord(54.69, 25.28),
        "IE" to GeoCoord(53.35, -6.26),
        "LU" to GeoCoord(49.81, 6.12),
        "PT" to GeoCoord(38.72, -9.14),
        "IL" to GeoCoord(32.09, 34.78),
        "KZ" to GeoCoord(48.01, 66.92),
        "AM" to GeoCoord(40.06, 45.03),
        "GE" to GeoCoord(42.31, 43.35),
        "TW" to GeoCoord(25.03, 121.57),
        "MY" to GeoCoord(3.14, 101.69),
        "TH" to GeoCoord(13.76, 100.50)
    )

    fun lookupCountry(code: String?): GeoCoord? {
        val norm = code?.trim()?.uppercase().orEmpty()
        if (norm.isBlank() || norm == "CDN" || norm == "XX") return null
        return BY_COUNTRY[norm]
    }

    /**
     * Computes initial great-circle bearing in degrees [0, 360) from [origin] to [dest],
     * where 0° is North and 90° is East.
     */
    fun bearingDegrees(origin: GeoCoord, dest: GeoCoord): Float {
        val lat1 = Math.toRadians(origin.latDeg)
        val lat2 = Math.toRadians(dest.latDeg)
        val dLon = Math.toRadians(dest.lonDeg - origin.lonDeg)
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        val deg = atan2(y, x) * (180.0 / PI)
        return ((deg + 360.0) % 360.0).toFloat()
    }

    fun haversineKm(a: GeoCoord, b: GeoCoord): Int {
        val r = 6371.0
        val dLat = Math.toRadians(b.latDeg - a.latDeg)
        val dLon = Math.toRadians(b.lonDeg - a.lonDeg)
        val s = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(a.latDeg)) * cos(Math.toRadians(b.latDeg)) *
            sin(dLon / 2) * sin(dLon / 2)
        return (r * 2 * atan2(sqrt(s), sqrt(1 - s))).roundToInt()
    }
}
