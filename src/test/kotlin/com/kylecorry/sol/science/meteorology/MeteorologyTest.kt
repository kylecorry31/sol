package com.kylecorry.sol.science.meteorology

import assertk.assertThat
import com.kylecorry.sol.math.Range
import com.kylecorry.sol.science.meteorology.clouds.CloudGenus
import com.kylecorry.sol.science.shared.Season
import com.kylecorry.sol.tests.isCloseTo
import com.kylecorry.sol.time.Time
import com.kylecorry.sol.units.*
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.assertFalse
import com.kylecorry.sol.science.meteorology.forecast.ForecastSource
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.MethodSource
import java.time.*
import java.util.stream.Stream

class MeteorologyTest {

    @ParameterizedTest
    @MethodSource("provideAltitudes")
    fun altitude(pressure: Float, seaLevel: Float, altitude: Float) {
        val actual = Meteorology.getAltitude(Pressure.hpa(pressure), Pressure.hpa(seaLevel))
        val expected = Distance.meters(altitude)
        assertThat(actual).isCloseTo(expected, 1f)
    }

    @ParameterizedTest
    @MethodSource("provideForecasts")
    fun forecast(
        characteristic: PressureCharacteristic,
        tendencyAmount: Float,
        stormThresh: Float?,
        expectedWeather: Weather
    ) {
        val tendency = PressureTendency(characteristic, tendencyAmount)
        val weather = Meteorology.forecast(tendency, stormThresh)
        assertEquals(expectedWeather, weather)
    }

    @ParameterizedTest
    @MethodSource("provideWeatherForecasts")
    fun forecast(
        pressures: List<Reading<Pressure>>,
        clouds: List<Reading<CloudGenus?>>,
        temperatures: Range<Temperature>?,
        now: WeatherForecast,
        then: WeatherForecast
    ) {
        val weather = Meteorology.forecast(pressures, clouds, ForecastClimate(temperatures), time = weatherTime)
        assertEquals(now, weather.first())
        assertEquals(then, weather.last())
    }

    @ParameterizedTest
    @MethodSource("provideTendencies")
    fun tendency(
        lastHpa: Float,
        currentHpa: Float,
        duration: Duration,
        threshold: Float,
        expectedTendency: PressureTendency
    ) {
        val tendency = Meteorology.getTendency(Pressure.hpa(lastHpa), Pressure.hpa(currentHpa), duration, threshold)
        assertEquals(expectedTendency, tendency)
    }

    @ParameterizedTest
    @MethodSource("provideHeatIndex")
    fun heatIndex(temperature: Float, humidity: Float, expected: Float) {
        val hi = Meteorology.getHeatIndex(temperature, humidity)
        assertEquals(expected, hi, 0.5f)
    }

    @ParameterizedTest
    @MethodSource("provideHeatAlert")
    fun heatAlert(heatIndex: Float, expected: HeatAlert) {
        val alert = Meteorology.getHeatAlert(heatIndex)
        assertEquals(expected, alert)
    }

    @ParameterizedTest
    @CsvSource(
        "40, 5, 36",
        "10, 25, -11",
        "-10, 15, -32",
        "-15, 40, -50",
        "-45, 60, -98",
        "50.5, 10, 50.5",
        "0, 3, 0",
    )
    fun getWindChill(temperature: Float, windSpeed: Float, expected: Float) {
        val chill = Meteorology.getWindChill(
            Temperature.fahrenheit(temperature),
            Speed.from(windSpeed, DistanceUnits.Miles, TimeUnits.Hours)
        )
        assertEquals(expected, chill.value, 0.5f)
    }

    @ParameterizedTest
    @MethodSource("provideDewPoint")
    fun dewPoint(temperature: Float, humidity: Float, expected: Float) {
        val dew = Meteorology.getDewPoint(temperature, humidity)
        assertEquals(expected, dew, 0.5f)
    }

    @ParameterizedTest
    @MethodSource("provideLightningStrikes")
    fun lightningStrikes(lightning: Instant, thunder: Instant, expected: Float) {
        val distance = Meteorology.getLightningStrikeDistance(lightning, thunder)
        assertEquals(expected, distance, 0.5f)
    }

    @ParameterizedTest
    @MethodSource("provideLightningStrikeDistances")
    fun lightningStrikeDanger(distanceMeters: Float, expected: Boolean) {
        val danger = Meteorology.isLightningStrikeDangerous(Distance.meters(distanceMeters))
        assertEquals(expected, danger)
    }

    @ParameterizedTest
    @MethodSource("provideSeasons")
    fun seasons(expected: Season, isNorth: Boolean, date: LocalDate) {
        val season = Meteorology.getSeason(
            Coordinate(if (isNorth) 1.0 else -1.0, 0.0),
            ZonedDateTime.of(date, LocalTime.MIN, ZoneId.systemDefault())
        )
        assertEquals(expected, season)
    }

    @ParameterizedTest
    @CsvSource(
        "20.0, 0.0, 0.0, 20.0",  // Same elevation - no change
        "20.0, 0.0, 1000.0, 13.5",       // Higher elevation - should be colder
        "0.0, 1000.0, 0.0, 6.5",         // Lower elevation - should be warmer
        "-10.0, 0.0, 1000.0, -16.5",     // Higher elevation with negative base temp
        "25.0, 100.0, 200.0, 24.35",     // Small elevation change
        "15.0, 0.0, 5000.0, -17.5",      // Large elevation change
        "0.0, 0.0, 50000.0, -273.15"     // Extreme elevation - clamped to absolute zero
    )
    fun temperatureAtElevation(
        temperatureCelsius: Float,
        baseElevationMeters: Float,
        destElevationMeters: Float,
        expectedCelsius: Float
    ) {
        val result = Meteorology.getTemperatureAtElevation(
            Temperature.celsius(temperatureCelsius),
            Distance.meters(baseElevationMeters),
            Distance.meters(destElevationMeters)
        )
        assertEquals(expectedCelsius, result.celsius().value, 0.1f)
    }

    @Test
    fun ambientTemperature() {
        val temp = Meteorology.getAmbientTemperature(170f, 125f, 100f)
        assertEquals(68.75f, temp)
    }

    @ParameterizedTest
    @MethodSource("provideSeaLevelPressure")
    fun convertsToSeaLevel(
        pressureHpa: Float,
        altitudeMeters: Float,
        temperatureCelsius: Float?,
        expectedPressureHpa: Float
    ) {
        val altitude = Distance.meters(altitudeMeters)
        val reading = Meteorology.getSeaLevelPressure(
            Pressure.hpa(pressureHpa),
            altitude,
            temperatureCelsius?.let { Temperature.celsius(it) })
        assertEquals(expectedPressureHpa, reading.hpa().value, 0.1f)
    }

    @ParameterizedTest
    @MethodSource("provideHighPressures")
    fun isHigh(pressureHpa: Float, isHigh: Boolean) {
        val ret = Meteorology.isHighPressure(Pressure.hpa(pressureHpa))
        assertEquals(isHigh, ret)
    }

    @ParameterizedTest
    @MethodSource("provideLowPressures")
    fun isLow(pressureHpa: Float, isLow: Boolean) {
        val ret = Meteorology.isLowPressure(Pressure.hpa(pressureHpa))
        assertEquals(isLow, ret)
    }

