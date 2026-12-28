package com.kylecorry.sol.science.astronomy

import com.kylecorry.sol.science.astronomy.eclipse.EclipseType
import com.kylecorry.sol.science.astronomy.locators.Moon
import com.kylecorry.sol.science.astronomy.locators.Planet
import com.kylecorry.sol.science.astronomy.meteors.MeteorShower
import com.kylecorry.sol.science.astronomy.moon.MoonPhase
import com.kylecorry.sol.science.astronomy.moon.MoonTruePhase
import com.kylecorry.sol.science.astronomy.stars.CONSTELLATIONS
import com.kylecorry.sol.science.astronomy.stars.STAR_CATALOG
import com.kylecorry.sol.science.astronomy.stars.StarReading
import com.kylecorry.sol.science.astronomy.units.CelestialObservation
import com.kylecorry.sol.science.shared.Season
import com.kylecorry.sol.tests.assertDate
import com.kylecorry.sol.tests.assertDuration
import com.kylecorry.sol.tests.parametrized
import com.kylecorry.sol.time.Time.duration
import com.kylecorry.sol.units.Coordinate
import com.kylecorry.sol.units.CoordinateLongConverter
import com.kylecorry.sol.units.Distance
import com.kylecorry.sol.units.DistanceUnits
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertNull
import org.junit.jupiter.api.fail
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.converter.ConvertWith
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.MethodSource
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.stream.Stream
import kotlin.math.absoluteValue
import kotlin.math.min

class AstronomyTest {

    // TODO: Verify sun events other than actual time

    @ParameterizedTest
    @CsvSource(
        "2021-04-26T12:00:00Z, true",
        // Not full
        "2021-04-21T12:00:00Z, false",
        // Not close enough
        "2021-09-21T12:00:00Z, false"
    )
    fun isSuperMoonTrue(time: String, expected: Boolean) {
        val date = ZonedDateTime.parse(time)
        val actual = Astronomy.isSuperMoon(date)
        assertEquals(expected, actual)
    }

    @ParameterizedTest
    @CsvSource(
        "1992-04-12T00:00:00Z, 368409",
    )
    fun canGetMoonDistance(time: String, expected: Float) {
        val date = ZonedDateTime.parse(time)
        val position = Astronomy.getMoonPosition(date, Coordinate.zero)
        assertEquals(expected, position.distance!!.value, 1f)
    }

    @Test
    fun canGetSunAngularDiameter() {
        val position = Astronomy.getSunPosition(
            ZonedDateTime.parse("2015-02-15T00:00:00Z"),
            Coordinate(0.0, 0.0)
        )

        assertEquals(0.539790f, position.angularDiameter!!, 0.0001f)
    }

    @Test
    fun canGetSunDistance() {
        val date = ZonedDateTime.parse("2015-02-15T00:00:00Z")
        val position = Astronomy.getSunPosition(date, Coordinate.zero)

        assertEquals(147746742.89f, position.distance!!.value, 1000f)
    }

    @Test
    fun canGetMoonAngularDiameter() {
        val position = Astronomy.getMoonPosition(
            ZonedDateTime.parse("2015-02-15T00:00:00Z"),
            Coordinate.zero
        )

        assertEquals(0.528905f, position.angularDiameter!!, 0.0002f)
    }

    @ParameterizedTest
    @MethodSource("providePartialLunarEclipses")
    fun canGetNextPartialLunarEclipse(
        latitude: Double,
        longitude: Double,
        date: String,
        start: String?,
        maximum: String?,
        end: String?,
        magnitude: Float,
        obscuration: Float
    ) {
        verifyEclipse(
            EclipseType.PartialLunar,
            latitude,
            longitude,
            date,
            start,
            maximum,
            end,
            magnitude,
            obscuration
        )
    }

    @ParameterizedTest
    @MethodSource("provideTotalLunarEclipses")
    fun canGetNextTotalEclipse(
        latitude: Double,
        longitude: Double,
        date: String,
        start: String?,
        maximum: String?,
        end: String?,
        magnitude: Float,
        obscuration: Float
    ) {
        verifyEclipse(
            EclipseType.TotalLunar,
            latitude,
            longitude,
            date,
            start,
            maximum,
            end,
            magnitude,
            obscuration
        )
    }

    @ParameterizedTest
    @MethodSource("provideNextSolarEclipse")
    fun canGetNextSolarEclipse(
        latitude: Double,
        longitude: Double,
        date: String,
        start: String?,
        maximum: String?,
        end: String?,
        magnitude: Float,
        obscuration: Float
    ) {
        verifyEclipse(
            EclipseType.Solar,
            latitude,
            longitude,
            date,
            start,
            maximum,
            end,
            magnitude,
            obscuration
        )
    }

    @ParameterizedTest
    @CsvSource(
        // From the USNO
        "40.7128, -74.0060, 2020-09-12T12:00:00-04, 2020-09-12T06:34:00-04, 2020-09-12T12:52:00-04, 2020-09-12T19:09:00-04",
        "40.7128, -74.0060, 2020-09-22T12:00:00-04, 2020-09-22T06:44:00-04, 2020-09-22T12:49:00-04, 2020-09-22T18:52:00-04",
        "40.7128, -74.0060, 2020-03-21T12:00:00-04, 2020-03-21T06:57:00-04, 2020-03-21T13:03:00-04, 2020-03-21T19:10:00-04",
        "40.7128, -74.0060, 2020-12-21T12:00:00-05, 2020-12-21T07:17:00-05, 2020-12-21T11:54:00-05, 2020-12-21T16:32:00-05",
        "40.7128, -74.0060, 2020-06-21T12:00:00-04, 2020-06-21T05:25:00-04, 2020-06-21T12:58:00-04, 2020-06-21T20:31:00-04",
        "76.7667, -18.6667, 2020-06-04T12:00:00Z, , 2020-06-04T13:13:00Z,",
        "76.7667, -18.6667, 2020-11-01T12:00:00Z, , ,",
        "76.7667, -18.6667, 2020-10-30T12:00:00Z, 2020-10-30T12:41:00Z, 2020-10-30T12:58:00Z, 2020-10-30T13:14:00Z",
        "51.5, -0.13, 2020-10-29T12:00:00+01, 2020-10-29T07:49:00+01, 2020-10-29T12:44:00+01, 2020-10-29T17:38:00+01",
        "51.5, -0.13, 2020-10-30T12:00:00Z, 2020-10-30T06:51:00Z, 2020-10-30T11:44:00Z, 2020-10-30T16:36:00Z",
        "50.087778, 14.420556, 2022-12-27T12:00:00+01, 2022-12-27T08:01:00+01, 2022-12-27T12:03:00+01, 2022-12-27T16:06:00+01",
        "57.163, 65.549, 2023-04-25T12:00:00+05, 2023-04-25T05:05:00+05, 2023-04-25T12:36:00+05, 2023-04-25T20:08:00+05",
        "57.163, 65.549, 2023-04-26T12:00:00+05, 2023-04-26T05:03:00+05, 2023-04-26T12:36:00+05, 2023-04-26T20:10:00+05",
        "64.15, -21.94, 2024-12-21T12:00:00Z, 2024-12-21T11:23:00Z, 2024-12-21T13:26:00Z, 2024-12-21T15:30:00Z",
        "64.15, -21.94, 2024-03-20T12:00:00Z, 2024-03-20T07:27:00Z, 2024-03-20T13:35:00Z, 2024-03-20T19:45:00Z",
        // Sets in the last hour of the day
        "66.0, 0.0, 2027-06-30T12:00:00Z, , 2027-06-30T12:04:00Z, 2027-06-30T23:50:00Z",
    )
    fun getSunEventsActual(
        latitude: Double,
        longitude: Double,
        date: String,
        rise: String?,
        transit: String?,
        set: String?
    ) {
        val coordinate = Coordinate(latitude, longitude)
        val lookupDate = ZonedDateTime.parse(date)

        val sunEvents = Astronomy.getSunEvents(
            lookupDate,
            coordinate,
            SunTimesMode.Actual
        )

        if (rise != null) {
            assertDate(
                ZonedDateTime.parse(rise),
                sunEvents.rise,
                Duration.ofMinutes(1)
            )
        } else {
            assertNull(sunEvents.rise)
        }

        if (transit != null) {
            assertDate(
                ZonedDateTime.parse(transit),
                sunEvents.transit,
                Duration.ofMinutes(1)
            )
        } else {
            assertNull(sunEvents.transit)
        }

        if (set != null) {
            assertDate(
                ZonedDateTime.parse(set),
                sunEvents.set,
                Duration.ofMinutes(1)
            )
        } else {
            assertNull(sunEvents.set)
        }
    }

