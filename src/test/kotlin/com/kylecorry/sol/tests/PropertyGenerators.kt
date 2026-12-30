package com.kylecorry.sol.tests

import com.kylecorry.lynx.edgeDouble
import com.kylecorry.sol.units.Coordinate
import kotlin.random.Random

/** Anywhere on Earth, favoring the poles, the antimeridian and zero */
fun Random.coordinate(maxLatitude: Double = 90.0): Coordinate {
    return Coordinate(edgeDouble(-maxLatitude, maxLatitude), edgeDouble(-180.0, 180.0))
}
