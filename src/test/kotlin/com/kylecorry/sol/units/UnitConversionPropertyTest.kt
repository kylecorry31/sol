package com.kylecorry.sol.units

import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.edgeCaseFloat
import com.kylecorry.lynx.everyPair
import com.kylecorry.lynx.everySample
import org.junit.jupiter.api.Test
import kotlin.math.abs

/**
 * Converting measurements between units.
 * Generated: every pair of units of every kind of measurement, each with values from -1000 to 1000.
 */
class UnitConversionPropertyTest {

    // Checks every pair of units. The tolerance grows with the value to allow for float rounding.
    private fun <U> roundTrips(units: List<U>, roundTrip: (value: Float, from: U, to: U) -> Float) {
        checkThat(everyPair(units, units)).satisfies { from, to ->
            checkThat(everySample(20) { edgeCaseFloat(-1000f, 1000f) }).satisfies { value ->
                abs(roundTrip(value, from, to) - value) <= 1e-3f + abs(value) * 1e-5f
            }
            true
        }
    }

    @Test
    fun `converting to another unit and back gives the same value`() {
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
