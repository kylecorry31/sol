package com.kylecorry.sol.science.meteorology.forecast

import com.kylecorry.sol.science.meteorology.WeatherCondition
import com.kylecorry.sol.science.meteorology.observation.WeatherObservation
import com.kylecorry.sol.units.Coordinate
import com.kylecorry.sol.units.Pressure
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.Duration
import java.time.Instant

internal class ZambrettiForecasterTest {

    private val time = Instant.ofEpochSecond(1700000000)
    private val location = Coordinate(40.0, -80.0)

    @ParameterizedTest
    @CsvSource(
        // Falling: 127 - 0.12P, where 1 is settled fine and 9 is very unsettled
        "1044, 1040, Clear, Clear", // 2.2: fine weather
        "1027, 1023, Clear, Precipitation", // 4.2: fairly fine, showery later
        "1017, 1013, Precipitation, Precipitation", // 5.4: showery, becoming more unsettled
        // Steady: 144 - 0.13P, where 10 is settled fine and 19 is stormy
        "1025, 1025, Clear, Clear", // 10.8: settled fine
        "1013, 1013, Clear, Precipitation", // 12.3: fine, possibly showers
        "1000, 1000, Precipitation, Precipitation", // 14.0: showery, bright intervals
        // Rising: 185 - 0.16P, where 20 is settled fine and 32 is stormy
        "1021, 1025, Clear, Clear", // 21.0: fine weather
        "991, 995, Precipitation, Clear", // 25.8: showery early, improving
    )
    fun usesTheFormulaForTheTendency(
        previousPressure: Float,
        currentPressure: Float,
        expectedCurrent: WeatherCondition,
        expectedLater: WeatherCondition
    ) {
        val forecast = forecast(
            listOf(
                pressure(previousPressure, time.minus(Duration.ofHours(3))),
                pressure(currentPressure, time)
            )
        )

        // Secondary conditions (ex. overcast) come after the primary condition
        assertEquals(expectedCurrent, forecast.first().conditions.first())
        assertEquals(expectedLater, forecast.last().conditions.first())
    }

    @Test
    fun ignoresObservationsAfterTheForecastTime() {
        val observations = listOf(
            pressure(1025f, time.minus(Duration.ofHours(3))),
            pressure(1025f, time)
        )

        val expected = forecast(observations)
        val actual = forecast(observations + pressure(990f, time.plus(Duration.ofHours(1))))

        assertEquals(expected, actual)
    }

    private fun forecast(observations: List<WeatherObservation<*>>) =
        ZambrettiForecaster.forecast(
            observations,
            null,
            time,
            0.5f,
            2f,
            location
        )

    private fun pressure(hpa: Float, time: Instant) =
        WeatherObservation.Pressure(time, Pressure.hpa(hpa))
}
