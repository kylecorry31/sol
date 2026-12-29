package com.kylecorry.sol.units

import com.kylecorry.lynx.checkProperty
import com.kylecorry.lynx.verifyForAll
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.random.Random

class UnitConversionPropertyTest {

    private fun <U> roundTrips(units: List<U>, roundTrip: (value: Float, from: U, to: U) -> Float) {
        verifyForAll(units.flatMap { from -> units.map { from to it } }) { (from, to) ->
            checkProperty(200, seed = 1, generate = { nextDouble(-1000.0, 1000.0).toFloat() }) { value ->
                abs(roundTrip(value, from, to) - value) <= 1e-3f + abs(value) * 1e-5f
            }
            true
        }
    }

    @Test
    fun conversionsCanBeInverted() {
        roundTrips(DistanceUnits.entries) { v, a, b -> Distance.from(v, a).convertTo(b).convertTo(a).value }
        roundTrips(TemperatureUnits.entries) { v, a, b -> Temperature.from(v, a).convertTo(b).convertTo(a).value }
        roundTrips(PressureUnits.entries) { v, a, b -> Pressure.from(v, a).convertTo(b).convertTo(a).value }
        roundTrips(WeightUnits.entries) { v, a, b -> Weight.from(v, a).convertTo(b).convertTo(a).value }
        roundTrips(VolumeUnits.entries) { v, a, b -> Volume.from(v, a).convertTo(b).convertTo(a).value }
        roundTrips(EnergyUnits.entries) { v, a, b -> Energy.from(v, a).convertTo(b).convertTo(a).value }
        roundTrips(DistanceUnits.entries.flatMap { d -> TimeUnits.entries.map { d to it } }) { v, a, b ->
            Speed.from(v, a.first, a.second).convertTo(b.first, b.second).convertTo(a.first, a.second).value
        }
    }
}
