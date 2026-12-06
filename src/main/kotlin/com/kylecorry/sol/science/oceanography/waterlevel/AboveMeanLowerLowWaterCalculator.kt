package com.kylecorry.sol.science.oceanography.waterlevel

import com.kylecorry.sol.science.oceanography.Oceanography
import com.kylecorry.sol.science.oceanography.TidalHarmonic
import java.time.ZonedDateTime

/**
 * Calculates the water level above mean lower low water (MLLW), the datum that NOAA tide predictions use
 */
class AboveMeanLowerLowWaterCalculator(private val harmonics: List<TidalHarmonic>) : IWaterLevelCalculator {
    private val calculator = HarmonicWaterLevelCalculator(harmonics)
    private val datum by lazy { Oceanography.getMeanLowerLowWater(harmonics) }

    override fun calculate(time: ZonedDateTime): Float {
        return calculator.calculate(time) - datum
    }
}