    @ParameterizedTest
    @CsvSource(
        "40.7128, -74.0060, 2020-09-13T09:08:00-04, 27.63",
        "40.7128, -74.0060, 2020-09-13T21:58:00-04, -30.863646",
        "40.7128, -74.0060, 2020-09-22T06:51:00-04, 0.9",
    )
    fun getSunAltitude(latitude: Double, longitude: Double, time: String, altitude: Float) {
        val coordinate = Coordinate(latitude, longitude)
        val datetime = ZonedDateTime.parse(time)

        val actual = Astronomy.getSunPosition(datetime, coordinate, true)

        assertEquals(altitude, actual.altitude, 0.05f)
    }

    @ParameterizedTest
    @CsvSource(
        "40.7128, -74.006, 2020-09-13T09:08:00-04, 111.0",
        "40.7128, -74.006, 2020-09-13T21:58:00-04, 307.0",
        "-21.48575, -55.54686, 2023-03-17T13:45:00-04, 302.18"
    )
    fun getSunAzimuth(latitude: Double, longitude: Double, date: String, expected: Float) {
        val coordinate = Coordinate(latitude, longitude)
        val datetime = ZonedDateTime.parse(date)
        val position = Astronomy.getSunPosition(datetime, coordinate)
        assertEquals(expected, position.azimuth.value, 0.5f)
    }

    @Test
    fun getNextSunset() {
        val ny = Coordinate(40.7128, -74.0060)
        val gl = Coordinate(76.7667, -18.6667)
        val ri = Coordinate(41.915, -71.671)
        parametrized(
            listOf(
                listOf(
                    LocalDateTime.of(2020, Month.SEPTEMBER, 13, 9, 0),
                    ny,
                    "America/New_York",
                    LocalDateTime.of(2020, Month.SEPTEMBER, 13, 19, 7)
                ),
                listOf(
                    LocalDateTime.of(2020, Month.SEPTEMBER, 13, 20, 0),
                    ny,
                    "America/New_York",
                    LocalDateTime.of(2020, Month.SEPTEMBER, 14, 19, 5)
                ),
                listOf(
                    LocalDateTime.of(2020, Month.JUNE, 4, 12, 0),
                    gl,
                    "America/Danmarkshavn",
                    null
                ),
                listOf(
                    LocalDateTime.of(2020, Month.AUGUST, 19, 12, 0),
                    gl,
                    "America/Danmarkshavn",
                    LocalDateTime.of(2020, Month.AUGUST, 20, 0, 56, 43)
                ),
                listOf(
                    LocalDateTime.of(2023, Month.AUGUST, 6, 12, 0),
                    ri,
                    "America/New_York",
                    LocalDateTime.of(2023, Month.AUGUST, 6, 19, 59)
                )
            )
        ) {
            val sunset = Astronomy.getNextSunset(
                ZonedDateTime.of(
                    it[0] as LocalDateTime,
                    ZoneId.of(it[2] as String)
                ), it[1] as Coordinate
            )
            val expected = if (it[3] == null) null else ZonedDateTime.of(
                it[3] as LocalDateTime,
                ZoneId.of(it[2] as String)
            )
            assertDate(expected, sunset, Duration.ofMinutes(1))
        }
    }

    @Test
    fun getNextSunrise() {
        val ny = Coordinate(40.7128, -74.0060)
        val gl = Coordinate(76.7667, -18.6667)
        parametrized(
            listOf(
                listOf(
                    LocalDateTime.of(2020, Month.SEPTEMBER, 13, 6, 0),
                    ny,
                    "America/New_York",
                    LocalDateTime.of(2020, Month.SEPTEMBER, 13, 6, 35)
                ),
                listOf(
                    LocalDateTime.of(2020, Month.SEPTEMBER, 13, 20, 0),
                    ny,
                    "America/New_York",
                    LocalDateTime.of(2020, Month.SEPTEMBER, 14, 6, 36)
                ),
                listOf(
                    LocalDateTime.of(2020, Month.JUNE, 4, 12, 0),
                    gl,
                    "America/Danmarkshavn",
                    null
                ),
                listOf(
                    LocalDateTime.of(2020, Month.AUGUST, 19, 12, 0),
                    gl,
                    "America/Danmarkshavn",
                    LocalDateTime.of(2020, Month.AUGUST, 20, 1, 41)
                )
            )
        ) {
            val sunrise = Astronomy.getNextSunrise(
                ZonedDateTime.of(
                    it[0] as LocalDateTime,
                    ZoneId.of(it[2] as String)
                ), it[1] as Coordinate
            )
            val expected = if (it[3] == null) null else ZonedDateTime.of(
                it[3] as LocalDateTime,
                ZoneId.of(it[2] as String)
            )
            assertDate(expected, sunrise, Duration.ofMinutes(1))
        }
    }

    @Test
    fun getMoonEvents() {
        val cases = listOf(
            // Swiss Ephemeris 2.10.3 places the missing events after midnight UTC.
            RiseSetTransitTestInput(
                LocalDate.of(2027, 1, 15),
                LocalTime.of(10, 48),
                LocalTime.of(17, 41),
                null,
                Coordinate(40.0, 0.0),
                "UTC"
            ),
            RiseSetTransitTestInput(
                LocalDate.of(2027, 1, 28),
                null,
                LocalTime.of(4, 50),
                LocalTime.of(10, 9),
                Coordinate(40.0, 0.0),
                "UTC"
            ),
            RiseSetTransitTestInput(
                LocalDate.of(2020, Month.SEPTEMBER, 12),
                LocalTime.of(0, 46),
                LocalTime.of(8, 34),
                LocalTime.of(16, 21)
            ),
            RiseSetTransitTestInput(
                LocalDate.of(2020, Month.SEPTEMBER, 11),
                null,
                LocalTime.of(7, 39),
                LocalTime.of(15, 27)
            ),
            RiseSetTransitTestInput(
                LocalDate.of(2020, Month.SEPTEMBER, 24),
                LocalTime.of(15, 1),
                LocalTime.of(19, 38),
                null
            ),
            RiseSetTransitTestInput(
                LocalDate.of(2020, Month.SEPTEMBER, 11),
                null,
                LocalTime.of(7, 53),
                null,
                Coordinate(76.7667, -18.6667),
                "America/Danmarkshavn"
            ),
            RiseSetTransitTestInput(
                LocalDate.of(2021, Month.FEBRUARY, 28),
                LocalTime.of(19, 29),
                LocalTime.of(1, 1),
                LocalTime.of(7, 35)
            ),
            // The moon is up all day, is highest in the last hour, and then is not highest the next day
            RiseSetTransitTestInput(
                LocalDate.of(2026, Month.DECEMBER, 23),
                null,
                LocalTime.of(23, 54),
                null,
                Coordinate(70.0, 0.0),
                "UTC"
            ),
            RiseSetTransitTestInput(
                LocalDate.of(2026, Month.DECEMBER, 24),
                null,
                null,
                null,
                Coordinate(70.0, 0.0),
                "UTC"
            )
        )

        for (case in cases) {
            val date = ZonedDateTime.of(
                case.date,
                LocalTime.of(10, 0),
                ZoneId.of(case.zone)
            )

            val expected = RiseSetTransitTimes(
                if (case.rise != null) date.withHour(case.rise.hour)
                    .withMinute(case.rise.minute) else null,
                if (case.transit != null) date.withHour(case.transit.hour)
                    .withMinute(case.transit.minute) else null,
                if (case.set != null) date.withHour(case.set.hour)
                    .withMinute(case.set.minute) else null
            )

            val actual = Astronomy.getMoonEvents(
                date,
                case.location
            )
            assertRst(expected, actual)
        }
    }

    @ParameterizedTest
    @CsvSource(
        "40.7128, -74.0060, 2020-09-13T09:08:00-04, 72.0",
        "40.7128, -74.0060, 2020-09-13T21:58:00-04, -28.0"
    )
    fun getMoonAltitude(latitude: Double, longitude: Double, time: String, altitude: Float) {
        val actual = Astronomy.getMoonPosition(
            ZonedDateTime.parse(time),
            Coordinate(latitude, longitude),
            true
        )
        assertEquals(altitude, actual.altitude, 0.8f)
    }

