package com.kylecorry.sol.science.oceanography

import com.kylecorry.sol.math.MathExtensions.roundPlaces
import com.kylecorry.sol.math.optimization.GoldenSearchExtremaFinder
import com.kylecorry.sol.math.statistics.Statistics
import com.kylecorry.sol.science.oceanography.waterlevel.*
import com.kylecorry.sol.time.Time
import com.kylecorry.sol.time.Time.roundNearestMinute
import com.kylecorry.sol.units.*
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.io.File
import java.net.http.HttpClient
import java.time.*
import java.util.stream.Stream

internal class OceanographyTest {
    @Test
    fun getLunitidalInterval() {
        val location = Coordinate(42.0, -72.0)
        val time = ZonedDateTime.of(2026, 4, 17, 14, 53, 0, 0, ZoneId.of("America/New_York"))

        val interval = Oceanography.getLunitidalInterval(time, location)
        assertEquals(Duration.ofMinutes(120), interval?.toMinutes()?.let { Duration.ofMinutes(it) })
    }

    @Test
    fun getMeanLunitidalIntervalAveragesToThirtyMinutesForApril2026ReferenceTides() {
        val location = Coordinate(42.0, -72.0)
        val highs = listOf(
            ZonedDateTime.parse("2026-04-13T10:06:00-04:00[America/New_York]"),
            ZonedDateTime.parse("2026-04-13T22:34:00-04:00[America/New_York]"),
            ZonedDateTime.parse("2026-04-14T10:55:00-04:00[America/New_York]"),
            ZonedDateTime.parse("2026-04-14T23:23:00-04:00[America/New_York]"),
        )

        val interval = Oceanography.getMeanLunitidalInterval(highs, location)

        assertEquals(Duration.ofMinutes(30), interval?.toMinutes()?.let { Duration.ofMinutes(it) })
    }

    @Test
    fun getTidalRange() {
        val cases = listOf(
            Pair(LocalDateTime.of(2020, Month.SEPTEMBER, 13, 6, 0), TidalRange.Neap),
            Pair(LocalDateTime.of(2020, Month.SEPTEMBER, 17, 6, 0), TidalRange.Spring),
            Pair(LocalDateTime.of(2020, Month.SEPTEMBER, 8, 6, 0), TidalRange.Normal)
        )

        for (case in cases) {
            val tide =
                Oceanography.getTidalRange(ZonedDateTime.of(case.first, ZoneId.of("America/New_York")))
            assertEquals(case.second, tide)
        }

    }

