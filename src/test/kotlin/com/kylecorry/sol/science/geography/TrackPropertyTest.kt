package com.kylecorry.sol.science.geography

import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.everySample
import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.random.Random

/** Eastbound and westbound equatorial tracks, including dateline crossings, with points on either side. */
internal class TrackPropertyTest {

    private data class Track(val start: Coordinate, val end: Coordinate, val point: Coordinate)

    /** Stay away from the endpoints so the perpendicular falls inside the segment. */
    private fun Random.track(): Track {
        val longitude = nextDouble(-180.0, 180.0)
        val direction = if (nextBoolean()) 1 else -1
        return Track(
            Coordinate(0.0, longitude),
            Coordinate(0.0, longitude + direction * 5),
            Coordinate(nextDouble(-2.0, 2.0), longitude + direction * nextDouble(0.1, 4.9))
        )
    }

    @Test
    fun `the nearest point on the equator preserves longitude`() {
        checkThat(everySample { track() }).satisfies { (start, end, point) ->
            val nearest = Geography.getNearestPoint(point, start, end)
            // Allow half a meter for Float distances and bearings over up to 550 km.
            nearest.distanceTo(Coordinate(0.0, point.longitude)) < 0.5f
        }
    }

    @Test
    fun `reversing the track reverses the sign of cross track distance`() {
        checkThat(everySample { track() }).satisfies { (start, end, point) ->
            val forward = Geography.getCrossTrackDistance(point, start, end)
            val reverse = Geography.getCrossTrackDistance(point, end, start)
            // Each direction rounds a different starting bearing to Float.
            abs(forward.value + reverse.value) < 0.5f
        }
    }

    @Test
    fun `moving north or south of the equator preserves along track distance`() {
        checkThat(everySample { track() }).satisfies { (start, end, point) ->
            val along = Geography.getAlongTrackDistance(point, start, end)
            val expected = start.distanceTo(Coordinate(0.0, point.longitude), highAccuracy = false)
            // Allow half a meter for Float distances and bearings over up to 550 km.
            abs(along.value - expected) < 0.5f
        }
    }
}
