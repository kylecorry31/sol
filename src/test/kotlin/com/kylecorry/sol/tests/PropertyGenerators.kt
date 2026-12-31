package com.kylecorry.sol.tests

import com.kylecorry.lynx.edgeCaseDouble
import com.kylecorry.sol.units.Coordinate
import kotlin.random.Random

/** Anywhere on Earth, favoring the poles, the antimeridian and zero */
fun Random.coordinate(maxLatitude: Double = 90.0): Coordinate {
    return Coordinate(edgeCaseDouble(-maxLatitude, maxLatitude), edgeCaseDouble(-180.0, 180.0))
}
