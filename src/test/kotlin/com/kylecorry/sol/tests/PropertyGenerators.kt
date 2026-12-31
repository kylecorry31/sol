package com.kylecorry.sol.tests

import com.kylecorry.lynx.anyDouble
import com.kylecorry.lynx.anyInt
import com.kylecorry.lynx.anyValue
import com.kylecorry.lynx.value
import com.kylecorry.sol.units.Coordinate

/** Anywhere on Earth, favoring the poles, the antimeridian and zero */
fun anyCoordinate(maxLatitude: Double = 90.0) = anyValue {
    Coordinate(anyDouble(-maxLatitude, maxLatitude).value, anyDouble(-180.0, 180.0).value)
}

/** The [items] in any order, with each order equally likely. Failures shrink toward the original order. */
fun <T> anyShuffled(items: List<T>) = anyValue {
    val remaining = items.toMutableList()
    List(items.size) { remaining.removeAt(anyInt(0, remaining.lastIndex, favorEdgeCases = false).value) }
}