    @ParameterizedTest
    @CsvSource(
        "40.7128, -74.0060, 2020-09-13T09:08:00-04, 165.0",
        "40.7128, -74.0060, 2020-09-13T21:58:00-04, 360.0"
    )
    fun getMoonAzimuth(latitude: Double, longitude: Double, time: String, azimuth: Float) {
        val actual = Astronomy.getMoonPosition(
            ZonedDateTime.parse(time),
            Coordinate(latitude, longitude)
        )
        assertEquals(azimuth, actual.azimuth.value, 2f)
    }

    @ParameterizedTest
    @CsvSource(
        "40.7128, -74.0060, 2020-09-13T09:00:00-04, 2020-09-13T17:10:00-04",
        "40.7128, -74.0060, 2020-09-13T20:00:00-04, 2020-09-14T17:53:00-04",
        "76.7667, -18.6667, 2020-09-08T12:00:00-01, ",
        "40.0, 0.0, 2027-01-15T00:00Z, 2027-01-16T00:47Z",
    )
    fun getNextMoonset(latitude: Double, longitude: Double, time: String, moonset: String?) {
        val actual = Astronomy.getNextMoonset(
            ZonedDateTime.parse(time),
            Coordinate(latitude, longitude)
        )
        if (moonset != null) {
            assertDate(ZonedDateTime.parse(moonset), actual, Duration.ofMinutes(1))
        } else {
            assertNull(actual)
        }
    }

    @ParameterizedTest
    @CsvSource(
        "40.7128, -74.0060, 2020-09-13T00:00:00-04, 2020-09-13T01:45:00-04",
        "40.7128, -74.0060, 2020-09-13T02:00:00-04, 2020-09-14T02:51:00-04",
        "76.7667, -18.6667, 2020-09-08T12:00:00-01, ",
        "40.0, 0.0, 2027-01-28T00:00Z, 2027-01-29T00:29Z",
    )
    fun getNextMoonrise(latitude: Double, longitude: Double, time: String, moonrise: String?) {
        val actual = Astronomy.getNextMoonrise(
            ZonedDateTime.parse(time),
            Coordinate(latitude, longitude)
        )
        if (moonrise != null) {
            assertDate(ZonedDateTime.parse(moonrise), actual, Duration.ofMinutes(1))
        } else {
            assertNull(actual)
        }
    }

    @ParameterizedTest
    @CsvSource(
        "2020-03-02T14:58:00-05, FirstQuarter, 50.0, 100.0, 8.2",
        "2020-03-09T13:48:00-05, Full, 100.0, 184.1, 15.1",
        "2020-03-16T05:35:00-04, ThirdQuarter, 50.0, 265.8, 21.8",
        "2020-03-24T05:29:00-04, New, 0.0, 0.0, 0.0",
        "2020-03-29T12:00:00-04, WaxingCrescent, 23.0, 64.6, 5.3",
        "2020-03-05T12:00:00-05, WaxingGibbous, 79.0, 135.3, 11.1",
        "2020-03-13T12:00:00-04, WaningGibbous, 79.0, 231.6, 19.0",
        "2020-03-18T12:00:00-04, WaningCrescent, 28.0, 292.6, 24.0",
    )
    fun getMoonPhase(
        date: String,
        phase: MoonTruePhase,
        illumination: Float,
        angle: Float,
        ageDays: Float
    ) {
        val tolerance = 0.5f

        val actual = Astronomy.getMoonPhase(ZonedDateTime.parse(date))
        assertMoonPhases(
            MoonPhase(phase, illumination, angle, ageDays),
            actual,
            tolerance
        )
    }

    @ParameterizedTest
    @CsvSource(
        "40.7128, -74.0060, 2020-09-13T12:00:00-04, true",
        "40.7128, -74.0060, 2020-09-13T23:00:00-04, false"
    )
    fun isSunUp(latitude: Double, longitude: Double, time: String, isUp: Boolean) {
        val actual = Astronomy.isSunUp(
            ZonedDateTime.parse(time),
            Coordinate(latitude, longitude)
        )

        assertEquals(isUp, actual)
    }

    @ParameterizedTest
    @CsvSource(
        "40.7128, -74.0060, 2020-09-13T09:08:00-04, true",
        "40.7128, -74.0060, 2020-09-13T21:58:00-04, false"
    )
    fun isMoonUp(latitude: Double, longitude: Double, time: String, isUp: Boolean) {
        val actual = Astronomy.isMoonUp(
            ZonedDateTime.parse(time),
            Coordinate(latitude, longitude)
        )

        assertEquals(isUp, actual)
    }

    // Test data from Stellarium
    @ParameterizedTest
    @CsvSource(
        "1, 2025-07-21T03:00:00-04, 18.989444, -33.458333, , 0.62",
        "2, 2025-07-21T03:00:00-04, 64.500528, 3.46775, -3.92, 1.09",
        "4, 2025-07-21T03:00:00-04, 335.791861, -40.415833, 1.56, 2.06",
        "5, 2025-07-21T03:00:00-04, 47.614472, -8.95975, -1.74, 6.10",
        "6, 2025-07-21T03:00:00-04, 140.054722, 38.865, 0.89, 9.07",
        "7, 2025-07-21T03:00:00-04, 77.407861, 16.33375, 5.78, 20.03",
        "8, 2025-07-21T03:00:00-04, 139.64175, 39.828778, 7.85, 29.42",
    )
    fun getPlanetPosition(
        planet: Int,
        time: String,
        azimuth: Float,
        altitude: Float,
        visualMagnitude: Float?,
        distance: Float,
    ) {
        val actual = Astronomy.getPlanetPosition(
            Planet.entries.first { it.order == planet },
            ZonedDateTime.parse(time),
            Coordinate(41.97640, -71.65340),
            withRefraction = true,
            withParallax = true
        )

        assertEquals(azimuth, actual.azimuth.value, 0.5f)
        assertEquals(altitude, actual.altitude, 0.4f)
        // TODO: The visual magnitudes in the celestial calculation book do not line up with the ones reported by Stellarium
        if (visualMagnitude != null) {
            assertEquals(visualMagnitude, actual.visualMagnitude!!, 0.75f)
        }
        assertEquals(distance, actual.distance!!.value / 149597871, 0.01f)
    }

    // Swiss Ephemeris 2.10.3, geometric horizon during retrograde motion.
    @Test
    fun retrogradeJupiter() {
        val date = ZonedDateTime.parse("2027-02-01T00:00Z")
        val events = Astronomy.getPlanetEvents(Planet.Jupiter, date, Coordinate(40.0, 0.0))
        assertDate(date.plusMinutes(60), events.transit, Duration.ofMinutes(5))
        assertDate(date.plusMinutes(470), events.set, Duration.ofMinutes(5))
        assertDate(date.plusMinutes(1086), events.rise, Duration.ofMinutes(5))
    }

    @ParameterizedTest
    @CsvSource(
        "40.7128, -74.0060, 2023-01-04T00:00:00-05, Quadrantids, 2023-01-04T05:00:00-05",
        "40.7128, -74.0060, 2023-04-22T00:00:00-04, Lyrids, 2023-04-22T05:00:00-04",
        "40.7128, -74.0060, 2023-05-06T00:00:00-04, EtaAquariids, 2023-05-06T04:00:00-04",
        "40.7128, -74.0060, 2023-07-31T00:00:00-04, DeltaAquariids, 2023-07-31T03:00:00-04",
        "40.7128, -74.0060, 2023-08-13T00:00:00-04, Perseids, 2023-08-13T04:00:00-04",
        "40.7128, -74.0060, 2023-10-21T00:00:00-04, Orionids, 2023-10-21T05:00:00-04",
        "40.7128, -74.0060, 2023-11-18T00:00:00-05, Leonids, 2023-11-18T06:00:00-05",
        "40.7128, -74.0060, 2023-12-14T00:00:00-05, Geminids, 2023-12-14T01:00:00-05",
        "40.7128, -74.0060, 2023-12-22T00:00:00-05, Ursids, 2023-12-22T05:00:00-05",
        "40.7128, -74.0060, 2023-01-01T00:00:00-05, , ",
        // Continuous astronomical twilight during the Delta Aquariids.
        "58.0, 0.0, 2024-07-30T00:00Z, , ",
    )
    fun getMeteorShower(
        latitude: Double,
        longitude: Double,
        time: String,
        shower: MeteorShower?,
        peak: String?
    ) {
        val actual = Astronomy.getMeteorShower(
            Coordinate(latitude, longitude),
            ZonedDateTime.parse(time)
        )

        assertEquals(shower, actual?.shower)
        if (peak != null) {
            assertDate(ZonedDateTime.parse(peak), actual?.peak, Duration.ofHours(1))
        } else {
            assertNull(actual)
        }
    }

