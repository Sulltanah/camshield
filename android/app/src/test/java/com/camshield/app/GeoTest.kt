package com.camshield.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos

/**
 * Unit tests for the geometry used by CamShield (see report, Chapter 5, unit testing).
 * Run: right-click this file -> Run 'GeoTest', or ./gradlew test
 */
class GeoTest {

    // Sample room on the university campus (convex, 5 corners)
    private val room = listOf(
        LatLng(24.81492, 46.71141),
        LatLng(24.81518, 46.71184),
        LatLng(24.81501, 46.71232),
        LatLng(24.81465, 46.71219),
        LatLng(24.81459, 46.71166),
    )
    private val centre = LatLng(24.81490, 46.71188)
    private val mPerDegLng = 111_320.0 * cos(Math.toRadians(24.8150))

    // L-shaped (concave) zone: 60 m x 60 m with a 30 m x 30 m notch in the north-east corner
    private val la = 24.8213
    private val lo = 46.7161
    private val dLa = 30 / 110_540.0
    private val dLo = 30 / (111_320.0 * cos(Math.toRadians(la)))
    private val lShape = listOf(
        LatLng(la, lo), LatLng(la, lo + 2 * dLo), LatLng(la + dLa, lo + 2 * dLo),
        LatLng(la + dLa, lo + dLo), LatLng(la + 2 * dLa, lo + dLo), LatLng(la + 2 * dLa, lo),
    )

    /** Same rule as EnforcementService.onLocation (without Android types). */
    private fun decide(p: LatLng, zones: List<List<LatLng>>, accuracy: Double, mock: Boolean): String {
        if (mock) return "FAKE_LOCATION"
        if (zones.any { Geo.contains(p, it) }) return "INSIDE_ZONE"
        val nearest = zones.minOf { Geo.distanceToEdgeMeters(p, it) }
        return if (nearest <= accuracy) "NEAR_EDGE" else "NONE"
    }

    @Test fun t01_centreIsInside() = assertTrue(Geo.contains(centre, room))

    @Test fun t02_farPointIsOutside() {
        val p = LatLng(24.81490, 46.71232 + 120 / mPerDegLng)
        assertFalse(Geo.contains(p, room))
        assertEquals(120.6, Geo.distanceToEdgeMeters(p, room), 1.0)
    }

    @Test fun t03_cornerOrderDoesNotMatter() = assertTrue(Geo.contains(centre, room.reversed()))

    @Test fun t04_insideLShape() = assertTrue(Geo.contains(LatLng(la + dLa / 2, lo + 1.5 * dLo), lShape))

    @Test fun t05_notchOfLShapeIsOutside() = assertFalse(Geo.contains(LatLng(la + 1.5 * dLa, lo + 1.5 * dLo), lShape))

    @Test fun t06_invalidZoneIsNeverInside() = assertFalse(Geo.contains(centre, room.take(2)))

    @Test fun t07_distanceJustOutsideCorner() {
        val p = LatLng(24.81501, 46.71232 + 5 / mPerDegLng)
        assertFalse(Geo.contains(p, room))
        assertEquals(5.0, Geo.distanceToEdgeMeters(p, room), 0.5)
    }

    @Test fun d01_to_d05_decisionRule() {
        val zones = listOf(room)
        val near = LatLng(24.81501, 46.71232 + 5 / mPerDegLng)
        val far = LatLng(24.81490, 46.71232 + 120 / mPerDegLng)
        assertEquals("INSIDE_ZONE", decide(centre, zones, 8.0, false))
        assertEquals("NEAR_EDGE", decide(near, zones, 12.0, false))
        assertEquals("NONE", decide(near, zones, 3.0, false))
        assertEquals("NONE", decide(far, zones, 10.0, false))
        assertEquals("FAKE_LOCATION", decide(far, zones, 10.0, true))
    }
}
