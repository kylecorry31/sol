package com.kylecorry.sol.science.astronomy

enum class SunTimesMode(internal val altitude: Double) {
    Actual(-0.8333),
    Civil(-6.0),
    Nautical(-12.0),
    Astronomical(-18.0)
}
