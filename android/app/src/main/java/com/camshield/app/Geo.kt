package com.camshield.app

import kotlin.math.cos
import kotlin.math.sqrt

data class LatLng(val lat: Double, val lng: Double)

data class Zone(val id: String, val name: String, val points: List<LatLng>)

/**
 * Geometry used by CamShield.
 * Android's Geofencing API only supports circles, so polygons are checked here.
 */
object Geo {

    /**
     * Point-in-polygon using the ray-casting algorithm:
     * cast a horizontal ray from the point and count how many polygon edges it crosses.
     * Odd = inside, even = outside.
     */
    fun contains(p: LatLng, polygon: List<LatLng>): Boolean {
        if (polygon.size < 3) return false
        var inside = false
        var j = polygon.size - 1
        for (i in polygon.indices) {
            val xi = polygon[i].lng
            val yi = polygon[i].lat
            val xj = polygon[j].lng
            val yj = polygon[j].lat
            val crosses = (yi > p.lat) != (yj > p.lat) &&
                p.lng < (xj - xi) * (p.lat - yi) / (yj - yi) + xi
            if (crosses) inside = !inside
            j = i
        }
        return inside
    }

    /**
     * Shortest distance in metres from the point to the polygon's edges.
     * Uses a flat local projection, which is accurate enough for building-sized zones.
     */
    fun distanceToEdgeMeters(p: LatLng, polygon: List<LatLng>): Double {
        if (polygon.size < 2) return Double.MAX_VALUE
        val mPerDegLat = 110_540.0
        val mPerDegLng = 111_320.0 * cos(Math.toRadians(p.lat))
        fun toXY(q: LatLng) = Pair((q.lng - p.lng) * mPerDegLng, (q.lat - p.lat) * mPerDegLat)

        var best = Double.MAX_VALUE
        for (i in polygon.indices) {
            val (ax, ay) = toXY(polygon[i])
            val (bx, by) = toXY(polygon[(i + 1) % polygon.size])
            val d = distanceOriginToSegment(ax, ay, bx, by)
            if (d < best) best = d
        }
        return best
    }

    private fun distanceOriginToSegment(ax: Double, ay: Double, bx: Double, by: Double): Double {
        val dx = bx - ax
        val dy = by - ay
        val lenSq = dx * dx + dy * dy
        val t = if (lenSq == 0.0) 0.0 else (-(ax * dx + ay * dy) / lenSq).coerceIn(0.0, 1.0)
        val cx = ax + t * dx
        val cy = ay + t * dy
        return sqrt(cx * cx + cy * cy)
    }
}