    @Test
    fun getTidesHarmonics() {
        val constituents = listOf(
            Triple(1, 0.505968f, 2.3f),
            Triple(2, 0.10668f, 25.0f),
            Triple(3, 0.124968f, 345.8f),
            Triple(4, 0.06096000000000001f, 166.1f),
            Triple(5, 0.057912000000000005f, 35.8f),
            Triple(6, 0.045720000000000004f, 202.0f),
            Triple(7, 0.006096000000000001f, 220.1f),
            Triple(8, 0.009144f, 19.5f),
            Triple(9, 0.006096000000000001f, 5.1f),
            Triple(10, 0.027432f, 347.9f),
            Triple(11, 0.021336000000000004f, 341.0f),
            Triple(12, 0.0f, 222.9f),
            Triple(13, 0.024384000000000003f, 344.5f),
            Triple(14, 0.018288f, 333.0f),
            Triple(15, 0.0030480000000000004f, 195.7f),
            Triple(16, 0.0030480000000000004f, 345.5f),
            Triple(17, 0.006096000000000001f, 121.9f),
            Triple(18, 0.0030480000000000004f, 204.0f),
            Triple(19, 0.006096000000000001f, 181.1f),
            Triple(20, 0.018288f, 73.9f),
            Triple(21, 0.015240000000000002f, 75.1f),
            Triple(22, 0.06096000000000001f, 145.3f),
            Triple(23, 0.0f, 0.0f),
            Triple(24, 0.0f, 0.0f),
            Triple(25, 0.0030480000000000004f, 230.9f),
            Triple(26, 0.012192000000000001f, 185.3f),
            Triple(27, 0.009144f, 9.0f),
            Triple(28, 0.0f, 252.2f),
            Triple(29, 0.0030480000000000004f, 172.9f),
            Triple(30, 0.021336000000000004f, 176.6f),
            Triple(31, 0.0030480000000000004f, 48.8f),
            Triple(32, 0.006096000000000001f, 34.1f),
            Triple(33, 0.012192000000000001f, 349.9f),
            Triple(34, 0.009144f, 357.1f),
            Triple(35, 0.030480000000000004f, 21.7f),
            Triple(36, 0.0f, 330.4f),
            Triple(37, 0.015240000000000002f, 106.4f)
        ).mapNotNull {
            val (order, amplitude, phase) = it
            val constituent = TideConstituent.entries.firstOrNull { constituent -> constituent.id == order.toLong() }
            if (constituent == null) {
                null
            } else {
                TidalHarmonic(constituent, amplitude, phase)
            }
        }

        val start = ZonedDateTime.of(2024, 7, 1, 0, 0, 0, 0, ZoneId.of("America/New_York"))
        val end = ZonedDateTime.of(2024, 7, 29, 0, 0, 0, 0, ZoneId.of("America/New_York"))
        val station = "8452660"
        val url =
            "https://api.tidesandcurrents.noaa.gov/api/prod/datagetter?product=predictions&application=NOS.COOPS.TAC.WL&begin_date=20240701&end_date=20240730&datum=MLLW&station=$station&time_zone=lst_ldt&units=english&interval=hilo&format=csv"
        File("temp").mkdirs()

        val sourceString = if (File("temp/${station}.csv").exists()) {
            File("temp/${station}.csv").readText()
        } else {
            // Download the file
            val httpClient = HttpClient.newHttpClient()
            val request = java.net.http.HttpRequest.newBuilder()
                .uri(java.net.URI.create(url))
                .build()
            val response = httpClient.send(request, java.net.http.HttpResponse.BodyHandlers.ofString())
            val body = response.body()
            File("temp/${station}.csv").writeText(body)
            body
        }

        val source = sourceString.trim().lines().drop(1).map {
            val parts = it.split(",")
            Tide(
                LocalDateTime.parse(parts[0].replace(" ", "T")).atZone(ZoneId.of("America/New_York")),
                parts[2] == "H",
                parts[1].toFloat()
            )
        }

        testCalculator("Harmonic", HarmonicWaterLevelCalculator(constituents), start, end, source)
    }