    @Test
    fun getKoppenGeigerClimateClassification() {
        val tests = listOf(
            //  Tropical
            Triple(
                "Af",
                monthlyTemperatures(26f, 26f, 26f, 26f, 26f, 25f, 25f, 26f, 26f, 26f, 26f, 26f),
                monthlyPrecipitation(
                    240.8f,
                    230f,
                    256.2f,
                    256.2f,
                    212f,
                    150.6f,
                    121.2f,
                    126.1f,
                    147.5f,
                    193.6f,
                    205.8f,
                    222.6f
                )
            ),
            Triple(
                "Am",
                monthlyTemperatures(27f, 27f, 27f, 27f, 27f, 27f, 27f, 28f, 28f, 28f, 28f, 28f),
                monthlyPrecipitation(
                    228.5f,
                    281.8f,
                    279.5f,
                    240.6f,
                    153.9f,
                    73.6f,
                    45.8f,
                    48f,
                    67.6f,
                    97.9f,
                    122.6f,
                    167.8f
                )
            ),
            Triple(
                "As",
                monthlyTemperatures(22f, 23f, 22f, 22f, 21f, 19f, 19f, 21f, 23f, 23f, 22f, 22f),
                monthlyPrecipitation(
                    203.2f,
                    178.9f,
                    168.5f,
                    82.3f,
                    20.2f,
                    6.2f,
                    3.1f,
                    9.8f,
                    34.6f,
                    103.3f,
                    185.6f,
                    220f
                )
            ),

            // Dry
            Triple(
                "BWh",
                monthlyTemperatures(12f, 15f, 20f, 25f, 30f, 32f, 32f, 31f, 30f, 24f, 18f, 13f),
                monthlyPrecipitation(1.8f, 1.8f, 2.4f, 0.7f, 1.5f, 1.7f, 1.2f, 1.2f, 0.9f, 1.9f, 1f, 1.3f)
            ),
            Triple(
                "BSk",
                monthlyTemperatures(2f, 4f, 9f, 14f, 19f, 24f, 26f, 25f, 21f, 14f, 8f, 2f),
                monthlyPrecipitation(
                    3.9f,
                    7.1f,
                    19.4f,
                    31.1f,
                    54.6f,
                    65.5f,
                    54f,
                    56f,
                    43.7f,
                    33f,
                    15.3f,
                    6.8f,
                    69.8f,
                    57.5f,
                    26.6f,
                    6.7f,
                    1.2f,
                    0f,
                    0f,
                    0f,
                    0f,
                    5.9f,
                    26.8f,
                    59.1f
                )
            ),

            // Temperate
            Triple(
                "Csa",
                monthlyTemperatures(10, 10, 11, 15, 19, 24, 26, 26, 22, 18, 14, 11),
                monthlyPrecipitation(84.8, 80.9, 55.1, 33.7, 15.9, 6.1, 0.8, 1, 10.5, 34.4, 75.2, 97.5)
            ),
            Triple(
                "Csb",
                monthlyTemperatures(5, 6, 8, 11, 14, 17, 20, 20, 17, 12, 8, 4),
                monthlyPrecipitation(
                    188.9,
                    167.6,
                    145.5,
                    100.6,
                    63.3,
                    41.1,
                    12.8,
                    13.6,
                    44.3,
                    114.1,
                    223.2,
                    221.9,
                    61.4,
                    27.5,
                    0.9,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0.1,
                    9.1,
                    51.9
                )
            ),
            Triple(
                "Cwb",
                monthlyTemperatures(10, 11, 13, 15, 16, 15, 14, 14, 14, 13, 11, 10),
                monthlyPrecipitation(7.8, 6.2, 4.6, 8, 31.8, 110.5, 125.6, 121.1, 111.2, 42.5, 7.6, 2.2)
            ),
            Triple(
                "Cfc",
                monthlyTemperatures(1, 1, 1, 3, 7, 10, 11, 11, 8, 5, 3, 1),
                monthlyPrecipitation(
                    99,
                    102,
                    88,
                    69,
                    56,
                    49,
                    59,
                    80,
                    106,
                    105,
                    103,
                    103,
                    214,
                    199,
                    154,
                    41,
                    2,
                    0,
                    0,
                    0,
                    0,
                    8,
                    61,
                    164
                )
            ),

            // Continental
            Triple(
                "Dsa",
                monthlyTemperatures(-1, 0, 5, 10, 15, 21, 25, 25, 20, 13, 6, 1),
                monthlyPrecipitation(
                    19,
                    23,
                    32,
                    35,
                    24,
                    8,
                    1,
                    1,
                    6,
                    27,
                    34,
                    29,
                    134,
                    123,
                    33,
                    6,
                    0,
                    0,
                    0,
                    0,
                    0,
                    2,
                    28,
                    71
                )
            ),
            Triple(
                "Dsb",
                monthlyTemperatures(-8, -7, -1, 6, 11, 16, 20, 20, 15, 8, 1, -5),
                monthlyPrecipitation(
                    4,
                    6,
                    23,
                    46,
                    43,
                    19,
                    8,
                    5,
                    12,
                    34,
                    31,
                    13,
                    310,
                    362,
                    187,
                    44,
                    1,
                    0,
                    0,
                    0,
                    0,
                    5,
                    70,
                    254
                )
            ),
            Triple(
                "Dwc",
                monthlyTemperatures(-23, -19, -9, 1, 9, 16, 18, 15, 8, -1, -12, -19),
                monthlyPrecipitation(0, 0, 0, 6, 25, 49, 72, 66, 33, 6, 0, 0, 3, 6, 18, 43, 15, 1, 0, 0, 4, 29, 23, 6)
            ),
            Triple(
                "Dfd",
                monthlyTemperatures(-39, -31, -26, -17, -6, 5, 12, 10, 4, -6, -19, -27),
                monthlyPrecipitation(
                    0,
                    0,
                    0,
                    0,
                    10,
                    38,
                    56,
                    53,
                    43,
                    13,
                    1,
                    0,
                    136,
                    131,
                    75,
                    168,
                    178,
                    46,
                    0,
                    0,
                    32,
                    134,
                    138,
                    83
                )
            ),

            // Dry summer and dry winter conditions both match, but the summer is wetter
            // ERA5 1991-2020 normals for the east shore of Lake Baikal (53.125, 108.625)
            Triple(
                "Dwb",
                monthlyTemperatures(
                    -24f, -19.5f, -10f, 1.6f, 9.9f, 18.1f, 21.3f, 18.4f, 10.2f, -0.1f, -13.9f, -21.9f
                ),
                monthlyPrecipitation(8, 7, 10, 19, 32, 41, 52, 71, 69, 47, 65, 27)
            ),

            // Polar
            Triple(
                "ET",
                monthlyTemperatures(-24, -25, -24, -16, -5, 2, 6, 4, -2, -10, -16, -21),
                monthlyPrecipitation(
                    0,
                    0,
                    0,
                    0,
                    3,
                    17,
                    38,
                    43,
                    16,
                    3,
                    1,
                    1,
                    23,
                    22,
                    17,
                    33,
                    34,
                    19,
                    2,
                    17,
                    82,
                    148,
                    78,
                    42
                )
            ),
            Triple(
                "EF",
                monthlyTemperatures(-24, -25, -24, -16, -5, -2, -1, -1, -2, -10, -16, -21),
                monthlyPrecipitation(
                    0,
                    0,
                    0,
                    0,
                    3,
                    17,
                    38,
                    43,
                    16,
                    3,
                    1,
                    1,
                    23,
                    22,
                    17,
                    33,
                    34,
                    19,
                    2,
                    17,
                    82,
                    148,
                    78,
                    42
                )
            ),
        )

        for ((classification, temperatures, precipitation) in tests) {
            val climate = Meteorology.getKoppenGeigerClimateClassification(
                temperatures,
                precipitation
            )
            assertEquals(classification, climate.code)
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("provideClimateForecasts")
    fun forecastWithClimate(
        description: String,
        pressures: List<Reading<Pressure>>,
        climate: ForecastClimate,
        condition: WeatherCondition,
        isLater: Boolean,
        expected: Boolean
    ) {
        val forecast = Meteorology.forecast(pressures, emptyList(), climate, time = weatherTime)
        val conditions = if (isLater) forecast.last().conditions else forecast.first().conditions
        assertEquals(expected, condition in conditions)
    }

    @Test
    fun lowForecastSensitivityNeedsALargerFallForPrecipitation() {
        val forecast = Meteorology.forecast(
            linearPressure(1025f, 1020.5f),
            emptyList(),
            null,
            pressureChangeThreshold = 2.5f / 3,
            time = weatherTime
        )

        assertFalse(WeatherCondition.Precipitation in forecast.first().conditions)
    }

    @ParameterizedTest
    @CsvSource("4, 1.5, true", "4, 1.2, false", "12, 4.5, true", "12, 3.5, false")
    fun aShortPressureHistoryIsScaledToTheTwelveHourWindow(hours: Long, fall: Float, expectPrecipitation: Boolean) {
        val forecast = Meteorology.forecast(
            linearPressure(1025f, 1025f - fall, hours = hours),
            emptyList(),
            null,
            time = weatherTime
        )

        assertEquals(expectPrecipitation, WeatherCondition.Precipitation in forecast.first().conditions)
    }

    @ParameterizedTest
    @CsvSource(
        "2026-11-27T09:44:00Z, 0.0, 0.0, 1.3496",
        "2026-11-27T03:44:00Z, 0.0, 0.0, -0.5776",
        "2026-11-27T05:12:00Z, 0.0, 0.0, -0.1990",
        "2026-11-27T14:00:00Z, 41.9, -71.7, 0.5828",
        "2026-06-01T20:30:00Z, -33.9, 151.2, 0.2634",
        "2026-03-15T11:04:00Z, 90.0, 0.0, 0.0850",
        "2026-01-10T00:00:00Z, 13.5, 144.8, 1.2489",
        "2026-08-20T18:15:00Z, 61.2, -150.0, 0.0937"
    )
    fun getPressureTide(time: String, latitude: Double, longitude: Double, expectedHpa: Float) {
        val tide = Meteorology.getPressureTide(Instant.parse(time), Coordinate(latitude, longitude))
        assertEquals(expectedHpa, tide.hpa().value, 0.001f)
    }

    companion object {

        @JvmStatic
        fun provideAltitudes(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(1000f, 1000f, 0f),
                Arguments.of(1100f, 1000f, -811.3525f),
                Arguments.of(900f, 1000f, 879.9459f),
            )
        }

        fun monthlyTemperatures(
            jan: Number,
            feb: Number,
            mar: Number,
            apr: Number,
            may: Number,
            jun: Number,
            jul: Number,
            aug: Number,
            sep: Number,
            oct: Number,
            nov: Number,
            dec: Number
        ): Map<Month, Temperature> {
            return mapOf(
                Month.JANUARY to Temperature.celsius(jan.toFloat()),
                Month.FEBRUARY to Temperature.celsius(feb.toFloat()),
                Month.MARCH to Temperature.celsius(mar.toFloat()),
                Month.APRIL to Temperature.celsius(apr.toFloat()),
                Month.MAY to Temperature.celsius(may.toFloat()),
                Month.JUNE to Temperature.celsius(jun.toFloat()),
                Month.JULY to Temperature.celsius(jul.toFloat()),
                Month.AUGUST to Temperature.celsius(aug.toFloat()),
                Month.SEPTEMBER to Temperature.celsius(sep.toFloat()),
                Month.OCTOBER to Temperature.celsius(oct.toFloat()),
                Month.NOVEMBER to Temperature.celsius(nov.toFloat()),
                Month.DECEMBER to Temperature.celsius(dec.toFloat())
            )
        }

        fun monthlyPrecipitation(
            jan: Number,
            feb: Number,
            mar: Number,
            apr: Number,
            may: Number,
            jun: Number,
            jul: Number,
            aug: Number,
            sep: Number,
            oct: Number,
            nov: Number,
            dec: Number,
            janSnow: Number = 0,
            febSnow: Number = 0,
            marSnow: Number = 0,
            aprSnow: Number = 0,
            maySnow: Number = 0,
            junSnow: Number = 0,
            julSnow: Number = 0,
            augSnow: Number = 0,
            sepSnow: Number = 0,
            octSnow: Number = 0,
            novSnow: Number = 0,
            decSnow: Number = 0
        ): Map<Month, Distance> {
            return mapOf(
                Month.JANUARY to Distance.from(jan.toFloat() + janSnow.toFloat() / 10, DistanceUnits.Millimeters),
                Month.FEBRUARY to Distance.from(feb.toFloat() + febSnow.toFloat() / 10, DistanceUnits.Millimeters),
                Month.MARCH to Distance.from(mar.toFloat() + marSnow.toFloat() / 10, DistanceUnits.Millimeters),
                Month.APRIL to Distance.from(apr.toFloat() + aprSnow.toFloat() / 10, DistanceUnits.Millimeters),
                Month.MAY to Distance.from(may.toFloat() + maySnow.toFloat() / 10, DistanceUnits.Millimeters),
                Month.JUNE to Distance.from(jun.toFloat() + junSnow.toFloat() / 10, DistanceUnits.Millimeters),
                Month.JULY to Distance.from(jul.toFloat() + julSnow.toFloat() / 10, DistanceUnits.Millimeters),
                Month.AUGUST to Distance.from(aug.toFloat() + augSnow.toFloat() / 10, DistanceUnits.Millimeters),
                Month.SEPTEMBER to Distance.from(sep.toFloat() + sepSnow.toFloat() / 10, DistanceUnits.Millimeters),
                Month.OCTOBER to Distance.from(oct.toFloat() + octSnow.toFloat() / 10, DistanceUnits.Millimeters),
                Month.NOVEMBER to Distance.from(nov.toFloat() + novSnow.toFloat() / 10, DistanceUnits.Millimeters),
                Month.DECEMBER to Distance.from(dec.toFloat() + decSnow.toFloat() / 10, DistanceUnits.Millimeters)
            )
        }

        @JvmStatic
        fun provideLowPressures(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(1000f, true),
                Arguments.of(1009.144f, true),
                Arguments.of(1009.145f, false),
                Arguments.of(1013f, false),
                Arguments.of(1030f, false),
            )
        }

        @JvmStatic
        fun provideHighPressures(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(1000f, false),
                Arguments.of(1013f, false),
                Arguments.of(1022.688f, false),
                Arguments.of(1022.689f, true),
                Arguments.of(1030f, true),
            )
        }

