package com.kylecorry.sol.science.acoustics

import kotlin.math.PI
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class AcousticsTest {

    @ParameterizedTest
    @CsvSource(
        // ISO 9613-2 table 2, dB/km at 20 C and 70% humidity
        "125, 0.3",
        "250, 1.1",
        "500, 2.8",
        "1000, 5.0",
        "2000, 9.0",
        "4000, 22.9",
        "8000, 76.6"
    )
    fun absorbsSoundInAirLikeIso9613(hertz: Float, decibelsPerKilometer: Float) {
        val absorption = Acoustics.getAtmosphericAbsorption(hertz, celsius = 20f, humidityPercent = 70f) * 1000f
        assertEquals(decibelsPerKilometer, absorption, 0.05f + decibelsPerKilometer * 0.03f)
    }

    @Test
    fun transmitsLessOfHigherFrequenciesOverDistance() {
        assertEquals(1f, Acoustics.getAirTransmission(4000f, 0f, 20f, 70f), 0.0001f)
        assertEquals(0.0049f, Acoustics.getAirTransmission(4000f, 1000f, 20f, 70f), 0.01f)
        assertTrue(Acoustics.getAirTransmission(8000f, 100f, 20f, 70f) < Acoustics.getAirTransmission(1000f, 100f, 20f, 70f))
    }

    @Test
    fun losesHalfThePowerAtLowerFrequenciesFurtherAwayAndThroughFoliage() {
        val near = Acoustics.getHalfPowerFrequency(30f, 20f, 70f)
        val far = Acoustics.getHalfPowerFrequency(300f, 20f, 70f)
        val foliage = Acoustics.getHalfPowerFrequency(30f, 20f, 70f, throughFoliage = true)

        assertTrue(far < near)
        assertTrue(foliage < near)
        val lost = (Acoustics.getAtmosphericAbsorption(far, 20f, 70f)) * 300f
        assertEquals(3f, lost, 0.5f)
    }

    @ParameterizedTest
    @CsvSource("1000, 0.06", "3000, 0.08", "6000, 0.09", "10000, 0.12")
    fun absorbsSoundInFoliageLikeIso9613(hertz: Float, decibelsPerMeter: Float) {
        assertEquals(decibelsPerMeter, Acoustics.getFoliageAbsorption(hertz))
    }

    @Test
    fun spreadsSoundOverDistance() {
        assertEquals(0.5f, Acoustics.getSphericalSpreading(20f, 10f))
        // A whole infinite line sums to pi / d
        assertEquals(PI.toFloat() / 5f, Acoustics.getLineSourceLoudness(-1e9f, 1e9f, 5f), 0.0001f)
        assertEquals(Acoustics.getLineSourceLoudness(0f, 10f, 5f), Acoustics.getLineSourceLoudness(-10f, 0f, 5f))
        // Doubling the radius of a ring always adds the same loudness
        assertEquals(Acoustics.getRingSourceLoudness(1f, 2f), Acoustics.getRingSourceLoudness(10f, 20f), 0.0001f)
        assertEquals(2f * PI.toFloat() * 0.6931f, Acoustics.getRingSourceLoudness(1f, 2f), 0.001f)
    }

    @Test
    fun radiatesWellOnceTheSurfaceIsLargeEnough() {
        assertEquals(546f, Acoustics.getRadiationCutoffFrequency(0.1f), 1f)
    }

    @Test
    fun anNWaveIsLoudestNearItsPeakFrequency() {
        val peak = 200f
        val loudest = (20..2000 step 5).maxBy { Acoustics.getNWavePower(it.toFloat(), peak) }
        assertEquals(peak, loudest.toFloat(), peak * 0.1f)
    }

    @ParameterizedTest
    @CsvSource("1, 3260", "3, 1086.67", "0.5, 6520")
    fun ringsBubblesAtTheMinnaertFrequency(radiusMillimeters: Float, hertz: Float) {
        assertEquals(hertz, Acoustics.getBubbleResonantFrequency(radiusMillimeters), 0.1f)
    }

    @Test
    fun smallerBubblesFadeFaster() {
        assertEquals(357.7f, Acoustics.getBubbleDamping(1f), 0.1f)
        assertTrue(Acoustics.getBubbleDamping(0.5f) > Acoustics.getBubbleDamping(1f))
    }
}