    @Test
    fun canGetTides() {
        val location = Coordinate(42.8150, -70.8733)
        val start = ZonedDateTime.of(2024, 7, 1, 0, 0, 0, 0, ZoneId.of("America/New_York"))
        val end = ZonedDateTime.of(2024, 7, 29, 0, 0, 0, 0, ZoneId.of("America/New_York"))
        val station = "8452660"
        val url =
            "https://api.tidesandcurrents.noaa.gov/api/prod/datagetter?product=predictions&application=NOS.COOPS.TAC.WL&begin_date=20240701&end_date=20240730&datum=MLLW&station=$station&time_zone=lst_ldt&units=english&interval=hilo&format=csv"
        File("temp").mkdirs()

        val sourceString = if (File("temp/${station}.csv").exists()) {
            File("temp/${station}.csv").readText()
        } else {
            // Download the file
            val httpClient = HttpClient.newHttpClient()
            val request = java.net.http.HttpRequest.newBuilder()
                .uri(java.net.URI.create(url))
                .build()
            val response = httpClient.send(request, java.net.http.HttpResponse.BodyHandlers.ofString())
            val body = response.body()
            File("temp/${station}.csv").writeText(body)
            body
        }

        val source = sourceString.trim().lines().drop(1).map {
            val parts = it.split(",")
            Tide(
                LocalDateTime.parse(parts[0].replace(" ", "T")).atZone(ZoneId.of("America/New_York")),
                parts[2] == "H",
                parts[1].toFloat()
            )
        }

        val highs = source.filter { it.isHigh }.map { it.time }
        val lows = source.filter { !it.isHigh }.map { it.time }
        val localLunitidalInterval = Oceanography.getMeanLunitidalInterval(highs, location) ?: Duration.ZERO
        val localLowLunitidalInterval = Oceanography.getMeanLunitidalInterval(lows, location) ?: Duration.ZERO
        val utcLunitidalInterval =
            Oceanography.getMeanLunitidalInterval(highs) ?: Duration.ZERO
        val utcLowLunitidalInterval =
            Oceanography.getMeanLunitidalInterval(lows) ?: Duration.ZERO

        println("Local lunitidal interval: ${Time.hours(localLunitidalInterval).roundPlaces(2)}")
        println("UTC lunitidal interval: ${Time.hours(utcLunitidalInterval).roundPlaces(2)}")
        println("UTC low lunitidal interval: ${Time.hours(utcLowLunitidalInterval).roundPlaces(2)}")
        println()

        val calculators = listOf(
            "LUNITIDAL HARMONIC (LOCAL)" to HarmonicLunitidalWaterLevelCalculator(localLunitidalInterval, location),
            "LUNITIDAL HARMONIC (UTC)" to HarmonicLunitidalWaterLevelCalculator(utcLunitidalInterval),
            "TIDE CLOCK" to TideClockWaterLevelCalculator(Tide.high(highs.first()), TideConstituent.M2.speed),
            "LUNITIDAL (LOCAL)" to LunitidalWaterLevelCalculator(localLunitidalInterval, location),
            "LUNITIDAL (LOCAL; HIGH AND LOW)" to LunitidalWaterLevelCalculator(
                localLunitidalInterval,
                location,
                localLowLunitidalInterval
            ),
            "LUNITIDAL (UTC)" to LunitidalWaterLevelCalculator(
                utcLunitidalInterval,
                lowLunitidalInterval = utcLowLunitidalInterval
            ),
        )

        calculators.forEach { (name, calculator) ->
            testCalculator(name, calculator, start, end, source)
        }
    }

    private fun testCalculator(
        name: String,
        calculator: IWaterLevelCalculator,
        start: ZonedDateTime,
        end: ZonedDateTime,
        references: List<Tide>
    ) {
        val tides = Oceanography.getTides(
            calculator,
            start,
            end,
            GoldenSearchExtremaFinder(30.0, 1.0)
        )

        val deltas = mutableListOf<Float>()


        for (i in tides.indices) {
            val tide = tides[i].time.roundNearestMinute()
            val refTide =
                references.filter { it.isHigh == tides[i].isHigh }
                    .minByOrNull { Duration.between(it.time, tide).abs() }!!
            val d = Duration.between(refTide.time, tide).abs()
            deltas.add(d.toMinutes().toFloat())
        }

        val average = Statistics.mean(deltas)
        val max = deltas.max()
        val quantile95 = Statistics.quantile(deltas, 0.95f)
        val quantile80 = Statistics.quantile(deltas, 0.8f)
        val quantile50 = Statistics.quantile(deltas, 0.5f)
        println(name)
        println("Average: $average")
        println("Max: $max")
        println("95th percentile: $quantile95")
        println("80th percentile: $quantile80")
        println("50th percentile: $quantile50")
        println()

        assertTrue(average < 35)
        assertTrue(max < 90)
        assertTrue(quantile95 < 70)
        assertTrue(quantile80 < 60)
        assertTrue(quantile50 < 30)
    }


    //    @Test
    fun generateHarmonicFile() {
        val harmonics = listOf(
            TidalHarmonic(TideConstituent.M2, 1.66f, 2.3f),
            TidalHarmonic(TideConstituent.S2, 0.35f, 25f),
            TidalHarmonic(TideConstituent.N2, 0.41f, 345.8f),
            TidalHarmonic(TideConstituent.K1, 0.2f, 166.1f),
            TidalHarmonic(TideConstituent.O1, 0.15f, 202f),
            TidalHarmonic(TideConstituent.P1, 0.07f, 176.6f),
            TidalHarmonic(TideConstituent.M4, 0.19f, 35.8f),
            TidalHarmonic(TideConstituent.K2, 0.1f, 21.7f),
            TidalHarmonic(TideConstituent.L2, 0.04f, 349.9f),
            TidalHarmonic(TideConstituent.MS4, 0.05f, 106.4f),
            TidalHarmonic(TideConstituent.Z0, 0f, 0f)
        )

        val zone = ZoneId.of("America/New_York")
        val date = LocalDate.of(2021, 1, 1)


        val levels = mutableListOf<Float>()

        val file = File("harmonics.csv")
        var time = date.atStartOfDay()
        while (time.toLocalDate() <= date.plusDays(30)) {
            val level = HarmonicWaterLevelCalculator(harmonics).calculate(
                ZonedDateTime.of(time, zone)
            )

            levels.add(level)

            time = time.plusMinutes(1)
        }

        file.writeText(levels.joinToString(","))
    }