    @ParameterizedTest
    @CsvSource(
        // No shower
        "40.7128, -74.0060, 2023-06-01T00:00:00-05, , ,",
        // Quadrantids
        "40.7128, -74.0060, 2023-01-04T05:00:00-05, Quadrantids, ,",
        // 10 days before (still active)
        "40.7128, -74.0060, 2022-12-26T05:00:00-05, Ursids, Quadrantids,",
        // 11 days before (not active)
        "40.7128, -74.0060, 2022-12-25T05:00:00-05, Ursids,",
        // 10 days after (still active)
        "40.7128, -74.0060, 2023-01-14T05:00:00-05, Quadrantids,",
        // 11 days after (not active)
        "40.7128, -74.0060, 2023-01-15T05:00:00-05, ,",
        // Lyrids
        "40.7128, -74.0060, 2023-04-22T05:00:00-04, Lyrids, EtaAquariids",
        // Eta Aquariids
        "40.7128, -74.0060, 2023-05-06T04:00:00-04, EtaAquariids,",
        // Delta Aquariids
        "40.7128, -74.0060, 2023-07-31T03:00:00-04, DeltaAquariids, Perseids",
        // Perseids
        "40.7128, -74.0060, 2023-08-13T04:00:00-04, Perseids,",
        // Orionids
        "40.7128, -74.0060, 2023-10-21T05:00:00-04, Orionids,",
        // Leonids
        "40.7128, -74.0060, 2023-11-18T06:00:00-05, Leonids,",
        // Geminids
        "40.7128, -74.0060, 2023-12-14T01:00:00-05, Geminids,",
        // Ursids
        "40.7128, -74.0060, 2023-12-22T05:00:00-05, Geminids, Ursids"
    )
    fun getActiveMeteorShowers(
        latitude: Double,
        longitude: Double,
        time: String,
        shower1: MeteorShower?,
        shower2: MeteorShower?
    ) {
        val actual = Astronomy.getActiveMeteorShowers(Coordinate(latitude, longitude), ZonedDateTime.parse(time))
        val expected = listOfNotNull(shower1, shower2)
        println(actual)
        assertEquals(expected.size, actual.size)
        for (i in expected.indices) {
            assertEquals(expected[i], actual[i].shower)
        }
    }

    @ParameterizedTest
    @CsvSource(
        // Northern
        "40.7128, -74.0060, 2021-01-01T23:59:00-05, Winter",
        "40.7128, -74.0060, 2021-03-19T23:59:00-04, Winter",
        "40.7128, -74.0060, 2021-03-20T23:59:00-04, Spring",
        "40.7128, -74.0060, 2021-06-19T23:59:00-04, Spring",
        "40.7128, -74.0060, 2021-06-20T23:59:00-04, Summer",
        "40.7128, -74.0060, 2021-09-21T23:59:00-04, Summer",
        "40.7128, -74.0060, 2021-09-22T23:59:00-04, Fall",
        "40.7128, -74.0060, 2021-12-20T23:59:00-05, Fall",
        "40.7128, -74.0060, 2021-12-21T23:59:00-05, Winter",
        "40.7128, -74.0060, 2021-12-31T23:59:00-05, Winter",
        // Southern
        "-40.7128, -74.0060, 2021-01-01T23:59:00-05, Summer",
        "-40.7128, -74.0060, 2021-03-19T23:59:00-04, Summer",
        "-40.7128, -74.0060, 2021-03-20T23:59:00-04, Fall",
        "-40.7128, -74.0060, 2021-06-19T23:59:00-04, Fall",
        "-40.7128, -74.0060, 2021-06-20T23:59:00-04, Winter",
        "-40.7128, -74.0060, 2021-09-21T23:59:00-04, Winter",
        "-40.7128, -74.0060, 2021-09-22T23:59:00-04, Spring",
        "-40.7128, -74.0060, 2021-12-20T23:59:00-05, Spring",
        "-40.7128, -74.0060, 2021-12-21T23:59:00-05, Summer",
        "-40.7128, -74.0060, 2021-12-31T23:59:00-05, Summer",
    )
    fun getAstronomicalSeason(latitude: Double, longitude: Double, time: String, season: Season) {
        val actual = Astronomy.getSeason(
            Coordinate(latitude, longitude),
            ZonedDateTime.parse(time)
        )

        assertEquals(season, actual)
    }

    @Test
    fun defaultGetSunEvents() {
        val expected = RiseSetTransitTestInput(
            LocalDate.of(2020, Month.SEPTEMBER, 12),
            LocalTime.of(6, 34),
            LocalTime.of(12, 52),
            LocalTime.of(19, 9)
        )

        val date = ZonedDateTime.of(
            expected.date,
            LocalTime.of(12, 0),
            ZoneId.of(expected.zone)
        )

        val e = RiseSetTransitTimes(
            if (expected.rise != null) date.withHour(expected.rise.hour)
                .withMinute(expected.rise.minute) else null,
            if (expected.transit != null) date.withHour(expected.transit.hour)
                .withMinute(expected.transit.minute) else null,
            if (expected.set != null) date.withHour(expected.set.hour)
                .withMinute(expected.set.minute) else null
        )

        val actual = Astronomy.getSunEvents(date, expected.location)
        assertRst(e, actual)
    }

    @ParameterizedTest
    @MethodSource("provideDayLengths")
    fun getDaylightLength(
        date: ZonedDateTime,
        @ConvertWith(CoordinateLongConverter::class) location: Coordinate,
        expected: Duration,
        mode: SunTimesMode
    ) {
        val length = Astronomy.getDaylightLength(date, location, mode)
        if (expected == Duration.ZERO || expected == Duration.ofDays(1)) {
            assertEquals(expected, length)
        } else {
            assertDuration(expected, length, Duration.ofMinutes(1))
        }
    }

    @ParameterizedTest
    @CsvSource(
        "40.7128, -74.0060, 2020-09-12T12:00:00-04, 2020-09-12T06:34:00-04, 2020-09-12T19:09:00-04",
        // Sun is set, and it is too early, use previous day
        "40.7128, -74.0060, 2020-09-12T00:00:00-04, 2020-09-11T06:33:00-04, 2020-09-11T19:11:00-04",
        // Sun is set, and it is not too early, use current day
        "40.7128, -74.0060, 2020-09-12T02:00:00-04, 2020-09-12T06:34:00-04, 2020-09-12T19:09:00-04",
        // Sun is set, and it is not too late, use current day
        "40.7128, -74.0060, 2020-09-12T20:00:00-04, 2020-09-12T06:34:00-04, 2020-09-12T19:09:00-04",
        // Sun is up and does not set
        "76.7667, -18.6667, 2020-06-04T12:00:00Z, 2020-06-04T00:00:00Z, 2020-06-04T23:59:59Z",
        // Sun never rises
        "76.7667, -18.6667, 2020-11-01T12:00:00Z, ,",
        "40.71, -74.0, 2020-09-12T06:35-04, 2020-09-12T06:34-04, 2020-09-12T19:09-04",
        "40.71, -74.0, 2020-09-12T19:06-04, 2020-09-12T06:34-04, 2020-09-12T19:09-04",
    )
    fun getSunAboveHorizonTimes(
        latitude: Double,
        longitude: Double,
        timeString: String,
        expectedStartString: String?,
        expectedEndString: String?
    ) {
        val location = Coordinate(latitude, longitude)
        val time = ZonedDateTime.parse(timeString)
        val expectedStart = expectedStartString?.let { ZonedDateTime.parse(it) }
        val expectedEnd = expectedEndString?.let { ZonedDateTime.parse(it) }
        val times = Astronomy.getSunAboveHorizonTimes(location, time)
        assertDate(expectedStart, times?.start, Duration.ofMinutes(1))
        assertDate(expectedEnd, times?.end, Duration.ofMinutes(1))
    }