        @JvmStatic
        fun provideSeaLevelPressure(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(0f, 0f, null, 0f),
                Arguments.of(0f, 0f, 0f, 0f),
                Arguments.of(1000f, -100f, null, 988.2f),
                Arguments.of(980f, 200f, null, 1003.48f),
                Arguments.of(980f, 1000f, 15f, 1101.93f),
                Arguments.of(1000f, -100f, 28f, 988.71f),
            )
        }

        private val weatherTime = Instant.ofEpochSecond(100000)

        @JvmStatic
        fun provideWeatherForecasts(): Stream<Arguments> {
            return Stream.of(
                // Steady high pressure is clear
                Arguments.of(
                    steadyPressure(1025f),
                    emptyList<Reading<CloudGenus?>>(),
                    null,
                    weatherAt(weatherTime, null, PressureSystem.High, tendencyOf(steadyPressure(1025f), PressureCharacteristic.Steady), WeatherCondition.Clear),
                    weatherLater(PressureSystem.High)
                ),

                // Steady middling pressure has no conditions
                Arguments.of(
                    steadyPressure(1015f),
                    emptyList<Reading<CloudGenus?>>(),
                    null,
                    weather(null, null, tendencyOf(steadyPressure(1015f), PressureCharacteristic.Steady)),
                    weatherLater(null)
                ),

                // Falling low pressure brings precipitation
                Arguments.of(
                    linearPressure(1011.5f, 1010.5f),
                    emptyList<Reading<CloudGenus?>>(),
                    null,
                    weather(
                        null,
                        null,
                        tendencyOf(linearPressure(1011.5f, 1010.5f), PressureCharacteristic.Steady),
                        WeatherCondition.Precipitation,
                        WeatherCondition.Overcast
                    ),
                    weatherLater(null, WeatherCondition.Precipitation, WeatherCondition.Overcast)
                ),

                // A 12 hour fall of 4 hPa brings precipitation even at high pressure
                Arguments.of(
                    linearPressure(1025f, 1020.5f),
                    emptyList<Reading<CloudGenus?>>(),
                    null,
                    weather(
                        null,
                        null,
                        tendencyOf(linearPressure(1025f, 1020.5f), PressureCharacteristic.Steady),
                        WeatherCondition.Precipitation,
                        WeatherCondition.Overcast
                    ),
                    weatherLater(null, WeatherCondition.Precipitation, WeatherCondition.Overcast)
                ),

                // A 12 hour fall of 5 hPa also brings wind
                Arguments.of(
                    linearPressure(1025f, 1019.5f),
                    emptyList<Reading<CloudGenus?>>(),
                    null,
                    weather(
                        null,
                        null,
                        tendencyOf(linearPressure(1025f, 1019.5f), PressureCharacteristic.Steady),
                        WeatherCondition.Precipitation,
                        WeatherCondition.Wind,
                        WeatherCondition.Overcast
                    ),
                    weatherLater(null, WeatherCondition.Precipitation, WeatherCondition.Overcast)
                ),

                // A sudden 3 hour drop is a storm
                Arguments.of(
                    suddenDrop(1015f, 7f),
                    emptyList<Reading<CloudGenus?>>(),
                    null,
                    weather(
                        WeatherFront.Warm,
                        PressureSystem.Low,
                        tendencyOf(suddenDrop(1015f, 7f), PressureCharacteristic.FallingFast),
                        WeatherCondition.Storm,
                        WeatherCondition.Precipitation,
                        WeatherCondition.Wind,
                        WeatherCondition.Overcast
                    ),
                    weatherLater(PressureSystem.Low, WeatherCondition.Precipitation, WeatherCondition.Overcast)
                ),

                // A deep low that is still falling is a storm
                Arguments.of(
                    linearPressure(1005.5f, 1002f),
                    emptyList<Reading<CloudGenus?>>(),
                    null,
                    weather(
                        null,
                        PressureSystem.Low,
                        tendencyOf(linearPressure(1005.5f, 1002f), PressureCharacteristic.Steady),
                        WeatherCondition.Storm,
                        WeatherCondition.Precipitation,
                        WeatherCondition.Wind,
                        WeatherCondition.Overcast
                    ),
                    weatherLater(PressureSystem.Low, WeatherCondition.Precipitation, WeatherCondition.Overcast)
                ),

                // Less than 2 hours of history has no pressure based conditions
                Arguments.of(
                    steadyPressure(1025f, hours = 1),
                    emptyList<Reading<CloudGenus?>>(),
                    null,
                    weather(null, PressureSystem.High, tendencyOf(steadyPressure(1025f, hours = 1), PressureCharacteristic.Steady)),
                    weatherLater(PressureSystem.High)
                ),

                // The last sky condition carries forward for up to 8 hours
                Arguments.of(
                    skySwitch(3),
                    emptyList<Reading<CloudGenus?>>(),
                    null,
                    weatherAt(weatherTime, null, null, tendencyOf(skySwitch(3), PressureCharacteristic.Steady), WeatherCondition.Clear),
                    weatherLater(null)
                ),

                // But not for longer
                Arguments.of(
                    skySwitch(10),
                    emptyList<Reading<CloudGenus?>>(),
                    null,
                    weather(null, null, tendencyOf(skySwitch(10), PressureCharacteristic.Steady)),
                    weatherLater(null)
                ),

                // Low pressure that is still falling brings precipitation later
                Arguments.of(
                    linearPressure(1012f, 1010f, hours = 24),
                    emptyList<Reading<CloudGenus?>>(),
                    null,
                    weather(
                        null,
                        null,
                        tendencyOf(linearPressure(1012f, 1010f, hours = 24), PressureCharacteristic.Steady),
                        WeatherCondition.Precipitation,
                        WeatherCondition.Overcast
                    ),
                    weatherLater(null, WeatherCondition.Precipitation, WeatherCondition.Overcast)
                ),

                // Low pressure that is rising does not bring precipitation later, and clears
                Arguments.of(
                    linearPressure(1006f, 1010f, hours = 24),
                    emptyList<Reading<CloudGenus?>>(),
                    null,
                    weatherAt(
                        weatherTime,
                        null,
                        null,
                        tendencyOf(linearPressure(1006f, 1010f, hours = 24), PressureCharacteristic.Steady),
                        WeatherCondition.Overcast
                    ),
                    weatherLater(null, WeatherCondition.Clear)
                ),

                // Rising pressure clears later
                Arguments.of(
                    linearPressure(1014f, 1016f),
                    emptyList<Reading<CloudGenus?>>(),
                    null,
                    weather(null, null, tendencyOf(linearPressure(1014f, 1016f), PressureCharacteristic.Steady)),
                    weatherLater(null, WeatherCondition.Clear)
                ),

                // Unsettled, falling pressure is overcast later
                Arguments.of(
                    unsettledPressure(),
                    emptyList<Reading<CloudGenus?>>(),
                    null,
                    weather(null, null, tendencyOf(unsettledPressure(), PressureCharacteristic.Steady)),
                    weatherLater(null, WeatherCondition.Overcast)
                ),

                // Precipitation type follows the mean temperature
                precipitationType(-6f, 1f, WeatherCondition.Snow),
                precipitationType(-2f, 2f, WeatherCondition.Snow),
                precipitationType(-1f, 4f, WeatherCondition.Rain),
                precipitationType(5f, 12f, WeatherCondition.Rain),

                // Storms are only thunderstorms when the high is at least 15 C
                thunderstorm(6f, 14f, false),
                thunderstorm(8f, 16f, true),

                // Temperatures do not add conditions without precipitation
                Arguments.of(
                    steadyPressure(1025f),
                    emptyList<Reading<CloudGenus?>>(),
                    temperatures(-10f, -5f),
                    weatherAt(weatherTime, null, PressureSystem.High, tendencyOf(steadyPressure(1025f), PressureCharacteristic.Steady), WeatherCondition.Clear),
                    weatherLater(PressureSystem.High)
                ),

                // An overcast cloud is overcast even at steady high pressure
                Arguments.of(
                    steadyPressure(1025f),
                    listOf(Reading<CloudGenus?>(CloudGenus.Stratus, weatherTime)),
                    null,
                    weatherAt(weatherTime, null, PressureSystem.High, tendencyOf(steadyPressure(1025f), PressureCharacteristic.Steady), WeatherCondition.Overcast),
                    weatherLater(PressureSystem.High)
                ),

                // Pressure only - storm (warm temps)
                Arguments.of(
                    pressures(1030f, 1021f),
                    emptyList<Reading<CloudGenus?>>(),
                    temperatures(10f, 20f),
                    weather(
                        WeatherFront.Warm,
                        null,
                        PressureTendency(PressureCharacteristic.FallingFast, -3f),
                        WeatherCondition.Storm,
                        WeatherCondition.Thunderstorm,
                        WeatherCondition.Precipitation,
                        WeatherCondition.Wind,
                        WeatherCondition.Overcast,
                        WeatherCondition.Rain
                    ),
                    weatherLater(
                        PressureSystem.Low,
                        WeatherCondition.Precipitation,
                        WeatherCondition.Overcast,
                        WeatherCondition.Rain
                    )
                ),
                // Pressure only - storm (cold temps)
                Arguments.of(
                    pressures(1030f, 1021f),
                    emptyList<Reading<CloudGenus?>>(),
                    temperatures(-10f, 0f),
                    weather(
                        WeatherFront.Warm,
                        null,
                        PressureTendency(PressureCharacteristic.FallingFast, -3f),
                        WeatherCondition.Storm,
                        WeatherCondition.Precipitation,
                        WeatherCondition.Wind,
                        WeatherCondition.Overcast,
                        WeatherCondition.Snow
                    ),
                    weatherLater(
                        PressureSystem.Low,
                        WeatherCondition.Precipitation,
                        WeatherCondition.Overcast,
                        WeatherCondition.Snow
                    )
                ),
                // Pressure only - storm (slightly warm temps)
                Arguments.of(
                    pressures(1030f, 1021f),
                    emptyList<Reading<CloudGenus?>>(),
                    temperatures(-2f, 8f),
                    weather(
                        WeatherFront.Warm,
                        null,
                        PressureTendency(PressureCharacteristic.FallingFast, -3f),
                        WeatherCondition.Storm,
                        WeatherCondition.Precipitation,
                        WeatherCondition.Wind,
                        WeatherCondition.Overcast,
                        WeatherCondition.Rain
                    ),
                    weatherLater(
                        PressureSystem.Low,
                        WeatherCondition.Precipitation,
                        WeatherCondition.Overcast,
                        WeatherCondition.Rain
                    )
                ),
                // Pressure only - storm (slightly cold temps)
                Arguments.of(
                    pressures(1030f, 1021f),
                    emptyList<Reading<CloudGenus?>>(),
                    temperatures(-5f, 2f),
                    weather(
                        WeatherFront.Warm,
                        null,
                        PressureTendency(PressureCharacteristic.FallingFast, -3f),
                        WeatherCondition.Storm,
                        WeatherCondition.Precipitation,
                        WeatherCondition.Wind,
                        WeatherCondition.Overcast,
                        WeatherCondition.Snow
                    ),
                    weatherLater(
                        PressureSystem.Low,
                        WeatherCondition.Precipitation,
                        WeatherCondition.Overcast,
                        WeatherCondition.Snow
                    )
                ),
                // Pressure only - worsening slow
                Arguments.of(
                    steadyThenFalling(1030f, 1027f),
                    emptyList<Reading<CloudGenus?>>(),
                    null,
                    weatherAt(
                        weatherTime,
                        WeatherFront.Warm,
                        PressureSystem.High,
                        PressureTendency(PressureCharacteristic.Falling, -1f),
                        WeatherCondition.Overcast,
                    ),
                    weatherLater(
                        null
                    )
                ),
                // Pressure only - worsening fast
                Arguments.of(
                    pressures(1009f, 1005f),
                    emptyList<Reading<CloudGenus?>>(),
                    null,
                    weather(
                        WeatherFront.Warm,
                        PressureSystem.Low,
                        PressureTendency(PressureCharacteristic.FallingFast, -4 / 3f),
                        WeatherCondition.Precipitation,
                        WeatherCondition.Wind,
                        WeatherCondition.Overcast
                    ),
                    weatherLater(
                        PressureSystem.Low,
                        WeatherCondition.Precipitation,
                        WeatherCondition.Overcast
                    )
                ),

                // Pressure only - improving slow
                Arguments.of(
                    pressures(1027f, 1030f),
                    emptyList<Reading<CloudGenus?>>(),
                    null,
                    weatherAt(
                        weatherTime,
                        WeatherFront.Cold,
                        PressureSystem.High,
                        PressureTendency(PressureCharacteristic.Rising, 1f),
                        WeatherCondition.Clear
                    ),
                    weatherLater(
                        PressureSystem.High,
                        WeatherCondition.Clear
                    )
                ),
                // Pressure only - improving slow (not high pressure)
                Arguments.of(
                    pressures(1014f, 1017f),
                    emptyList<Reading<CloudGenus?>>(),
                    null,
                    weather(
                        WeatherFront.Cold,
                        null,
                        PressureTendency(PressureCharacteristic.Rising, 1f)
                    ),
                    weatherLater(
                        PressureSystem.High,
                        WeatherCondition.Clear
                    )
                ),
                // Pressure only - improving fast
                Arguments.of(
                    pressures(1005f, 1009f),
                    emptyList<Reading<CloudGenus?>>(),
                    null,
                    weather(
                        WeatherFront.Cold,
                        PressureSystem.Low,
                        PressureTendency(PressureCharacteristic.RisingFast, 4 / 3f)
                    ),
                    weatherLater(
                        null,
                        WeatherCondition.Clear
                    )
                ),

                // clouds only - warm front
                Arguments.of(
                    emptyList<Reading<Pressure>>(),
                    clouds(CloudGenus.Cirrus, CloudGenus.Altocumulus, CloudGenus.Stratus),
                    null,
                    weatherAt(
                        weatherTime.minusSeconds(1).plus(Time.hours(1.5)),
                        WeatherFront.Warm,
                        null,
                        PressureTendency(PressureCharacteristic.Steady, 0f),
                        WeatherCondition.Precipitation,
                        WeatherCondition.Overcast
                    ),
                    weatherLater(
                        PressureSystem.Low,
                        WeatherCondition.Overcast
                    )
                ),
                // clouds only - warm front (Ns)
                Arguments.of(
                    emptyList<Reading<Pressure>>(),
                    clouds(CloudGenus.Nimbostratus),
                    null,
                    weatherAt(
                        weatherTime.minusSeconds(1),
                        WeatherFront.Warm,
                        null,
                        PressureTendency(PressureCharacteristic.Steady, 0f),
                        WeatherCondition.Precipitation,
                        WeatherCondition.Overcast
                    ),
                    weatherLater(
                        PressureSystem.Low,
                        WeatherCondition.Overcast
                    )
                ),
                // clouds only - cold front
                Arguments.of(
                    emptyList<Reading<Pressure>>(),
                    clouds(CloudGenus.Cirrus, CloudGenus.Altocumulus, CloudGenus.Cumulus),
                    temperatures(10f, 20f),
                    weatherAt(
                        weatherTime.minusSeconds(1).plus(Time.hours(1.5)),
                        WeatherFront.Cold,
                        null,
                        PressureTendency(PressureCharacteristic.Steady, 0f),
                        WeatherCondition.Storm,
                        WeatherCondition.Thunderstorm,
                        WeatherCondition.Precipitation,
                        WeatherCondition.Wind,
                        WeatherCondition.Overcast,
                        WeatherCondition.Rain
                    ),
                    weatherLater(
                        PressureSystem.High,
                        WeatherCondition.Clear
                    )
                ),
                // clouds only - cold front (Cb)
                Arguments.of(
                    emptyList<Reading<Pressure>>(),
                    clouds(CloudGenus.Cirrus, CloudGenus.Altocumulus, CloudGenus.Cumulonimbus),
                    temperatures(10f, 20f),
                    weatherAt(
                        weatherTime.minusSeconds(1),
                        WeatherFront.Cold,
                        null,
                        PressureTendency(PressureCharacteristic.Steady, 0f),
                        WeatherCondition.Storm,
                        WeatherCondition.Thunderstorm,
                        WeatherCondition.Precipitation,
                        WeatherCondition.Wind,
                        WeatherCondition.Overcast,
                        WeatherCondition.Rain
                    ),
                    weatherLater(
                        PressureSystem.High,
                        WeatherCondition.Clear
                    )
                ),
                // clouds only - cold front (Cb only)
                Arguments.of(
                    emptyList<Reading<Pressure>>(),
                    clouds(CloudGenus.Cumulonimbus),
                    temperatures(10f, 20f),
                    weatherAt(
                        weatherTime.minusSeconds(1),
                        WeatherFront.Cold,
                        null,
                        PressureTendency(PressureCharacteristic.Steady, 0f),
                        WeatherCondition.Storm,
                        WeatherCondition.Thunderstorm,
                        WeatherCondition.Precipitation,
                        WeatherCondition.Wind,
                        WeatherCondition.Overcast,
                        WeatherCondition.Rain
                    ),
                    weatherLater(
                        PressureSystem.High,
                        WeatherCondition.Clear
                    )
                ),
                // clouds only - cold front (Cb, cold temps)
                Arguments.of(
                    emptyList<Reading<Pressure>>(),
                    clouds(CloudGenus.Cirrus, CloudGenus.Altocumulus, CloudGenus.Cumulonimbus),
                    temperatures(-10f, 10f),
                    weatherAt(
                        weatherTime.minusSeconds(1),
                        WeatherFront.Cold,
                        null,
                        PressureTendency(PressureCharacteristic.Steady, 0f),
                        WeatherCondition.Storm,
                        WeatherCondition.Precipitation,
                        WeatherCondition.Wind,
                        WeatherCondition.Overcast,
                        WeatherCondition.Snow
                    ),
                    weatherLater(
                        PressureSystem.High,
                        WeatherCondition.Clear
                    )
                ),
                // clouds only - unknown front
                Arguments.of(
                    emptyList<Reading<Pressure>>(),
                    clouds(CloudGenus.Cirrus, CloudGenus.Altocumulus),
                    null,
                    weatherAt(
                        weatherTime.minusSeconds(1).plus(Time.hours(12.0).minusMillis(500)),
                        null,
                        null,
                        PressureTendency(PressureCharacteristic.Steady, 0f),
                        WeatherCondition.Precipitation,
                        WeatherCondition.Overcast
                    ),
                    weatherLater(
                        null
                    )
                ),
                // clouds only - no front
                Arguments.of(
                    emptyList<Reading<Pressure>>(),
                    clouds(CloudGenus.Cumulus, CloudGenus.Stratocumulus),
                    null,
                    weatherAt(
                        weatherTime,
                        null,
                        null,
                        PressureTendency(PressureCharacteristic.Steady, 0f),
                        WeatherCondition.Overcast
                    ),
                    weatherLater(
                        null
                    )
                ),

                // no data
                Arguments.of(
                    emptyList<Reading<Pressure>>(),
                    emptyList<Reading<CloudGenus?>>(),
                    null,
                    weather(
                        null,
                        null,
                        PressureTendency(PressureCharacteristic.Steady, 0f)
                    ),
                    weatherLater(
                        null
                    )
                ),

                // warm front (slow)
                Arguments.of(
                    steadyThenFalling(1030f, 1027f),
                    clouds(CloudGenus.Cirrus, CloudGenus.Altocumulus, CloudGenus.Stratus),
                    null,
                    weatherAt(
                        weatherTime.minusSeconds(1).plus(Time.hours(1.5)),
                        WeatherFront.Warm,
                        PressureSystem.High,
                        PressureTendency(PressureCharacteristic.Falling, -1f),
                        WeatherCondition.Precipitation,
                        WeatherCondition.Overcast
                    ),
                    weatherLater(
                        null,
                        WeatherCondition.Overcast
                    )
                ),
                // warm front (fast)
                Arguments.of(
                    pressures(1009f, 1005f),
                    clouds(CloudGenus.Cirrus, CloudGenus.Altocumulus, CloudGenus.Stratus),
                    null,
                    weatherAt(
                        weatherTime.minusSeconds(1).plus(Time.hours(1.5)),
                        WeatherFront.Warm,
                        PressureSystem.Low,
                        PressureTendency(PressureCharacteristic.FallingFast, -4 / 3f),
                        WeatherCondition.Precipitation,
                        WeatherCondition.Wind,
                        WeatherCondition.Overcast
                    ),
                    weatherLater(
                        PressureSystem.Low,
                        WeatherCondition.Precipitation,
                        WeatherCondition.Overcast
                    )
                ),
                // warm front (storm)
                Arguments.of(
                    pressures(1030f, 1021f),
                    clouds(CloudGenus.Cirrus, CloudGenus.Altocumulus, CloudGenus.Stratus),
                    null,
                    weatherAt(
                        weatherTime.minusSeconds(1).plus(Time.hours(1.5)),
                        WeatherFront.Warm,
                        null,
                        PressureTendency(PressureCharacteristic.FallingFast, -3f),
                        WeatherCondition.Storm,
                        WeatherCondition.Precipitation,
                        WeatherCondition.Wind,
                        WeatherCondition.Overcast
                    ),
                    weatherLater(
                        PressureSystem.Low,
                        WeatherCondition.Precipitation,
                        WeatherCondition.Overcast
                    )
                ),
                // cold front (slow)
                Arguments.of(
                    steadyThenFalling(1030f, 1027f),
                    clouds(CloudGenus.Cirrus, CloudGenus.Altocumulus, CloudGenus.Cumulus),
                    null,
                    weatherAt(
                        weatherTime.minusSeconds(1).plus(Time.hours(1.5)),
                        WeatherFront.Cold,
                        PressureSystem.High,
                        PressureTendency(PressureCharacteristic.Falling, -1f),
                        WeatherCondition.Storm,
                        WeatherCondition.Precipitation,
                        WeatherCondition.Wind,
                        WeatherCondition.Overcast
                    ),
                    weatherLater(
                        PressureSystem.High,
                        WeatherCondition.Clear
                    )
                ),
                // cold front (fast)
                Arguments.of(
                    pressures(1009f, 1005f),
                    clouds(CloudGenus.Cirrus, CloudGenus.Altocumulus, CloudGenus.Cumulus),
                    null,
                    weatherAt(
                        weatherTime.minusSeconds(1).plus(Time.hours(1.5)),
                        WeatherFront.Cold,
                        PressureSystem.Low,
                        PressureTendency(PressureCharacteristic.FallingFast, -4 / 3f),
                        WeatherCondition.Storm,
                        WeatherCondition.Precipitation,
                        WeatherCondition.Wind,
                        WeatherCondition.Overcast
                    ),
                    weatherLater(
                        null,
                        WeatherCondition.Precipitation,
                        WeatherCondition.Overcast
                    )
                ),
                // cold front (storm)
                Arguments.of(
                    pressures(1030f, 1021f),
                    clouds(CloudGenus.Cirrus, CloudGenus.Altocumulus, CloudGenus.Cumulus),
                    null,
                    weatherAt(
                        weatherTime.minusSeconds(1).plus(Time.hours(1.5)),
                        WeatherFront.Cold,
                        null,
                        PressureTendency(PressureCharacteristic.FallingFast, -3f),
                        WeatherCondition.Storm,
                        WeatherCondition.Precipitation,
                        WeatherCondition.Wind,
                        WeatherCondition.Overcast
                    ),
                    weatherLater(
                        PressureSystem.High,
                        WeatherCondition.Precipitation,
                        WeatherCondition.Overcast
                    )
                ),

                // Cold front (passing)
                Arguments.of(
                    pressures(1027f, 1030f),
                    clouds(CloudGenus.Cirrus, CloudGenus.Altocumulus, CloudGenus.Cumulus),
                    null,
                    weatherAt(
                        weatherTime,
                        WeatherFront.Cold,
                        PressureSystem.High,
                        PressureTendency(PressureCharacteristic.Rising, 1f),
                        WeatherCondition.Clear
                    ),
                    weatherLater(
                        PressureSystem.High,
                        WeatherCondition.Clear
                    )
                ),

                // Overcast in high pressure
                Arguments.of(
                    pressures(1030f, 1030f),
                    clouds(CloudGenus.Stratus),
                    null,
                    weatherAt(
                        weatherTime,
                        null,
                        PressureSystem.High,
                        PressureTendency(PressureCharacteristic.Steady, 0f),
                        WeatherCondition.Overcast
                    ),
                    weatherLater(
                        PressureSystem.High
                    )
                ),

                // Clear in low pressure (rising)
                Arguments.of(
                    pressures(1000f, 1004f),
                    clouds(null),
                    null,
                    weatherAt(
                        weatherTime,
                        WeatherFront.Cold,
                        PressureSystem.Low,
                        PressureTendency(PressureCharacteristic.RisingFast, 4 / 3f),
                        WeatherCondition.Clear
                    ),
                    weatherLater(
                        null,
                        WeatherCondition.Clear
                    )
                ),

                // Clear cloud reading does not override steady low pressure precipitation
                Arguments.of(
                    pressures(1000f, 1000f),
                    clouds(null),
                    null,
                    weather(
                        null,
                        PressureSystem.Low,
                        PressureTendency(PressureCharacteristic.Steady, 0f),
                        WeatherCondition.Precipitation,
                        WeatherCondition.Wind,
                        WeatherCondition.Overcast
                    ),
                    weatherLater(
                        PressureSystem.Low,
                        WeatherCondition.Precipitation,
                        WeatherCondition.Overcast
                    )
                ),

                // Unknown
                Arguments.of(
                    pressures(1015f, 1015f),
                    emptyList<Reading<CloudGenus?>>(),
                    null,
                    weather(
                        null,
                        null,
                        PressureTendency(PressureCharacteristic.Steady, 0f)
                    ),
                    weatherLater(null)
                ),

                // Replaces unknown forecast (using pressure)
                Arguments.of(
                    pressures(
                        1020.2f,
                        1020.2f
                    ).map { it.copy(time = it.time.minus(Duration.ofHours(6))) } + pressures(
                        1019.8f,
                        1019.8f
                    ),
                    emptyList<Reading<CloudGenus?>>(),
                    null,
                    weatherAt(
                        weatherTime,
                        null,
                        null,
                        PressureTendency(PressureCharacteristic.Steady, 0f),
                        WeatherCondition.Clear
                    ),
                    weatherLater(null)
                ),

                // Does not replace unknown forecast using clouds older than 3 hours
                Arguments.of(
                    pressures(
                        1015f,
                        1015f
                    ),
                    clouds(CloudGenus.Stratus).map { it.copy(time = it.time.minus(Duration.ofHours(6))) },
                    null,
                    weather(
                        null,
                        null,
                        PressureTendency(PressureCharacteristic.Steady, 0f)
                    ),
                    weatherLater(null)
                ),

                // Ignores front-indicating clouds older than 24 hours
                Arguments.of(
                    emptyList<Reading<Pressure>>(),
                    listOf(
                        Reading(CloudGenus.Cirrus, weatherTime.minus(Duration.ofHours(26))),
                        Reading(CloudGenus.Altocumulus, weatherTime.minus(Duration.ofHours(25))),
                        Reading(
                            CloudGenus.Stratus,
                            weatherTime.minus(Duration.ofHours(24)).minusSeconds(1)
                        )
                    ),
                    null,
                    weather(
                        null,
                        null,
                        PressureTendency(PressureCharacteristic.Steady, 0f)
                    ),
                    weatherLater(null)
                ),

                // Ignores current cloud conditions older than 3 hours
                Arguments.of(
                    pressures(1030f, 1030f),
                    listOf(
                        Reading(CloudGenus.Stratus, weatherTime.minus(Duration.ofHours(4)))
                    ),
                    null,
                    weatherAt(
                        weatherTime,
                        null,
                        PressureSystem.High,
                        PressureTendency(PressureCharacteristic.Steady, 0f),
                        WeatherCondition.Clear
                    ),
                    weatherLater(
                        PressureSystem.High
                    )
                ),

                // Ignores pressures older than 48 hours
                Arguments.of(
                    listOf(
                        Reading(Pressure.hpa(1027f), weatherTime.minus(Duration.ofHours(52))),
                        Reading(Pressure.hpa(1030f), weatherTime.minus(Duration.ofHours(49)))
                    ),
                    emptyList<Reading<CloudGenus?>>(),
                    null,
                    weather(
                        null,
                        null,
                        PressureTendency(PressureCharacteristic.Steady, 0f)
                    ),
                    weatherLater(null)
                )
            )
        }

        @JvmStatic
        fun provideClimateForecasts(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(
                    "A shallow fall in a dry month is not precipitation",
                    linearPressure(1011f, 1010f), climate(precipitationMm = 20f),
                    WeatherCondition.Precipitation, false, false
                ),
                Arguments.of(
                    "A shallow fall in a wet month is precipitation",
                    linearPressure(1011f, 1010f), climate(precipitationMm = 120f),
                    WeatherCondition.Precipitation, false, true
                ),
                Arguments.of(
                    "A real fall in a dry month is precipitation",
                    linearPressure(1011f, 1007f), climate(precipitationMm = 20f),
                    WeatherCondition.Precipitation, false, true
                ),
                Arguments.of(
                    "Low steady pressure in a dry month is not later precipitation",
                    steadyPressure(1010f), climate(precipitationMm = 20f),
                    WeatherCondition.Precipitation, true, false
                ),
                Arguments.of(
                    "Low steady pressure in a wet month is later precipitation",
                    steadyPressure(1010f), climate(precipitationMm = 120f),
                    WeatherCondition.Precipitation, true, true
                ),
                Arguments.of(
                    "Precipitation in a warm, wet month is a thunderstorm",
                    linearPressure(1020f, 1014f), climate(precipitationMm = 100f, highCelsius = 25f),
                    WeatherCondition.Thunderstorm, false, true
                ),
                Arguments.of(
                    "Precipitation in a cool, wet month is not a thunderstorm",
                    linearPressure(1020f, 1014f), climate(precipitationMm = 100f, highCelsius = 12f),
                    WeatherCondition.Thunderstorm, false, false
                ),
                Arguments.of(
                    "Precipitation in a warm, dry month is not a thunderstorm",
                    linearPressure(1020f, 1014f), climate(precipitationMm = 20f, highCelsius = 25f),
                    WeatherCondition.Thunderstorm, false, false
                ),
                Arguments.of(
                    "Moderate pressure in a dry month is clear",
                    steadyPressure(1015f, hours = 12), climate(precipitationMm = 20f),
                    WeatherCondition.Clear, false, true
                ),
                Arguments.of(
                    "Moderate pressure in a wet month is not clear",
                    steadyPressure(1015f, hours = 12), climate(precipitationMm = 120f),
                    WeatherCondition.Clear, false, false
                ),
                Arguments.of(
                    "Low pressure in a very dry month is not overcast",
                    linearPressure(1007f, 1008f), climate(precipitationMm = 5f),
                    WeatherCondition.Overcast, false, false
                ),
                Arguments.of(
                    "Low pressure in a moderately dry month is overcast",
                    linearPressure(1007f, 1008f), climate(precipitationMm = 25f),
                    WeatherCondition.Overcast, false, true
                )
            )
        }

        private fun climate(precipitationMm: Float, highCelsius: Float = 20f): ForecastClimate {
            return ForecastClimate(
                temperatures(highCelsius - 10f, highCelsius),
                Distance.from(precipitationMm, DistanceUnits.Millimeters)
            )
        }

        private fun temperatures(low: Float, high: Float): Range<Temperature> {
            return Range(Temperature.celsius(low), Temperature.celsius(high))
        }

        private fun weatherLater(
            system: PressureSystem?,
            vararg conditions: WeatherCondition
        ): WeatherForecast {
            return WeatherForecast(
                null,
                conditions.toList(),
                null,
                system,
                null
            )
        }

        private fun weatherAt(
            time: Instant,
            front: WeatherFront?,
            system: PressureSystem?,
            tendency: PressureTendency,
            vararg conditions: WeatherCondition
        ): WeatherForecast {
            return WeatherForecast(
                time,
                conditions.toList(),
                front,
                system,
                tendency
            )
        }

        private fun weather(
            front: WeatherFront?,
            system: PressureSystem?,
            tendency: PressureTendency,
            vararg conditions: WeatherCondition
        ): WeatherForecast {
            return WeatherForecast(
                null,
                conditions.toList(),
                front,
                system,
                tendency
            )
        }

        private fun steadyPressure(hpa: Float, hours: Long = 24): List<Reading<Pressure>> {
            return linearPressure(hpa, hpa, hours)
        }

        private fun linearPressure(
            from: Float,
            to: Float,
            hours: Long = 12,
            start: Instant = weatherTime.minus(Duration.ofHours(hours))
        ): List<Reading<Pressure>> {
            return (0..hours).map {
                Reading(Pressure.hpa(from + (to - from) * it / hours), start.plus(Duration.ofHours(it)))
            }
        }

        private fun suddenDrop(hpa: Float, drop: Float): List<Reading<Pressure>> {
            return (12 downTo 0).map { hoursAgo ->
                val fraction = if (hoursAgo >= 3) 0f else (3 - hoursAgo) / 3f
                Reading(Pressure.hpa(hpa - drop * fraction), weatherTime.minus(Duration.ofHours(hoursAgo.toLong())))
            }
        }

        private fun skySwitch(hoursSinceClear: Long): List<Reading<Pressure>> {
            val switch = weatherTime.minus(Duration.ofHours(hoursSinceClear))
            return (24 downTo 0).map {
                val time = weatherTime.minus(Duration.ofHours(it.toLong()))
                Reading(Pressure.hpa(if (time < switch) 1020.5f else 1019.5f), time)
            }
        }

        private fun unsettledPressure(): List<Reading<Pressure>> {
            return linearPressure(1022f, 1014f, hours = 24, start = weatherTime.minus(Duration.ofHours(48))) +
                linearPressure(1014f, 1013.2f, hours = 24).drop(1)
        }

        private fun tendencyOf(pressures: List<Reading<Pressure>>, characteristic: PressureCharacteristic): PressureTendency {
            val current = pressures.last()
            val target = current.time.minus(Duration.ofHours(3))
            val past = pressures.filter { it != current }.minBy { Duration.between(it.time, target).abs() }
            val seconds = Duration.between(past.time, current.time).seconds
            val change = current.value.hpa().value - past.value.hpa().value
            return PressureTendency(characteristic, (change / seconds) * 60 * 60)
        }

        private fun precipitationType(low: Float, high: Float, type: WeatherCondition): Arguments {
            val pressures = linearPressure(1011.5f, 1010.5f)
            return Arguments.of(
                pressures,
                emptyList<Reading<CloudGenus?>>(),
                temperatures(low, high),
                weather(
                    null,
                    null,
                    tendencyOf(pressures, PressureCharacteristic.Steady),
                    WeatherCondition.Precipitation,
                    WeatherCondition.Overcast,
                    type
                ),
                weatherLater(null, WeatherCondition.Precipitation, WeatherCondition.Overcast, type)
            )
        }

        private fun thunderstorm(low: Float, high: Float, isThunderstorm: Boolean): Arguments {
            val pressures = linearPressure(1015f, 1005f, hours = 3)
            val conditions = listOfNotNull(
                WeatherCondition.Storm,
                WeatherCondition.Thunderstorm.takeIf { isThunderstorm },
                WeatherCondition.Precipitation,
                WeatherCondition.Wind,
                WeatherCondition.Overcast,
                WeatherCondition.Rain
            )
            return Arguments.of(
                pressures,
                emptyList<Reading<CloudGenus?>>(),
                temperatures(low, high),
                weather(
                    WeatherFront.Warm,
                    PressureSystem.Low,
                    tendencyOf(pressures, PressureCharacteristic.FallingFast),
                    *conditions.toTypedArray()
                ),
                weatherLater(PressureSystem.Low, WeatherCondition.Precipitation, WeatherCondition.Overcast, WeatherCondition.Rain)
            )
        }

        private fun steadyThenFalling(steady: Float, now: Float): List<Reading<Pressure>> {
            return listOf(Reading(Pressure.hpa(steady), weatherTime.minus(Duration.ofHours(12)))) + pressures(steady, now)
        }

        private fun pressures(last: Float, now: Float): List<Reading<Pressure>> {
            val time = weatherTime
            return listOf(
                Reading(Pressure.hpa(last), time.minus(Duration.ofHours(3))),
                Reading(Pressure.hpa(now), time)
            )
        }

        private fun clouds(vararg clouds: CloudGenus?): List<Reading<CloudGenus?>> {
            var time = weatherTime.minusSeconds(clouds.size.toLong())
            return clouds.map {
                val r = Reading(it, time)
                time = time.plusSeconds(1)
                r
            }
        }

        @JvmStatic
        fun provideForecasts(): Stream<Arguments> {
            // First argument not used yet
            return Stream.of(
                Arguments.of(PressureCharacteristic.Steady, 0f, -6f, Weather.NoChange),
                Arguments.of(PressureCharacteristic.FallingFast, -6f, -6f, Weather.Storm),
                Arguments.of(PressureCharacteristic.FallingFast, -8f, -7f, Weather.Storm),
                Arguments.of(PressureCharacteristic.FallingFast, -6 / 3f, null, Weather.Storm),
                Arguments.of(
                    PressureCharacteristic.FallingFast,
                    -5 / 3f,
                    null,
                    Weather.WorseningFast
                ),
                Arguments.of(
                    PressureCharacteristic.FallingFast,
                    -4f,
                    -6f,
                    Weather.WorseningFast
                ),
                Arguments.of(PressureCharacteristic.Falling, -2f, -6f, Weather.WorseningSlow),
                Arguments.of(PressureCharacteristic.Rising, 2f, -6f, Weather.ImprovingSlow),
                Arguments.of(
                    PressureCharacteristic.RisingFast,
                    8f,
                    -6f,
                    Weather.ImprovingFast
                ),
            )
        }

        @JvmStatic
        fun provideTendencies(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(
                    1000f,
                    1000f,
                    Duration.ofHours(3),
                    2f,
                    PressureTendency(PressureCharacteristic.Steady, 0f)
                ),
                Arguments.of(
                    1000f,
                    1001f,
                    Duration.ofHours(3),
                    2 / 3f,
                    PressureTendency(PressureCharacteristic.Steady, 1 / 3f)
                ),
                Arguments.of(
                    1000f,
                    1004f,
                    Duration.ofHours(3),
                    2 / 3f,
                    PressureTendency(PressureCharacteristic.RisingFast, 4 / 3f)
                ),
                Arguments.of(
                    1000f,
                    1003f,
                    Duration.ofHours(3),
                    2 / 3f,
                    PressureTendency(PressureCharacteristic.Rising, 1f)
                ),
                Arguments.of(
                    1004f,
                    1000f,
                    Duration.ofHours(3),
                    2 / 3f,
                    PressureTendency(PressureCharacteristic.FallingFast, -4 / 3f)
                ),
                Arguments.of(
                    1002f,
                    1000f,
                    Duration.ofHours(3),
                    2 / 3f,
                    PressureTendency(PressureCharacteristic.Falling, -2 / 3f)
                ),
                Arguments.of(
                    1002f,
                    1000f,
                    Duration.ofHours(3),
                    1 / 3f,
                    PressureTendency(PressureCharacteristic.Falling, -2 / 3f)
                ),
                Arguments.of(
                    1003f,
                    1000f,
                    Duration.ofHours(3),
                    1 / 3f,
                    PressureTendency(PressureCharacteristic.FallingFast, -1f)
                ),
                Arguments.of(
                    1002f,
                    1000f,
                    Duration.ofHours(2),
                    1 / 3f,
                    PressureTendency(PressureCharacteristic.FallingFast, -1f)
                ),
                Arguments.of(
                    1008f,
                    1000f,
                    Duration.ofHours(4),
                    2 / 3f,
                    PressureTendency(PressureCharacteristic.FallingFast, -2f)
                ),
                Arguments.of(
                    1000f,
                    1000f,
                    Duration.ZERO,
                    2 / 3f,
                    PressureTendency(PressureCharacteristic.Steady, 0f)
                ),
                Arguments.of(
                    1000.1f,
                    1000f,
                    Duration.ZERO,
                    2 / 3f,
                    PressureTendency(PressureCharacteristic.Steady, 0f)
                ),
            )
        }

        @JvmStatic
        fun provideHeatIndex(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(0f, 0f, 0f),
                Arguments.of(1f, 0f, 1f),
                Arguments.of(26f, 0f, 26f),
                Arguments.of(27f, 80f, 30f),
                Arguments.of(30f, 80f, 38f),
                Arguments.of(30f, 100f, 44f),
                Arguments.of(30f, 45f, 30f),
                Arguments.of(36f, 60f, 48f),
            )
        }

        @JvmStatic
        fun provideHeatAlert(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(-26f, HeatAlert.FrostbiteDanger),
                Arguments.of(-25f, HeatAlert.FrostbiteDanger),
                Arguments.of(-24f, HeatAlert.FrostbiteWarning),
                Arguments.of(-17f, HeatAlert.FrostbiteWarning),
                Arguments.of(-16f, HeatAlert.FrostbiteCaution),
                Arguments.of(5f, HeatAlert.FrostbiteCaution),
                Arguments.of(6f, HeatAlert.Normal),
                Arguments.of(26f, HeatAlert.Normal),
                Arguments.of(27f, HeatAlert.HeatCaution),
                Arguments.of(32.5f, HeatAlert.HeatCaution),
                Arguments.of(33f, HeatAlert.HeatWarning),
                Arguments.of(39f, HeatAlert.HeatWarning),
                Arguments.of(40f, HeatAlert.HeatAlert),
                Arguments.of(50f, HeatAlert.HeatAlert),
                Arguments.of(51f, HeatAlert.HeatDanger),
            )
        }

        @JvmStatic
        fun provideDewPoint(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(20f, 100f, 20f),
                Arguments.of(21f, 90f, 19f),
                Arguments.of(15f, 24f, -5f),
                Arguments.of(16f, 10f, -16f),
            )
        }

        @JvmStatic
        fun provideLightningStrikes(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(Instant.ofEpochSecond(0), Instant.ofEpochSecond(1), 343f),
                Arguments.of(Instant.ofEpochSecond(0), Instant.ofEpochSecond(2), 686f),
                Arguments.of(Instant.ofEpochSecond(0), Instant.ofEpochSecond(10), 3430f),
                Arguments.of(Instant.ofEpochSecond(0), Instant.ofEpochSecond(0), 0f),
                Arguments.of(Instant.ofEpochSecond(1), Instant.ofEpochSecond(0), 0f),
            )
        }

        @JvmStatic
        fun provideLightningStrikeDistances(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(Distance.kilometers(10f).meters().value, true),
                Arguments.of(Distance.kilometers(10.1f).meters().value, false),
                Arguments.of(10000f, true),
                Arguments.of(100f, true),
            )
        }

        @JvmStatic
        fun provideSeasons(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(Season.Summer, false, LocalDate.of(2021, 1, 1)),
                Arguments.of(Season.Summer, false, LocalDate.of(2021, 2, 28)),
                Arguments.of(Season.Fall, false, LocalDate.of(2021, 3, 1)),
                Arguments.of(Season.Fall, false, LocalDate.of(2021, 5, 31)),
                Arguments.of(Season.Winter, false, LocalDate.of(2021, 6, 1)),
                Arguments.of(Season.Winter, false, LocalDate.of(2021, 8, 31)),
                Arguments.of(Season.Spring, false, LocalDate.of(2021, 9, 1)),
                Arguments.of(Season.Spring, false, LocalDate.of(2021, 11, 30)),
                Arguments.of(Season.Summer, false, LocalDate.of(2021, 12, 1)),
                Arguments.of(Season.Summer, false, LocalDate.of(2021, 12, 31)),

                Arguments.of(Season.Winter, true, LocalDate.of(2021, 1, 1)),
                Arguments.of(Season.Winter, true, LocalDate.of(2021, 2, 28)),
                Arguments.of(Season.Spring, true, LocalDate.of(2021, 3, 1)),
                Arguments.of(Season.Spring, true, LocalDate.of(2021, 5, 31)),
                Arguments.of(Season.Summer, true, LocalDate.of(2021, 6, 1)),
                Arguments.of(Season.Summer, true, LocalDate.of(2021, 8, 31)),
                Arguments.of(Season.Fall, true, LocalDate.of(2021, 9, 1)),
                Arguments.of(Season.Fall, true, LocalDate.of(2021, 11, 30)),
                Arguments.of(Season.Winter, true, LocalDate.of(2021, 12, 1)),
                Arguments.of(Season.Winter, true, LocalDate.of(2021, 12, 31)),
            )
        }

    }

    @ParameterizedTest
    @CsvSource("0, 0.1", "1, 4.0", "2, 6.55", "5, 9.13", "8, 9.57")
    fun raindropsFallFasterTheLargerTheyAre(diameterMillimeters: Float, metersPerSecond: Float) {
        assertEquals(metersPerSecond, Meteorology.getRaindropTerminalVelocity(diameterMillimeters), 0.01f)
    }

    @ParameterizedTest
    @CsvSource("1, 4.1", "10, 2.52", "100, 1.55")
    fun heavierRainHasMoreLargeDrops(millimetersPerHour: Float, falloff: Float) {
        assertEquals(falloff, Meteorology.getRaindropSizeFalloff(millimetersPerHour), 0.01f)
    }

    @Test
    fun strongerStrokesMakeLowerThunder() {
        assertEquals(173f, Meteorology.getThunderFrequency(5e5f), 1f)
        assertEquals(173f / 2f, Meteorology.getThunderFrequency(2e6f), 1f)
        assertEquals(173f * 0.5f, Meteorology.getThunderFrequency(5e5f, airPressurePascals = 101325f / 4f), 1f)
    }

}