    private fun timeEquals(actual: ZonedDateTime?, expected: ZonedDateTime?, precision: Duration) {
        val duration = Duration.between(actual, expected).abs()
        assertEquals(
            0.0,
            duration.toMillis().toDouble(),
            precision.toMillis().toDouble(),
            "Expected $actual to equal $expected"
        )
    }

    @Test
    fun canCalculateDepth() {
        val currentPressure = Pressure.hpa(2222.516f)

        val depth = Oceanography.getDepth(currentPressure, Pressure.hpa(1013f))

        val expected = Distance.from(12f, DistanceUnits.Meters)

        assertEquals(expected.value, depth.value, 0.1f)
    }

    @Test
    fun depthReturnsZeroWhenAboveWater() {
        val currentPressure = Pressure.hpa(1000f)

        val depth = Oceanography.getDepth(currentPressure, Pressure.hpa(1013f))

        val expected = Distance.from(0f, DistanceUnits.Meters)

        assertEquals(expected, depth)
    }


    @ParameterizedTest
    @MethodSource("provideMeanLowerLowWater")
    fun getMeanLowerLowWater(harmonics: List<TidalHarmonic>, meanSeaLevelAboveMeanLowerLowWater: Float) {
        val datum = Oceanography.getMeanLowerLowWater(harmonics)
        assertEquals(-meanSeaLevelAboveMeanLowerLowWater, datum, 0.03f)
    }