    @ParameterizedTest
    @CsvSource(
        "40.7128, -74.0060, 2020-09-12T12:00:00-04, 2020-09-12T00:46:00-04, 2020-09-12T16:21:00-04",
        // Moon is set, and it is too early, use previous day
        "40.7128, -74.0060, 2020-09-11T17:00:00-04, 2020-09-10T23:55:00-04, 2020-09-11T15:27:00-04",
        // Moon is set, and it is not too early, use current day
        "40.7128, -74.0060, 2020-09-12T00:00:00-04, 2020-09-12T00:46:00-04, 2020-09-12T16:21:00-04",
        // Moon is set, and it is not too late, use current day
        "40.7128, -74.0060, 2020-09-12T17:00:00-04, 2020-09-12T00:46:00-04, 2020-09-12T16:21:00-04",
        // Moon is up and does not set
        "76.7667, -18.6667, 2020-09-11T00:00:00Z, 2020-09-11T00:00:00Z, 2020-09-11T23:59:59Z",
        // Moon never rises
        "76.7667, -18.6667, 2020-09-24T12:00:00Z, ,",
    )
    fun getMoonAboveHorizonTimes(
        latitude: Double,
        longitude: Double,
        timeString: String,
        expectedStartString: String?,
        expectedEndString: String?
    ) {
        val location = Coordinate(latitude, longitude)
        val time = ZonedDateTime.parse(timeString)
        val expectedStart = expectedStartString?.let { ZonedDateTime.parse(it) }
        val expectedEnd = expectedEndString?.let { ZonedDateTime.parse(it) }
        val times = Astronomy.getMoonAboveHorizonTimes(location, time)
        assertDate(expectedStart, times?.start, Duration.ofMinutes(1))
        assertDate(expectedEnd, times?.end, Duration.ofMinutes(1))
    }

    @ParameterizedTest
    @CsvSource(
        "0, 0, 2020-09-13T12:00:00Z, -3.2",
        "42, -72, 2024-10-25T00:00:00Z, 113.4",
        "-60, 180, 2024-10-25T00:00:00Z, -42.9",
    )
    fun getMoonZenithAngleOfBrightLimb(
        latitude: Double,
        longitude: Double,
        time: String,
        expected: Float
    ) {
        val actual = Astronomy.getMoonZenithAngleOfBrightLimb(
            ZonedDateTime.parse(time),
            Coordinate(latitude, longitude)
        )
        assertEquals(expected, actual, 0.1f)
    }

    @ParameterizedTest
    @CsvSource(
        "2020-09-13T12:00:00Z, 103.8",
        "2024-10-25T00:00:00Z, 106.5",
        "2026-01-01T00:00:00Z, -92.6",
    )
    fun getMoonPositionAngleOfBrightLimb(time: String, expected: Float) {
        val actual = Astronomy.getMoonPositionAngleOfBrightLimb(ZonedDateTime.parse(time))

        assertEquals(expected, actual, 0.1f)
    }

    @ParameterizedTest
    @CsvSource(
        "0, 0, 2020-09-13T12:00:00Z, 107.0",
        "42, -72, 2024-10-25T00:00:00Z, -6.9",
        "-60, 180, 2024-10-25T00:00:00Z, 149.4",
    )
    fun getMoonParallacticAngle(
        latitude: Double,
        longitude: Double,
        time: String,
        expected: Float
    ) {
        val actual = Astronomy.getMoonParallacticAngle(
            ZonedDateTime.parse(time),
            Coordinate(latitude, longitude)
        )
        assertEquals(expected, actual, 0.1f)
    }

    @ParameterizedTest
    @CsvSource(
        // The directions are opposite the sun from JPL Horizons
        "2031-10-30T07:45:39Z, 251.38882, 39.23623, 1.3766, 2.4409",
        "2035-08-19T01:10:35Z, 124.23495, 15.72751, 1.3636, 2.4327",
        "2026-08-28T04:12:34Z, 169.23315, 37.85861, 1.3781, 2.4408"
    )
    fun getLunarEclipseShadowPosition(
        timeString: String,
        expectedShadowAzimuth: Float,
        expectedShadowAltitude: Float,
        expectedUmbraDiameter: Float,
        expectedPenumbraDiameter: Float
    ) {
        val location = Coordinate(41.8240, -71.4128)
        val time = ZonedDateTime.parse(timeString)
        val shadow = Astronomy.getLunarEclipseShadow(time, location)

        assertEquals(expectedShadowAzimuth, shadow.umbra.azimuth.value, 0.001f)
        assertEquals(expectedShadowAltitude, shadow.umbra.altitude, 0.001f)
        assertEquals(expectedShadowAzimuth, shadow.penumbra.azimuth.value, 0.001f)
        assertEquals(expectedShadowAltitude, shadow.penumbra.altitude, 0.001f)
        // The diameters are from NASA's shadow formulas, using the sun and moon from JPL Horizons:
        // https://eclipse.gsfc.nasa.gov/LEcat5/shadow.html
        assertEquals(expectedUmbraDiameter, checkNotNull(shadow.umbra.angularDiameter), 0.0015f)
        assertEquals(
            expectedPenumbraDiameter,
            checkNotNull(shadow.penumbra.angularDiameter),
            0.0015f
        )
    }

    @ParameterizedTest
    @CsvSource(
        // JPL Horizons, by subtracting the observer's position from the shadow's and adding the moon's refraction
        "2031-10-30T07:45:39Z, 251.39266, 38.51502, 1.4028, 2.4874",
        "2035-08-19T01:10:35Z, 124.23226, 14.89576, 1.3492, 2.4069",
        "2026-08-28T04:12:34Z, 169.23234, 37.13710, 1.3821, 2.4479"
    )
    fun getLunarEclipseShadowPositionWithRefractionAndParallax(
        timeString: String,
        expectedShadowAzimuth: Float,
        expectedShadowAltitude: Float,
        expectedUmbraDiameter: Float,
        expectedPenumbraDiameter: Float
    ) {
        val location = Coordinate(41.8240, -71.4128)
        val time = ZonedDateTime.parse(timeString)
        val shadow = Astronomy.getLunarEclipseShadow(
            time,
            location,
            withRefraction = true,
            withParallax = true
        )

        assertEquals(expectedShadowAzimuth, shadow.umbra.azimuth.value, 0.001f)
        assertEquals(expectedShadowAltitude, shadow.umbra.altitude, 0.003f)
        assertEquals(expectedShadowAzimuth, shadow.penumbra.azimuth.value, 0.001f)
        assertEquals(expectedShadowAltitude, shadow.penumbra.altitude, 0.003f)
        // The diameters are from NASA's shadow formulas, using the sun and moon from JPL Horizons:
        // https://eclipse.gsfc.nasa.gov/LEcat5/shadow.html
        assertEquals(expectedUmbraDiameter, checkNotNull(shadow.umbra.angularDiameter), 0.0015f)
        assertEquals(
            expectedPenumbraDiameter,
            checkNotNull(shadow.penumbra.angularDiameter),
            0.0015f
        )
    }

    @Test
    fun refractionDoesNotMoveTheLunarEclipseShadowAcrossTheMoon() {
        val time = ZonedDateTime.parse("2025-03-14T06:58:42Z")
        val location = Coordinate(0.0, -14.0)

        val offsets = listOf(false, true).map { withRefraction ->
            val moon = Astronomy.getMoonPosition(time, location, withRefraction, withParallax = true)
            val shadow = Astronomy.getLunarEclipseShadow(time, location, withRefraction, withParallax = true)
            assertEquals(1f, moon.altitude, 1f)
            shadow.umbra.altitude - moon.altitude
        }

        assertEquals(offsets[0], offsets[1], 0.0001f)
    }

//    @Test
//    fun solarEclipsePerformance() {
//        val start = ZonedDateTime.of(2020, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC)
//        performanceTest(1000) {
//            Astronomy.getNextEclipse(start, Coordinate(0.0, 0.0), EclipseType.Solar, Duration.ofDays(365))
//        }
//    }

//    @Test
//    fun lunarEclipsePerformance() {
//        val start = ZonedDateTime.of(2020, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC)
//        performanceTest(1000) {
//            Astronomy.getNextEclipse(start, Coordinate(0.0, 0.0), EclipseType.PartialLunar, Duration.ofDays(365))
//        }
//    }

