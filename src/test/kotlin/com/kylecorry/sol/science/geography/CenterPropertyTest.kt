package com.kylecorry.sol.science.geography

import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.edgeCaseDouble
import com.kylecorry.lynx.edgeCaseInt
import com.kylecorry.lynx.everySample
import com.kylecorry.sol.tests.coordinate
import com.kylecorry.sol.units.Bearing
import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Test
import kotlin.random.Random

/**
 * The center of a group of locations.
 * Generated: 1 to 8 locations up to about 8,900 km from a location anywhere on Earth, so that groups often cross the
 * antimeridian or surround a pole.
 */
class CenterPropertyTest {

    private data class Cluster(val middle: Coordinate, val radius: Double, val points: List<Coordinate>)

    // The radius is under a quarter of the way around the Earth, beyond which a group has no meaningful center
    private fun Random.cluster(): Cluster {
        val middle = coordinate()
        val radius = edgeCaseDouble(1.0, 80.0)
        val points = List(edgeCaseInt(1..8)) {
            val distance = edgeCaseDouble(0.0, radius) * METERS_PER_DEGREE
            middle.plus(distance, Bearing.from(edgeCaseDouble(0.0, 360.0).toFloat()))
        }
        return Cluster(middle, radius, points)
    }

    private fun Random.turned() = cluster() to edgeCaseDouble(-180.0, 180.0)

    private fun turn(location: Coordinate, degrees: Double) =
        Coordinate(location.latitude, location.longitude + degrees)

    // Allows for the float precision of the angle between them, about 0.03 degrees near zero
    @Test
    fun `the center is no farther from the middle of a group than its farthest location can be`() {
        checkThat(everySample(1000) { cluster() }).satisfies { cluster ->
            val center = Geography.getCenter(cluster.points)
            center != null && center.degreesBetween(cluster.middle) <= cluster.radius + 0.05
        }
    }

    @Test
    fun `turning locations around the Earth turns their center with them`() {
        checkThat(everySample(1000) { turned() }).satisfies { (cluster, degrees) ->
            val center = checkNotNull(Geography.getCenter(cluster.points))
            val moved = checkNotNull(Geography.getCenter(cluster.points.map { turn(it, degrees) }))
            moved.degreesBetween(turn(center, degrees)) <= 0.05
        }
    }

    private companion object {
        const val METERS_PER_DEGREE = 111_195.0
    }
}
