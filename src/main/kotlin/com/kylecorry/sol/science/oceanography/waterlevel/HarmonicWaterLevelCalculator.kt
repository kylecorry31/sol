package com.kylecorry.sol.science.oceanography.waterlevel

import com.kylecorry.sol.math.MathExtensions.toRadians
import com.kylecorry.sol.math.trigonometry.Trigonometry
import com.kylecorry.sol.science.oceanography.TidalHarmonic
import java.time.Duration
import java.time.ZonedDateTime
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

class HarmonicWaterLevelCalculator(private val harmonics: List<TidalHarmonic>) :
    IWaterLevelCalculator {

    private class NodalCorrections(val day: Long, val f: DoubleArray, val u: DoubleArray)

    @Volatile
    private var nodalCorrections: NodalCorrections? = null

    override fun calculate(time: ZonedDateTime): Float {
        val nodal = getNodalCorrections(time.toEpochSecond())
        val astronomical = AstronomicalArgument.at(time.toEpochSecond() + time.nano / NANOS_PER_SECOND)
        var height = 0.0
        for (i in harmonics.indices) {
            val harmonic = harmonics[i]
            val argument = astronomical.of(harmonic.constituent) ?: continue
            height += nodal.f[i] * harmonic.amplitude *
                    Trigonometry.cosDegrees(argument + nodal.u[i] - harmonic.phase)
        }
        return height.toFloat()
    }

    /**
     * Calculates the water level at evenly spaced times, much faster than calling calculate for each time.
     * Each harmonic is a phasor that turns by a fixed angle every step, so a step only needs one complex
     * multiplication per harmonic instead of a cosine. The phasors are recomputed whenever the UTC day changes,
     * so the levels match calculate.
     * @param start the time of the first level
     * @param step the time between levels
     * @param count the number of levels
     */
    fun calculate(start: ZonedDateTime, step: Duration, count: Int): FloatArray {
        val real = DoubleArray(harmonics.size)
        val imaginary = DoubleArray(harmonics.size)
        val stepCos = DoubleArray(harmonics.size)
        val stepSin = DoubleArray(harmonics.size)
        val startSeconds = start.toEpochSecond() + start.nano / NANOS_PER_SECOND
        val stepSeconds = step.toNanos() / NANOS_PER_SECOND
        var phasorDay: Long? = null
        return FloatArray(count) { i ->
            val seconds = startSeconds + stepSeconds * i
            val day = floor(seconds / SECONDS_PER_DAY).toLong()
            if (day != phasorDay) {
                phasorDay = day
                val nodal = getNodalCorrections(floor(seconds).toLong())
                val astronomical = AstronomicalArgument.at(seconds)
                for (j in harmonics.indices) {
                    val harmonic = harmonics[j]
                    val argument = astronomical.of(harmonic.constituent)
                    val amplitude = if (argument == null) 0.0 else nodal.f[j] * harmonic.amplitude
                    val phase = ((argument ?: 0.0) + nodal.u[j] - harmonic.phase).toRadians()
                    val stepAngle = (harmonic.constituent.speed * stepSeconds / SECONDS_PER_HOUR).toRadians()
                    real[j] = amplitude * cos(phase)
                    imaginary[j] = amplitude * sin(phase)
                    stepCos[j] = cos(stepAngle)
                    stepSin[j] = sin(stepAngle)
                }
            }

            var height = 0.0
            for (j in harmonics.indices) {
                height += real[j]
                val turnedReal = real[j] * stepCos[j] - imaginary[j] * stepSin[j]
                imaginary[j] = real[j] * stepSin[j] + imaginary[j] * stepCos[j]
                real[j] = turnedReal
            }
            height.toFloat()
        }
    }

    // The nodal terms change slowly, so they are only recomputed when the day changes
    private fun getNodalCorrections(epochSeconds: Long): NodalCorrections {
        val day = Math.floorDiv(epochSeconds, SECONDS_PER_DAY.toLong())
        nodalCorrections?.let { if (it.day == day) return it }

        val nodal = NodalCorrection.at(day * SECONDS_PER_DAY.toLong())
        val f = DoubleArray(harmonics.size)
        val u = DoubleArray(harmonics.size)
        for (i in harmonics.indices) {
            val (nodalF, nodalU) = nodal.of(harmonics[i].constituent)
            f[i] = nodalF
            u[i] = nodalU
        }
        return NodalCorrections(day, f, u).also { nodalCorrections = it }
    }

    private companion object {
        const val SECONDS_PER_DAY = 86400.0
        const val SECONDS_PER_HOUR = 3600.0
        const val NANOS_PER_SECOND = 1e9
    }

}