    @ParameterizedTest
    @CsvSource(
        "Sirius, 40.59117, -74.11905, 2024-11-30T23:00:00-05, 134.0935, 19.0154",
        "Betelgeuse, 40.59117, -74.11905, 2024-11-30T23:00:00-05, 129.6620, 45.8404",
        "Rigel, 40.59117, -74.11905, 2024-11-30T23:00:00-05, 151.6243, 37.0076",
    )
    fun canGetStarPosition(
        name: String,
        latitude: Double,
        longitude: Double,
        time: String,
        azimuth: Float,
        altitude: Float
    ) {
        val star = STAR_CATALOG.find { it.name == name } ?: fail("Star not found")
        val actual = Astronomy.getStarPosition(
            star,
            ZonedDateTime.parse(time),
            Coordinate(latitude, longitude),
            true
        )
        assertEquals(azimuth, actual.azimuth.value, 0.01f)
        assertEquals(altitude, actual.altitude, 0.01f)
    }

    @ParameterizedTest
    @CsvSource(
        "68.06, 1316.4",
        "67.92, 1324.8"
    )
    fun canGetZenithDistance(altitude: Float, expected: Float) {
        val actual = Astronomy.getZenithDistance(altitude).convertTo(DistanceUnits.NauticalMiles).value
        assertEquals(expected, actual, 0.1f)
    }

    @ParameterizedTest
    @CsvSource(
        "0, false",
        "1, false",
        "2, true",
        "3, true",
        "4, true",
        "5, true",
        "8, true",
        "16, true"
    )
    fun canGetLocationFromStarsAltitudeOnly(numberOfStars: Int, hasFix: Boolean) {
        val location = Coordinate(42.0, -72.0)
        val time = ZonedDateTime.of(2024, 12, 3, 0, 0, 0, 0, ZoneId.of("America/New_York"))
        val stars = STAR_CATALOG.asSequence().filter { it.magnitude < 2.5 }.map { star ->
            val altitude = Astronomy.getStarPosition(star, time, location, true).altitude
            val distance = Astronomy.getZenithDistance(altitude)
            star to distance
        }.sortedBy { it.second.value }
            .map { it.first }
            .take(numberOfStars).toList()

        val readings = stars.map {
            val position = Astronomy.getStarPosition(it, time, location, true)
            StarReading(it, position.altitude, null, time)
        }

        val actual = Astronomy.getLocationFromStars(readings, Coordinate(40.0, -70.0))

        if (hasFix) {
            assertNotNull(actual)
            assertEquals(0f, actual!!.distanceTo(location), Distance.meters(20f).value)
        } else {
            assertNull(actual)
        }
    }

    @ParameterizedTest
    @CsvSource(
        "0, false",
        "1, false",
        "2, true",
        "3, true",
        "4, true",
        "5, true",
        "8, true",
        "16, true"
    )
    fun canGetLocationFromStarsAltitudeAndAzimuth(numberOfStars: Int, hasFix: Boolean) {
        val location = Coordinate(42.0, -72.0)
        val time = ZonedDateTime.of(2024, 12, 3, 0, 0, 0, 0, ZoneId.of("America/New_York"))
        val altitudeBias = if (numberOfStars > 2) 1f else 0f
        val azimuthBias = if (numberOfStars > 2) 3f else 0f
        val stars = STAR_CATALOG.asSequence().filter { it.magnitude < 2.5 }.map { star ->
            val altitude = Astronomy.getStarPosition(star, time, location, true).altitude
            val distance = Astronomy.getZenithDistance(altitude)
            star to distance
        }.sortedBy { it.second.value }
            .map { it.first }
            .take(numberOfStars).toList()

        val readings = stars.map {
            val position = Astronomy.getStarPosition(it, time, location, true)
            val altitude = position.altitude + altitudeBias
            val azimuth = position.azimuth.value + azimuthBias
            StarReading(it, altitude, azimuth, time)
        }

        val actual = Astronomy.getLocationFromStars(readings)

        if (hasFix) {
            assertNotNull(actual)
            assertEquals(0f, actual!!.distanceTo(location), Distance.meters(10f).value)
        } else {
            assertNull(actual)
        }
    }

    @Test
    fun plateSolve() {
        val time = ZonedDateTime.of(2024, 12, 1, 0, 0, 0, 0, ZoneId.of("UTC"))
        val location = Coordinate(42.0, -72.0)
        val actualStars = CONSTELLATIONS.first { it.name == "Orion" }.starEdges.flatMap { listOf(it.first, it.second) }.distinct()
        val readings = actualStars.map {
            val position = Astronomy.getStarPosition(it, time, location, true)
            CelestialObservation(position.azimuth, position.altitude)
        }

        val stars = Astronomy.plateSolve(readings, time).map { it.star }

        // Verify that the solver found the correct stars
        // TODO: This isn't doing a good job when there are more stars in the catalog
//        assertEquals(actualStars.size, stars.size)
        assertTrue(actualStars.containsAll(stars))
    }

    private fun assertMoonPhases(expected: MoonPhase, actual: MoonPhase, tolerance: Float) {
        assertEquals(expected.phase, actual.phase)
        assertEquals(expected.illumination, actual.illumination, tolerance)
        val angleDifference = (expected.phaseAngle - actual.phaseAngle).absoluteValue
        val circularAngleDifference = min(angleDifference, 360f - angleDifference)
        val oneDayInDegrees = 360f / Moon.SYNODIC_MONTH_DAYS.toFloat()
        assertEquals(0f, circularAngleDifference, oneDayInDegrees)
        val ageDifference = (expected.lunarAge - actual.lunarAge).absoluteValue
        val circularAgeDifference = min(
            ageDifference,
            Moon.SYNODIC_MONTH_DAYS.toFloat() - ageDifference
        )
        assertEquals(0f, circularAgeDifference, 0.05f)
    }

    private fun assertRst(
        expected: RiseSetTransitTimes,
        actual: RiseSetTransitTimes,
        maxDifference: Duration = Duration.ofMinutes(1)
    ) {
        assertDate(expected.rise, actual.rise, maxDifference)
        assertDate(expected.transit, actual.transit, maxDifference)
        assertDate(expected.set, actual.set, maxDifference)
    }

    @Test
    fun solarEclipsePeaksAtSunriseWhenTheSunIsDownAtTheClosestApproach() {
        val actual = checkNotNull(
            Astronomy.getNextEclipse(ZonedDateTime.parse("2024-04-09T00:00:00Z"), Coordinate(42.0, -70.0), EclipseType.Solar)
        )
        // JPL Horizons, topocentric and airless, when the sun's center is at -0.575 degrees
        val sunrise = ZonedDateTime.parse("2025-03-29T10:28:44Z")
        val end = ZonedDateTime.parse("2025-03-29T11:07:11Z")
        assertDate(sunrise, actual.start.atZone(sunrise.zone), Duration.ofSeconds(30))
        assertDate(sunrise, actual.maximum.atZone(sunrise.zone), Duration.ofSeconds(30))
        assertDate(end, actual.end.atZone(end.zone), Duration.ofMinutes(1))
        // The eclipse is ending quickly at sunrise, so this is sensitive to the time
        assertEquals(0.679f, actual.magnitude, 0.01f)
        assertEquals(0.605f, actual.obscuration, 0.01f)
    }

    data class RiseSetTransitTestInput(
        val date: LocalDate,
        val rise: LocalTime?,
        val transit: LocalTime?,
        val set: LocalTime?,
        val location: Coordinate = Coordinate(40.7128, -74.0060),
        val zone: String = "America/New_York"
    )

    private fun verifyEclipse(
        type: EclipseType,
        latitude: Double,
        longitude: Double,
        date: String,
        start: String?,
        maximum: String?,
        end: String?,
        magnitude: Float,
        obscuration: Float
    ) {
        val datetime = ZonedDateTime.parse(date)
        val location = Coordinate(latitude, longitude)

        val actual = Astronomy.getNextEclipse(datetime, location, type)

        if (start == null || end == null) {
            assertNull(actual)
            return
        }

        assertNotNull(actual)

        val timeTolerance = if (type == EclipseType.Solar) Duration.ofSeconds(30) else Duration.ofMinutes(2)
        val obscurationTolerance = if (type == EclipseType.Solar) 0.003f else 0.005f
        val zone = ZonedDateTime.parse(start).zone

        assertDate(
            ZonedDateTime.parse(start),
            actual!!.start.atZone(zone),
            timeTolerance
        )

        assertDate(
            ZonedDateTime.parse(maximum),
            actual.maximum.atZone(zone),
            timeTolerance
        )

        assertDate(
            ZonedDateTime.parse(end),
            actual.end.atZone(zone),
            timeTolerance
        )

        assertEquals(magnitude, actual.magnitude, 0.005f)
        assertEquals(obscuration, actual.obscuration, obscurationTolerance)
    }