    companion object {

        @JvmStatic
        fun provideMeanLowerLowWater(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(
                    listOf(
                        TidalHarmonic(TideConstituent.M2, 0.505f, 2.3f),
                        TidalHarmonic(TideConstituent.S2, 0.108f, 25.0f),
                        TidalHarmonic(TideConstituent.N2, 0.124f, 345.8f),
                        TidalHarmonic(TideConstituent.K1, 0.062f, 166.1f),
                        TidalHarmonic(TideConstituent.M4, 0.057f, 35.8f),
                        TidalHarmonic(TideConstituent.O1, 0.047f, 202.0f),
                        TidalHarmonic(TideConstituent.M6, 0.005f, 220.1f),
                        TidalHarmonic(TideConstituent.MK3, 0.008f, 19.5f),
                        TidalHarmonic(TideConstituent.S4, 0.007f, 5.1f),
                        TidalHarmonic(TideConstituent.MN4, 0.026f, 347.9f),
                        TidalHarmonic(TideConstituent.NU2, 0.021f, 341.0f),
                        TidalHarmonic(TideConstituent.S6, 0.001f, 222.9f),
                        TidalHarmonic(TideConstituent.MU2, 0.025f, 344.5f),
                        TidalHarmonic(TideConstituent.TWO_N2, 0.018f, 333.0f),
                        TidalHarmonic(TideConstituent.OO1, 0.004f, 195.7f),
                        TidalHarmonic(TideConstituent.LAM2, 0.002f, 345.5f),
                        TidalHarmonic(TideConstituent.S1, 0.007f, 121.9f),
                        TidalHarmonic(TideConstituent.M1, 0.004f, 204.0f),
                        TidalHarmonic(TideConstituent.J1, 0.005f, 181.1f),
                        TidalHarmonic(TideConstituent.MM, 0.017f, 73.9f),
                        TidalHarmonic(TideConstituent.SSA, 0.016f, 75.1f),
                        TidalHarmonic(TideConstituent.SA, 0.061f, 145.3f),
                        TidalHarmonic(TideConstituent.RHO, 0.003f, 230.9f),
                        TidalHarmonic(TideConstituent.Q1, 0.013f, 185.3f),
                        TidalHarmonic(TideConstituent.T2, 0.009f, 9.0f),
                        TidalHarmonic(TideConstituent.R2, 0.001f, 252.2f),
                        TidalHarmonic(TideConstituent.TWO_Q1, 0.002f, 172.9f),
                        TidalHarmonic(TideConstituent.P1, 0.022f, 176.6f),
                        TidalHarmonic(TideConstituent.TWO_SM2, 0.002f, 48.8f),
                        TidalHarmonic(TideConstituent.M3, 0.006f, 34.1f),
                        TidalHarmonic(TideConstituent.L2, 0.011f, 349.9f),
                        TidalHarmonic(TideConstituent.TWO_MK3, 0.01f, 357.1f),
                        TidalHarmonic(TideConstituent.K2, 0.03f, 21.7f),
                        TidalHarmonic(TideConstituent.M8, 0.001f, 330.4f),
                        TidalHarmonic(TideConstituent.MS4, 0.014f, 106.4f)
                    ),
                    0.529f
                ),
                Arguments.of(
                    listOf(
                        TidalHarmonic(TideConstituent.M2, 0.576f, 208.2f),
                        TidalHarmonic(TideConstituent.S2, 0.137f, 216.2f),
                        TidalHarmonic(TideConstituent.N2, 0.122f, 183.2f),
                        TidalHarmonic(TideConstituent.K1, 0.37f, 225.4f),
                        TidalHarmonic(TideConstituent.M4, 0.022f, 136.8f),
                        TidalHarmonic(TideConstituent.O1, 0.23f, 208.4f),
                        TidalHarmonic(TideConstituent.M6, 0.002f, 7.3f),
                        TidalHarmonic(TideConstituent.MK3, 0.018f, 124.1f),
                        TidalHarmonic(TideConstituent.MN4, 0.008f, 112.0f),
                        TidalHarmonic(TideConstituent.NU2, 0.026f, 189.9f),
                        TidalHarmonic(TideConstituent.MU2, 0.007f, 100.2f),
                        TidalHarmonic(TideConstituent.TWO_N2, 0.013f, 153.3f),
                        TidalHarmonic(TideConstituent.OO1, 0.012f, 260.0f),
                        TidalHarmonic(TideConstituent.LAM2, 0.007f, 214.3f),
                        TidalHarmonic(TideConstituent.S1, 0.007f, 282.6f),
                        TidalHarmonic(TideConstituent.M1, 0.011f, 237.5f),
                        TidalHarmonic(TideConstituent.J1, 0.019f, 244.3f),
                        TidalHarmonic(TideConstituent.SSA, 0.03f, 272.3f),
                        TidalHarmonic(TideConstituent.SA, 0.044f, 200.2f),
                        TidalHarmonic(TideConstituent.MF, 0.015f, 153.1f),
                        TidalHarmonic(TideConstituent.RHO, 0.009f, 200.0f),
                        TidalHarmonic(TideConstituent.Q1, 0.041f, 202.4f),
                        TidalHarmonic(TideConstituent.T2, 0.009f, 204.6f),
                        TidalHarmonic(TideConstituent.R2, 0.001f, 126.8f),
                        TidalHarmonic(TideConstituent.TWO_Q1, 0.006f, 208.6f),
                        TidalHarmonic(TideConstituent.P1, 0.114f, 222.1f),
                        TidalHarmonic(TideConstituent.TWO_SM2, 0.003f, 37.3f),
                        TidalHarmonic(TideConstituent.M3, 0.003f, 37.6f),
                        TidalHarmonic(TideConstituent.L2, 0.018f, 229.6f),
                        TidalHarmonic(TideConstituent.TWO_MK3, 0.014f, 92.2f),
                        TidalHarmonic(TideConstituent.K2, 0.04f, 206.0f),
                        TidalHarmonic(TideConstituent.M8, 0.001f, 108.5f),
                        TidalHarmonic(TideConstituent.MS4, 0.01f, 149.0f)
                    ),
                    0.951f
                ),
                Arguments.of(
                    listOf(
                        TidalHarmonic(TideConstituent.M2, 0.671f, 18.2f),
                        TidalHarmonic(TideConstituent.S2, 0.128f, 42.9f),
                        TidalHarmonic(TideConstituent.N2, 0.156f, 0.5f),
                        TidalHarmonic(TideConstituent.K1, 0.103f, 178.5f),
                        TidalHarmonic(TideConstituent.M4, 0.024f, 264.1f),
                        TidalHarmonic(TideConstituent.O1, 0.051f, 176.3f),
                        TidalHarmonic(TideConstituent.M6, 0.023f, 150.4f),
                        TidalHarmonic(TideConstituent.MK3, 0.008f, 69.5f),
                        TidalHarmonic(TideConstituent.S4, 0.011f, 20.8f),
                        TidalHarmonic(TideConstituent.MN4, 0.011f, 265.9f),
                        TidalHarmonic(TideConstituent.NU2, 0.026f, 359.7f),
                        TidalHarmonic(TideConstituent.S6, 0.001f, 272.0f),
                        TidalHarmonic(TideConstituent.MU2, 0.023f, 10.0f),
                        TidalHarmonic(TideConstituent.TWO_N2, 0.022f, 347.7f),
                        TidalHarmonic(TideConstituent.OO1, 0.003f, 209.5f),
                        TidalHarmonic(TideConstituent.LAM2, 0.008f, 10.5f),
                        TidalHarmonic(TideConstituent.S1, 0.013f, 132.1f),
                        TidalHarmonic(TideConstituent.M1, 0.004f, 247.4f),
                        TidalHarmonic(TideConstituent.J1, 0.004f, 196.6f),
                        TidalHarmonic(TideConstituent.SSA, 0.032f, 55.3f),
                        TidalHarmonic(TideConstituent.SA, 0.094f, 144.6f),
                        TidalHarmonic(TideConstituent.RHO, 0.002f, 143.9f),
                        TidalHarmonic(TideConstituent.Q1, 0.011f, 196.6f),
                        TidalHarmonic(TideConstituent.T2, 0.012f, 32.4f),
                        TidalHarmonic(TideConstituent.R2, 0.002f, 299.9f),
                        TidalHarmonic(TideConstituent.TWO_Q1, 0.004f, 234.6f),
                        TidalHarmonic(TideConstituent.P1, 0.033f, 178.8f),
                        TidalHarmonic(TideConstituent.TWO_SM2, 0.002f, 357.9f),
                        TidalHarmonic(TideConstituent.M3, 0.01f, 66.1f),
                        TidalHarmonic(TideConstituent.L2, 0.023f, 21.0f),
                        TidalHarmonic(TideConstituent.TWO_MK3, 0.006f, 44.7f),
                        TidalHarmonic(TideConstituent.K2, 0.036f, 44.5f),
                        TidalHarmonic(TideConstituent.M8, 0.002f, 332.2f),
                        TidalHarmonic(TideConstituent.MS4, 0.015f, 258.9f)
                    ),
                    0.783f
                )
            )
        }

        @JvmStatic
        fun provideTides(): Stream<Arguments> {
            val reference1 = time(2021, 3, 15, 10, 7, "America/New_York")
            return Stream.of(
                Arguments.of(
                    reference1, LocalDate.of(2021, 3, 16), listOf(
                        Tide.low(time(2021, 3, 16, 4, 31, "America/New_York")),
                        Tide.high(time(2021, 3, 16, 10, 43, "America/New_York")),
                        Tide.low(time(2021, 3, 16, 16, 9, "America/New_York")),
                        Tide.high(time(2021, 3, 16, 22, 57, "America/New_York"))
                    )
                )
            )
        }

        private fun time(
            year: Int,
            month: Int,
            day: Int,
            hour: Int,
            minute: Int,
            zone: String
        ): ZonedDateTime {
            return ZonedDateTime.of(year, month, day, hour, minute, 0, 0, ZoneId.of(zone))
        }

    }

}