    @ParameterizedTest
    @CsvSource(
        // Dark, moonless night
        "2026-08-13T05:00:00Z, 6.5",
        // Full moon, 37 degrees up
        "2026-08-28T04:00:00Z, 4.15",
        // Twilight, sun 9 degrees below the horizon
        "2026-08-13T00:40:00Z, 4.02",
        // Twilight, sun less than 3 degrees below the horizon
        "2026-08-13T00:00:00Z, 1.55",
        // Daytime
        "2026-08-13T16:00:00Z, -3.98",
    )
    fun getLimitingMagnitude(time: String, expected: Float) {
        val actual = Astronomy.getLimitingMagnitude(Coordinate(42.36, -71.06), ZonedDateTime.parse(time))
        assertEquals(expected, actual, 0.01f)
    }

    @Test
    fun getLimitingMagnitudeWithLightPollution() {
        val actual = Astronomy.getLimitingMagnitude(
            Coordinate(42.36, -71.06),
            ZonedDateTime.parse("2026-08-13T05:00:00Z"),
            39f
        )
        assertEquals(4.14f, actual, 0.01f)
    }

    @ParameterizedTest
    @CsvSource(
        "90, 6.5",
        "30, 6.11",
        "0, -Infinity",
        "-5, -Infinity",
    )
    fun adjustLimitingMagnitude(altitude: Float, expected: Float) {
        assertEquals(expected, Astronomy.adjustLimitingMagnitude(6.5f, altitude), 0.01f)
    }

    @ParameterizedTest
    @CsvSource(
        // Dark, moonless night, radiant 62 degrees up
        "2026-08-13T08:00:00Z, 0, 86.82",
        // Full moon, radiant 38 degrees up
        "2026-08-28T04:00:00Z, 0, 9.75",
        // Light pollution, radiant 62 degrees up
        "2026-08-13T08:00:00Z, 39, 13.72",
    )
    fun getMeteorShowerRate(time: String, lightPollutionRatio: Float, expected: Float) {
        val actual = Astronomy.getMeteorShowerRate(
            MeteorShower.Perseids,
            Coordinate(42.36, -71.06),
            ZonedDateTime.parse(time),
            lightPollutionRatio
        )
        assertEquals(expected, actual, 0.01f)
    }

    @Test
    fun getBestMeteorShowerViewing() {
        val location = Coordinate(37.422, -122.084)
        val date = ZonedDateTime.parse("2027-08-11T12:00:00-04:00")
        // The peak is after sunrise
        val peak = requireNotNull(Astronomy.getMeteorShower(location, date))

        val best = Astronomy.getBestMeteorShowerViewing(peak, location)

        val rates = generateSequence(peak.start) { it.plusMinutes(5) }.takeWhile { it <= peak.end }
            .map { Astronomy.getMeteorShowerRate(peak.shower, location, it) }
        assertTrue(best.time in peak.start..peak.end)
        assertTrue(Astronomy.getSunPosition(best.time, location).altitude < 0)
        assertEquals(Astronomy.getMeteorShowerRate(peak.shower, location, best.time), best.rate)
        assertEquals(rates.max(), best.rate, 0.5f)
    }

    @Test
    fun getMeteorShowerRateWhenRadiantIsBelowTheHorizon() {
        val actual = Astronomy.getMeteorShowerRate(
            MeteorShower.Perseids,
            Coordinate(-54.8, -68.3),
            ZonedDateTime.parse("2026-08-13T08:00:00Z")
        )
        assertEquals(0f, actual)
    }

    companion object {
        @JvmStatic
        fun provideTotalLunarEclipses(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(
                    42.0,
                    -70.0,
                    "2021-08-29T00:00:00Z",
                    "2022-05-16T03:29:00Z",
                    "2022-05-16T04:11:00Z",
                    "2022-05-16T04:53:00Z",
                    1.414f,
                    1f
                )
            )
        }

        @JvmStatic
        fun providePartialLunarEclipses(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(
                    42.0,
                    -70.0,
                    "2021-08-29T00:00:00Z",
                    "2021-11-19T07:18:41Z",
                    "2021-11-19T09:02:53Z",
                    "2021-11-19T10:47:04Z",
                    0.974f,
                    0.991f
                ),
                Arguments.of(
                    42.0,
                    -70.0,
                    "2021-12-01T10:47:00Z",
                    "2022-05-16T02:28:00Z",
                    "2022-05-16T04:11:00Z",
                    "2022-05-16T05:54:00Z",
                    1.413f,
                    1f
                ),
                Arguments.of(
                    42.0,
                    -70.0,
                    "2023-01-01T00:00:00Z",
                    "2024-09-18T02:13:00Z",
                    "2024-09-18T02:44:00Z",
                    "2024-09-18T03:15:00Z",
                    0.078f,
                    0.035f
                ),
                Arguments.of(
                    42.0,
                    -70.0,
                    "2024-09-19T00:00:00Z",
                    "2025-03-14T05:09:33Z",
                    "2025-03-14T06:58:42Z",
                    "2025-03-14T08:47:48Z",
                    1.178f,
                    1f
                ),
                Arguments.of(
                    42.0,
                    70.0,
                    "2021-12-01T10:47:00Z",
                    "2022-11-08T12:02:00Z",
                    "2022-11-08T12:02:00Z",
                    "2022-11-08T12:49:00Z",
                    1.359f,
                    1f
                ),

                // At start
                Arguments.of(
                    42.0,
                    -70.0,
                    "2021-11-19T07:18:00Z",
                    "2021-11-19T07:18:41Z",
                    "2021-11-19T09:02:53Z",
                    "2021-11-19T10:47:04Z",
                    0.974f,
                    0.991f
                ),

                // At middle
                Arguments.of(
                    42.0,
                    -70.0,
                    "2021-11-19T09:03:00Z",
                    "2021-11-19T07:18:41Z",
                    "2021-11-19T09:02:53Z",
                    "2021-11-19T10:47:04Z",
                    0.974f,
                    0.991f
                ),

                // At end
                Arguments.of(
                    42.0,
                    -70.0,
                    "2021-11-19T10:48:00Z",
                    "2022-05-16T02:28:00Z",
                    "2022-05-16T04:11:00Z",
                    "2022-05-16T05:54:00Z",
                    1.413f,
                    1f
                ),


                // Trim to moonset
                Arguments.of(
                    42.0,
                    -70.0,
                    "2026-03-01T00:00:00Z",
                    "2026-03-03T09:51:00Z",
                    "2026-03-03T11:13:00Z",
                    "2026-03-03T11:13:00Z",
                    1.148f,
                    1f
                ),

                // Moonset is at 05:56, just after the eclipse ends
                Arguments.of(
                    60.0,
                    -37.7,
                    "2022-05-15T00:00:00Z",
                    "2022-05-16T02:28:00Z",
                    "2022-05-16T04:11:00Z",
                    "2022-05-16T05:54:00Z",
                    1.413f,
                    1f
                ),

                // Moonrise is at 02:27, just before the eclipse starts
                Arguments.of(
                    60.0,
                    -91.8,
                    "2022-05-15T00:00:00Z",
                    "2022-05-16T02:28:00Z",
                    "2022-05-16T04:11:00Z",
                    "2022-05-16T05:54:00Z",
                    1.413f,
                    1f
                ),
            )
        }

        @JvmStatic
        fun provideNextSolarEclipse(): Stream<Arguments> {
            return Stream.of(
                // USNO local circumstances at sea level.
                // https://aa.usno.navy.mil/api/eclipses/solar/date?date=2000-12-25&coords=40,-100&height=0
                Arguments.of(
                    40.0,
                    -100.0,
                    "1999-01-01T00:00Z",
                    "2000-12-25T15:32:05.1Z",
                    "2000-12-25T16:52:10.3Z",
                    "2000-12-25T18:20:37.5Z",
                    0.443f,
                    0.321f
                ),
                Arguments.of(
                    24.61167,
                    143.36167,
                    "2009-07-22T00:00:00Z",
                    "2009-07-22T01:05:53.9Z",
                    "2009-07-22T02:33:01.5Z",
                    "2009-07-22T03:56:52.5Z",
                    1.040f,
                    1.0f
                ),
                Arguments.of(
                    35.0844,
                    -106.6504,
                    "2023-01-01T00:00Z",
                    "2023-10-14T15:13:13.5Z",
                    "2023-10-14T16:36:54.2Z",
                    "2023-10-14T18:09:23.4Z",
                    0.970f,
                    0.897f
                ),
                Arguments.of(
                    42.0,
                    -70.0,
                    "2023-01-01T00:00:00Z",
                    "2023-10-14T16:21:17.4Z",
                    "2023-10-14T17:28:23.3Z",
                    "2023-10-14T18:34:54.8Z",
                    0.276f,
                    0.164f
                ),
                Arguments.of(
                    42.0,
                    -70.0,
                    "2023-10-15T00:00:00Z",
                    "2024-04-08T18:17:29.0Z",
                    "2024-04-08T19:30:54.2Z",
                    "2024-04-08T20:39:51.7Z",
                    0.912f,
                    0.900f
                ),
                Arguments.of(
                    25.28,
                    -104.12,
                    "2023-10-15T00:00:00Z",
                    "2024-04-08T16:58:25.4Z",
                    "2024-04-08T18:17:15.8Z",
                    "2024-04-08T19:39:41.8Z",
                    1.028f,
                    1.0f
                ),
                // USNO, with the sun low in the sky at the start or end
                Arguments.of(
                    -35.0,
                    -58.0,
                    "2024-10-01T00:00:00Z",
                    "2024-10-02T19:23:26.2Z",
                    "2024-10-02T20:38:02.8Z",
                    "2024-10-02T21:44:15.9Z",
                    0.543f,
                    0.428f
                ),
                Arguments.of(
                    -25.0,
                    -150.0,
                    "2019-07-01T00:00:00Z",
                    "2019-07-02T16:55:25.3Z",
                    "2019-07-02T17:59:46.3Z",
                    "2019-07-02T19:13:14.0Z",
                    0.818f,
                    0.779f
                ),
                Arguments.of(
                    53.0,
                    -6.0,
                    "2017-08-01T00:00:00Z",
                    "2017-08-21T18:38:45.3Z",
                    "2017-08-21T19:03:33.7Z",
                    "2017-08-21T19:27:39.0Z",
                    0.103f,
                    0.039f
                ),
                Arguments.of(
                    -30.0,
                    -71.0,
                    "2019-07-01T00:00:00Z",
                    "2019-07-02T19:22:56.1Z",
                    "2019-07-02T20:39:29.7Z",
                    "2019-07-02T21:46:36.1Z",
                    1.010f,
                    1.0f
                ),
                Arguments.of(
                    48.0,
                    -127.0,
                    "2023-10-01T00:00:00Z",
                    "2023-10-14T15:06:35.7Z",
                    "2023-10-14T16:17:37.3Z",
                    "2023-10-14T17:35:15.7Z",
                    0.887f,
                    0.834f
                ),
                Arguments.of(
                    43.0,
                    -5.0,
                    "2026-08-01T00:00:00Z",
                    "2026-08-12T17:32:02.1Z",
                    "2026-08-12T18:28:22.7Z",
                    "2026-08-12T19:21:13.9Z",
                    1.014f,
                    1.0f
                ),

                // No eclipses
                Arguments.of(40.0, 120.0, "2023-01-01T00:00:00Z", null, null, null, 0.0f, 0.0f),
                Arguments.of(40.0, 120.0, "2023-10-15T00:00:00Z", null, null, null, 0.0f, 0.0f),

                // Search starts at start of eclipse
                Arguments.of(
                    42.0,
                    -70.0,
                    "2023-10-14T16:21:17.4Z",
                    "2023-10-14T16:21:17.4Z",
                    "2023-10-14T17:28:23.3Z",
                    "2023-10-14T18:34:54.8Z",
                    0.276f,
                    0.164f
                ),
                // Search starts during eclipse
                Arguments.of(
                    42.0,
                    -70.0,
                    "2023-10-14T18:00:00Z",
                    "2023-10-14T16:21:17.4Z",
                    "2023-10-14T17:28:23.3Z",
                    "2023-10-14T18:34:54.8Z",
                    0.276f,
                    0.164f
                ),
                // Search starts just after the eclipse
                Arguments.of(
                    42.0,
                    -70.0,
                    "2023-10-14T18:38:00Z",
                    "2024-04-08T18:17:29.0Z",
                    "2024-04-08T19:30:54.2Z",
                    "2024-04-08T20:39:51.7Z",
                    0.912f,
                    0.900f
                ),
                // Edge case - findStart used to miss this
                Arguments.of(
                    46.125,
                    -72.0,
                    "2024-04-07T15:27:00Z",
                    "2024-04-08T18:16:51.7Z",
                    "2024-04-08T19:29:17.8Z",
                    "2024-04-08T20:37:54.5Z",
                    0.997f,
                    0.999f
                )
            )
        }

        @JvmStatic
        fun provideDayLengths(): Stream<Arguments> {
            val ny = Coordinate(40.7128, -74.0060)
            val zoneNy = ZoneId.of("America/New_York")
            val greenland = Coordinate(76.7667, -18.6667)
            val solstice = ZonedDateTime.parse("2024-06-21T00:00Z")
            val reykjavik = Coordinate(64.15, -21.94)
            val zoneGreenland = ZoneId.of("America/Danmarkshavn")
            return Stream.of(
                // Swiss Ephemeris gives a daily minimum of -0.786° and a daily maximum of -0.842°, respectively.
                Arguments.of(ZonedDateTime.parse("2024-06-28T00:00Z"), Coordinate(66.0, 15.0), duration(24), SunTimesMode.Actual),
                Arguments.of(ZonedDateTime.parse("2024-01-03T00:00Z"), Coordinate(68.0, 0.0), duration(0), SunTimesMode.Actual),
                // Reykjavik's minimum solar altitude is -2.41°.
                Arguments.of(solstice, reykjavik, duration(24), SunTimesMode.Civil),
                Arguments.of(solstice, reykjavik, duration(24), SunTimesMode.Nautical),
                Arguments.of(solstice, reykjavik, duration(24), SunTimesMode.Astronomical),
                // The USNO's civil twilight ends in the last hour of the day (23:36) and does not begin
                Arguments.of(ZonedDateTime.parse("2027-08-05T00:00Z"), Coordinate(67.0, 0.0), duration(23, 36), SunTimesMode.Civil),
                Arguments.of(
                    ZonedDateTime.of(LocalDate.of(2021, 4, 3), LocalTime.MIN, zoneNy),
                    ny,
                    duration(12, 47), SunTimesMode.Actual
                ),
                Arguments.of(
                    ZonedDateTime.of(LocalDate.of(2021, 3, 13), LocalTime.MIN, zoneNy),
                    ny,
                    duration(11, 50), SunTimesMode.Actual
                ),
                Arguments.of(
                    ZonedDateTime.of(LocalDate.of(2021, 3, 14), LocalTime.MIN, zoneNy),
                    ny,
                    duration(11, 53), SunTimesMode.Actual
                ),
                Arguments.of(
                    ZonedDateTime.of(
                        LocalDate.of(2021, 1, 10),
                        LocalTime.MIN,
                        zoneGreenland
                    ), greenland, duration(0), SunTimesMode.Actual
                ),
                Arguments.of(
                    ZonedDateTime.of(
                        LocalDate.of(2021, 2, 17),
                        LocalTime.MIN,
                        zoneGreenland
                    ), greenland, duration(4, 38), SunTimesMode.Actual
                ),
                Arguments.of(
                    ZonedDateTime.of(
                        LocalDate.of(2021, 4, 22),
                        LocalTime.MIN,
                        zoneGreenland
                    ), greenland, duration(22, 42), SunTimesMode.Actual
                ),
                Arguments.of(
                    ZonedDateTime.of(
                        LocalDate.of(2021, 5, 22),
                        LocalTime.MIN,
                        zoneGreenland
                    ), greenland, duration(24), SunTimesMode.Actual
                ),
            )
        }
    }
}
