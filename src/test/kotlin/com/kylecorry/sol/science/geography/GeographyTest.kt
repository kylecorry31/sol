package com.kylecorry.sol.science.geography

import assertk.assertThat
import assertk.assertions.isCloseTo
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import com.kylecorry.sol.math.Vector3
import com.kylecorry.sol.science.geology.CoordinateBounds
import com.kylecorry.sol.science.geology.Geofence
import com.kylecorry.sol.tests.isCloseTo
import com.kylecorry.sol.units.*
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.converter.ConvertWith
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.MethodSource
import java.util.stream.Stream

class GeographyTest {

    // WHY: Independent WGS84 references from Python GeographicLib 2.2.1 Geodesic.WGS84.Inverse.
    @Test
    fun vincentyMatchesWgs84() {
        val csv = requireNotNull(javaClass.getResourceAsStream("/geography/vincenty-wgs84.csv"))
        // WHY: Creating a JUnit invocation for each of the 10,240 routes dominates the calculation time.
        csv.bufferedReader().useLines { lines ->
            val count = lines.drop(1).onEachIndexed { index, line ->
                val values = line.split(',').map(String::toDouble)
                try {
                    checkWgs84Route(values[0], values[1], values[2], values[3], values[4], values[5], values[6])
                } catch (error: AssertionError) {
                    throw AssertionError("vincenty-wgs84.csv line ${index + 2}: $line", error)
                }
            }.count()
            assertEquals(10240, count)
        }
    }

    private fun checkWgs84Route(
        lat1: Double, lon1: Double, lat2: Double, lon2: Double,
        meters: Double, initial: Double, finalBearing: Double
    ) {
        val from = Coordinate(lat1, lon1)
        val to = Coordinate(lat2, lon2)
        val result = Geography.vincenty(from, to)
        assertEquals(result[0], from.distanceTo(to))
        assertEquals(Bearing.from(result[1]), from.bearingTo(to))
        val tolerance = Math.ulp(meters.toFloat()) / 2.0 + 0.001
        assertEquals(meters, result[0].toDouble(), tolerance)
        assertEquals(initial, result[1].toDouble(), 0.0001)
        assertEquals(finalBearing, result[2].toDouble(), 0.0001)
        assertEquals(meters, to.distanceTo(from).toDouble(), tolerance)
    }

    @Test
    fun haversineFinalBearingMatchesVincenty() {
        val newYork = Coordinate(40.7128, -74.0060)
        val london = Coordinate(51.5074, -0.1278)

        val haversine = Geography.haversine(newYork, london)
        val vincenty = Geography.vincenty(newYork, london)

        assertEquals(Bearing.getBearing(vincenty[2]), haversine[2], 1f)
        assertEquals(108f, haversine[2], 2f)
    }


    @ParameterizedTest
    @CsvSource(
        "0, 0, 0, 6378137, 0, 0",
        "10, 20, 10, 5903039.0, 2148530.5, 1100250.2"
    )
    fun getECEF(
        latitude: Double,
        longitude: Double,
        elevation: Float,
        expectedX: Float,
        expectedY: Float,
        expectedZ: Float
    ) {
        val coordinate = Coordinate(latitude, longitude)
        val ecef = Geography.getECEF(Location(coordinate, Distance.meters(elevation)))
        assertEquals(expectedX, ecef.x, 0.001f)
        assertEquals(expectedY, ecef.y, 0.001f)
        assertEquals(expectedZ, ecef.z, 0.001f)
    }

    @ParameterizedTest
    @CsvSource(
        "6378137, 0, 0, 0, 0, 0",
        "5903039.0, 2148530.5, 1100250.2, 10, 20, 10",
        // EPSG Guidance Note 7-2, method 9602: 53°48'33.820"N, 2°07'46.380"E, 73 m
        "3771793.968, 140253.342, 5124304.349, 53.8093944, 2.12955, 73",
        // The poles are at the WGS84 semi-minor axis
        "0, 0, 6356752.314, 90, 0, 0",
        "0, 0, -6356752.314, -90, 0, 0",
    )
    fun getLocationFromECEF(
        x: Float,
        y: Float,
        z: Float,
        expectedLatitude: Double,
        expectedLongitude: Double,
        expectedElevation: Float
    ) {
        val coordinate = Geography.getLocationFromECEF(Vector3(x, y, z))
        assertEquals(expectedLatitude, coordinate.coordinate.latitude, 0.00001)
        assertEquals(expectedLongitude, coordinate.coordinate.longitude, 0.00001)
        // ECEF coordinates are floats, which have a resolution of 0.5 m at the Earth's surface
        assertEquals(expectedElevation, coordinate.elevation.meters().value, 0.25f)
    }

    @ParameterizedTest
    @CsvSource(
        // One point
        "10, 20, 10, 20, 10, 20",
        // Either side of the antimeridian
        "0, 170, 0, -170, 0, 180",
        // Either side of the north pole
        "80, 0, 80, 180, 90, 0",
    )
    fun getCenter(
        latitude1: Double,
        longitude1: Double,
        latitude2: Double,
        longitude2: Double,
        expectedLatitude: Double,
        expectedLongitude: Double
    ) {
        val points = listOf(Coordinate(latitude1, longitude1), Coordinate(latitude2, longitude2))

        val center = checkNotNull(Geography.getCenter(points))

        val expected = Coordinate(expectedLatitude, expectedLongitude)
        assertEquals(0f, center.distanceTo(expected, false), 10f)
    }

    @Test
    fun getCenterOfNoPointsIsNull() {
        assertEquals(null, Geography.getCenter(emptyList()))
    }

    @Test
    fun getCenterOfOppositePointsIsNull() {
        val points = listOf(Coordinate(10.0, 20.0), Coordinate(-10.0, -160.0))

        assertEquals(null, Geography.getCenter(points))
    }

    @Test
    fun trilaterate() {
        val locations = listOf(
            Geofence(
                Coordinate(37.418436, -121.963477),
                Distance.kilometers(0.265710701754f)
            ),
            Geofence(
                Coordinate(37.417243, -121.961889),
                Distance.kilometers(0.234592423446f)
            ),
            Geofence(
                Coordinate(37.418692, -121.960194),
                Distance.kilometers(0.0548954278262f)
            )
        )

        val prediction = Geography.trilaterate(locations)
        val expected = Coordinate(37.417959, -121.961954)
        assertEquals(expected.latitude, prediction.locations.first().latitude, 0.01)
        assertEquals(expected.longitude, prediction.locations.first().longitude, 0.01)

        val locations2 = listOf(
            Geofence(
                Coordinate(37.673442, -90.234036),
                Distance.nauticalMiles(107.5f)
            ),
            Geofence(
                Coordinate(36.109997, -90.953669),
                Distance.nauticalMiles(145f)
            ),
        )

        val prediction2 = Geography.trilaterate(locations2)
        val expected2 = listOf(Coordinate(36.989311, -88.151426), Coordinate(38.238380, -92.390485))
        assertEquals(expected2.size, prediction2.locations.size)
        assertEquals(expected2[0].latitude, prediction2.locations[0].latitude, 0.001)
        assertEquals(expected2[0].longitude, prediction2.locations[0].longitude, 0.001)
        assertEquals(expected2[1].latitude, prediction2.locations[1].latitude, 0.001)
        assertEquals(expected2[1].longitude, prediction2.locations[1].longitude, 0.001)
    }

    @Test
    fun trilaterateReturnsNoLocationsForImpossibleTwoReadingGeometry() {
        val readings = listOf(
            Geofence(Coordinate(0.0, 0.0), Distance.nauticalMiles(1f)),
            Geofence(Coordinate(0.0, 0.0), Distance.nauticalMiles(2f))
        )

        val result = Geography.trilaterate(readings)

        assertEquals(emptyList<Coordinate>(), result.locations)
        assertEquals(null, result.biasDegrees)
    }

    @Test
    fun trilaterateReturnsNoLocationsForSingularThreeReadingGeometry() {
        val readings = listOf(
            Geofence(Coordinate(10.0, 20.0), Distance.nauticalMiles(1f)),
            Geofence(Coordinate(10.0, 20.0), Distance.nauticalMiles(2f)),
            Geofence(Coordinate(10.0, 20.0), Distance.nauticalMiles(3f))
        )

        val result = Geography.trilaterate(readings)

        assertEquals(emptyList<Coordinate>(), result.locations)
        assertEquals(null, result.biasDegrees)
    }

    @ParameterizedTest
    @CsvSource(
        "40.0,10.0,220,40.5,9.5,295,40.229722,10.252778",
        // Both reference points are on the same meridian
        "40.0,-105.0,104.6,40.01,-105.0,68.6,40.004,-105.02",
        "40.01,-105.0,284.6,40.0,-105.0,248.6,40.006,-104.98",
    )
    fun triangulateSelf(
        latA: Double,
        lonA: Double,
        degA: Float,
        latB: Double,
        lonB: Double,
        degB: Float,
        latExpected: Double,
        lonExpected: Double,
    ) {
        val pointA = Coordinate(latA, lonA)
        val bearingA = Bearing.from(degA)
        val pointB = Coordinate(latB, lonB)
        val bearingB = Bearing.from(degB)

        val expected = Coordinate(latExpected, lonExpected)
        val actual = Geography.triangulateSelf(pointA, bearingA, pointB, bearingB)

        assertThat(actual).isNotNull().isCloseTo(expected, 20f)
    }

    @Test
    fun triangulatesReferencesThirtyMetersApart() {
        val west = Coordinate(42.0, -71.0)
        val east = Coordinate(42.0, -70.999638)
        val expected = Coordinate(42.000370, -70.999819)

        val destination = Geography.triangulateDestination(west, Bearing.from(20f), east, Bearing.from(340f))
        val self = Geography.triangulateSelf(east, Bearing.from(160f), west, Bearing.from(200f))

        assertThat(destination).isNotNull().isCloseTo(expected, 0.5f)
        assertThat(self).isNotNull().isCloseTo(expected, 0.5f)
    }

    @Test
    fun triangulateSelfReturnsNullWhenReferenceLocationsAreTheSame() {
        val location = Coordinate(40.0, 10.0)

        val actual = Geography.triangulateSelf(
            location,
            Bearing.from(220f),
            location,
            Bearing.from(295f)
        )

        assertThat(actual).isNull()
    }

    @Test
    fun triangulateDestinationReturnsNullWhenReferenceLocationsAreTheSame() {
        val location = Coordinate(40.0, 10.0)

        val actual = Geography.triangulateDestination(
            location,
            Bearing.from(220f),
            location,
            Bearing.from(295f)
        )

        assertThat(actual).isNull()
    }

    @ParameterizedTest
    @CsvSource(
        "41.94301,-71.78259,201.8,41.94177,-71.78014,228.9,41.93875,-71.78488",
        // Triangulate a different point with the same reference points
        "41.94301,-71.78259,72.2,41.94177,-71.78014,43.1,41.94433,-71.77705",
        // Swap calculated with one of the reference points
        "41.94301,-71.78259,123.7,41.94433,-71.77705,222.4,41.94177,-71.78014",
        // Order of reference points doesn't matter
        "41.94177,-71.78014,228.9,41.94301,-71.78259,201.8,41.93875,-71.78488",
        // Both reference points are on the same meridian
        "40.0,-105.0,284.6,40.01,-105.0,248.6,40.004,-105.02",
        // The destination is far away
        "0.0,0.0,45.0,0.0,60.0,315.0,26.565051,30.0",
        "0.0,0.0,80.0,0.0,100.0,10.0,9.794752,101.744372",
        // Impossible to triangulate
        "41.94301,-71.78259,23.7,41.94433,-71.77705,222.4,,",
        // The bearings point away from each other
        "42.0,-71.0,340.0,42.0,-70.99,20.0,,",
        "42.0,-70.99,20.0,42.0,-71.0,340.0,,",
        "-42.0,71.0,200.0,-42.0,71.01,160.0,,",
    )
    fun triangulateDestination(
        latA: Double,
        lonA: Double,
        degA: Float,
        latB: Double,
        lonB: Double,
        degB: Float,
        latExpected: Double?,
        lonExpected: Double?,
    ) {
        val pointA = Coordinate(latA, lonA)
        val bearingA = Bearing.from(degA)
        val pointB = Coordinate(latB, lonB)
        val bearingB = Bearing.from(degB)
        val expected = if (latExpected == null || lonExpected == null) null else Coordinate(latExpected, lonExpected)

        val actual = Geography.triangulateDestination(pointA, bearingA, pointB, bearingB)

        if (expected == null) {
            assertThat(actual).isNull()
        } else {
            assertThat(actual).isNotNull().isCloseTo(expected, 20f)
        }
    }

    @Test
    fun deadReckon() {
        val start = Coordinate(40.0, 10.0)
        val bearing = Bearing.from(280f)
        val distance = 10000f

        val expected = Coordinate(39.984444, 10.115556)
        val actual = Geography.deadReckon(start, distance, bearing)

        assertThat(actual).isCloseTo(expected, 20f)
    }

    @Test
    fun navigate() {
        val start = Coordinate(0.0, 1.0)
        val end = Coordinate(10.0, -8.0)

        val vector = Geography.navigate(start, end, 0f, true)

        assertThat(vector.direction.value).isCloseTo(Bearing.from(-41.7683f).value, 0.005f)
        assertThat(vector.distance).isCloseTo(1488793.6f, 0.005f)
    }

    @Test
    fun getMapDistanceVerbal() {
        val measurement = Distance.from(1f, DistanceUnits.Inches)
        val scaleFrom = Distance.from(2f, DistanceUnits.Centimeters)
        val scaleTo = Distance.from(0.5f, DistanceUnits.Kilometers)

        val expected = Distance.from(0.635f, DistanceUnits.Kilometers)

        val actual = Geography.getMapDistance(measurement, scaleFrom, scaleTo)

        assertThat(actual).isCloseTo(expected, 0.001f)
    }

    @Test
    fun getMapDistanceRatio() {
        val measurement = Distance.from(1f, DistanceUnits.Inches)
        val ratioFrom = 0.5f
        val ratioTo = 1.25f

        val expected = Distance.from(2.5f, DistanceUnits.Inches)

        val actual = Geography.getMapDistance(measurement, ratioFrom, ratioTo)

        assertThat(actual).isCloseTo(expected, 0.001f)
    }

    @ParameterizedTest
    @MethodSource("provideCrossTrack")
    fun crossTrackDistance(
        @ConvertWith(CoordinateLongConverter::class) point: Coordinate,
        @ConvertWith(CoordinateLongConverter::class) start: Coordinate,
        @ConvertWith(CoordinateLongConverter::class) end: Coordinate,
        expected: Float
    ) {
        val actual = Geography.getCrossTrackDistance(point, start, end)

        assertThat(actual).isCloseTo(Distance.meters(expected), 1f)
    }

    @Test
    fun elevationGainLoss() {
        val elevations = listOf(5f, 1f, 2f, 4f, 2f, 4f, 4f).map { Distance.meters(it) }
        val expectedGain = Distance.meters(5f)
        val expectedLoss = Distance.meters(-6f)

        val gain = Geography.getElevationGain(elevations)
        val loss = Geography.getElevationLoss(elevations)

        assertThat(gain).isEqualTo(expectedGain)
        assertThat(loss).isEqualTo(expectedLoss)
    }

    @ParameterizedTest
    @MethodSource("provideAlongTrack")
    fun getAlongTrackDistance(
        @ConvertWith(CoordinateLongConverter::class) point: Coordinate,
        @ConvertWith(CoordinateLongConverter::class) start: Coordinate,
        @ConvertWith(CoordinateLongConverter::class) end: Coordinate,
        expected: Float
    ) {
        val actual = Geography.getAlongTrackDistance(point, start, end)
        assertThat(actual).isCloseTo(Distance.meters(expected), 1f)
    }

    @ParameterizedTest
    @MethodSource("provideNearestPoint")
    fun getNearestPoint(
        @ConvertWith(CoordinateLongConverter::class) point: Coordinate,
        @ConvertWith(CoordinateLongConverter::class) start: Coordinate,
        @ConvertWith(CoordinateLongConverter::class) end: Coordinate,
        @ConvertWith(CoordinateLongConverter::class) expected: Coordinate
    ) {
        val actual = Geography.getNearestPoint(point, start, end)
        assertThat(actual).isCloseTo(expected, 1f)
    }

    @ParameterizedTest
    @MethodSource("provideBounds")
    fun getBounds(points: List<Coordinate>, expected: CoordinateBounds) {
        val actual = Geography.getBounds(points)
        assertThat(actual.north).isCloseTo(expected.north, 0.0001)
        assertThat(actual.south).isCloseTo(expected.south, 0.0001)
        assertThat(actual.east).isCloseTo(expected.east, 0.0001)
        assertThat(actual.west).isCloseTo(expected.west, 0.0001)
    }

    @Test
    fun getBoundsOfCloseLongitudes() {
        val actual = Geography.getBounds(
            listOf(Coordinate(10.0, 100.000004), Coordinate(10.0, 100.000009))
        )
        assertThat(actual.west).isCloseTo(100.000004, 0.0000001)
        assertThat(actual.east).isCloseTo(100.000009, 0.0000001)
    }

    @Test
    fun getNearestPointWhenTheAlongTrackDistanceIsUndefined() {
        val point = Coordinate(8.0, 148.0)
        val start = Coordinate(-90.0, -174.0)
        val end = Coordinate(-39.0, 58.0)

        val actual = Geography.getNearestPoint(point, start, end)

        assertThat(actual).isEqualTo(end)
    }

    companion object {

        @JvmStatic
        fun provideBounds(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(
                    listOf(Coordinate(0.0, 10.0), Coordinate(0.0, 20.0), Coordinate(0.0, 40.0)),
                    CoordinateBounds(0.0, 40.0, 0.0, 10.0)
                ),
                Arguments.of(
                    listOf(Coordinate(-10.0, 0.0), Coordinate(0.0, 0.0), Coordinate(10.0, 0.0)),
                    CoordinateBounds(10.0, 0.0, -10.0, 0.0)
                ),
                Arguments.of(
                    listOf(Coordinate(0.0, 40.0), Coordinate(0.0, 10.0), Coordinate(0.0, 20.0)),
                    CoordinateBounds(0.0, 40.0, 0.0, 10.0)
                ),
                Arguments.of(
                    listOf(Coordinate(0.0, 0.0), Coordinate(-10.0, 0.0), Coordinate(10.0, 0.0)),
                    CoordinateBounds(10.0, 0.0, -10.0, 0.0)
                ),
                Arguments.of(
                    listOf(Coordinate(10.0, 1.0), Coordinate(20.0, -5.0), Coordinate(30.0, 8.0)),
                    CoordinateBounds(30.0, 8.0, 10.0, -5.0)
                ),
                Arguments.of(
                    listOf(Coordinate(10.0, -120.0), Coordinate(20.0, 120.0)),
                    CoordinateBounds(20.0, -120.0, 10.0, 120.0)
                ),
                Arguments.of(
                    listOf(
                        Coordinate(10.0, -120.0),
                        Coordinate(20.0, 120.0),
                        Coordinate(20.0, 0.0)
                    ),
                    CoordinateBounds(20.0, 0.0, 10.0, 120.0)
                ),
                Arguments.of(
                    listOf(
                        Coordinate(10.0, -160.0),
                        Coordinate(20.0, 160.0)
                    ),
                    CoordinateBounds(20.0, -160.0, 10.0, 160.0)
                ),
                Arguments.of(
                    listOf(Coordinate(-90.0, 180.0), Coordinate(90.0, -180.0)),
                    CoordinateBounds(90.0, 180.0, -90.0, -180.0)
                ),
                Arguments.of(
                    listOf(Coordinate(-90.0, 179.999999999), Coordinate(90.0, -179.999999999)),
                    CoordinateBounds(90.0, 179.999999999, -90.0, -179.999999999)
                ),
                Arguments.of(
                    listOf(Coordinate(10.0, 1.0)),
                    CoordinateBounds(10.0, 1.0, 10.0, 1.0)
                ),
                Arguments.of(
                    emptyList<Coordinate>(),
                    CoordinateBounds.empty
                ),
            )
        }

        @JvmStatic
        fun provideAlongTrack(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(
                    Coordinate(53.2611, -0.7972),
                    Coordinate(53.3206, -1.7297),
                    Coordinate(53.1887, 0.1334),
                    Distance.kilometers(62.333f).meters().value
                ),
                Arguments.of(
                    Coordinate(1.0, 1.0),
                    Coordinate.zero,
                    Coordinate(0.0, 2.0),
                    Distance.meters(1.11198e5f).value
                ),
                Arguments.of(
                    Coordinate(-1.0, 1.0),
                    Coordinate.zero,
                    Coordinate(0.0, 2.0),
                    Distance.meters(1.11198e5f).value
                ),
                Arguments.of(
                    Coordinate(-1.0, -1.0),
                    Coordinate.zero,
                    Coordinate(0.0, 2.0),
                    Distance.meters(-1.11198e5f).value
                ),
                Arguments.of(
                    Coordinate(1.0, -1.0),
                    Coordinate.zero,
                    Coordinate(0.0, 2.0),
                    Distance.meters(-1.11198e5f).value
                ),
                Arguments.of(
                    Coordinate(0.0, 2.0),
                    Coordinate.zero,
                    Coordinate(0.0, 2.0),
                    Coordinate.zero.distanceTo(Coordinate(0.0, 2.0))
                )
            )
        }

        @JvmStatic
        fun provideNearestPoint(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(
                    Coordinate(0.5, -0.5),
                    Coordinate.zero,
                    Coordinate(1.0, -1.0),
                    Coordinate(0.49835, -0.50165)
                ),
                Arguments.of(
                    Coordinate(0.8, -0.5),
                    Coordinate.zero,
                    Coordinate(1.0, -1.0),
                    Coordinate(0.64785, -0.65216)
                ),
                Arguments.of(
                    Coordinate(1.2, -0.5),
                    Coordinate.zero,
                    Coordinate(1.0, -1.0),
                    Coordinate(0.84719, -0.85286)
                ),
                Arguments.of(
                    Coordinate(0.0, 0.5),
                    Coordinate.zero,
                    Coordinate(1.0, -1.0),
                    Coordinate.zero
                ),
                Arguments.of(
                    Coordinate(1.0, -1.5),
                    Coordinate.zero,
                    Coordinate(1.0, -1.0),
                    Coordinate(1.0, -1.0)
                ),
                Arguments.of(
                    Coordinate(1.0, 1.0),
                    Coordinate.zero,
                    Coordinate(0.0, 2.0),
                    Coordinate(0.0, 1.0)
                ),
                Arguments.of(
                    Coordinate(-1.0, 1.0),
                    Coordinate.zero,
                    Coordinate(0.0, 2.0),
                    Coordinate(0.0, 1.0)
                ),
                Arguments.of(
                    Coordinate(-1.0, -1.0),
                    Coordinate.zero,
                    Coordinate(0.0, 2.0),
                    Coordinate.zero
                ),
                Arguments.of(
                    Coordinate(1.0, -1.0),
                    Coordinate.zero,
                    Coordinate(0.0, 2.0),
                    Coordinate.zero
                ),
                Arguments.of(
                    Coordinate(1.0, 3.0),
                    Coordinate.zero,
                    Coordinate(0.0, 2.0),
                    Coordinate(0.0, 2.0)
                )
            )
        }

        @JvmStatic
        fun provideCrossTrack(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(
                    Coordinate(80.0, 80.0),
                    Coordinate(0.0, 0.0),
                    Coordinate(90.0, 90.0),
                    1094921f
                ),
                Arguments.of(
                    Coordinate(1.5, 2.5),
                    Coordinate(1.2, 0.8),
                    Coordinate(1.0, 2.0),
                    -63994.76f
                ),
                Arguments.of(
                    Coordinate(40.0, 180.0),
                    Coordinate(30.0, 100.0),
                    Coordinate(50.0, 210.0),
                    1893409f
                ),
                Arguments.of(
                    Coordinate(0.0, 0.02),
                    Coordinate(0.0, 0.0),
                    Coordinate(0.0, 0.01),
                    0f
                ),
                Arguments.of(
                    Coordinate(0.001, 0.0),
                    Coordinate(0.0, 0.0),
                    Coordinate(0.0, 0.001),
                    -111.1984f
                ),
                Arguments.of(
                    Coordinate(0.001, 0.0),
                    Coordinate(0.0, 0.0),
                    Coordinate(0.0, -0.001),
                    111.1984f
                ),
                Arguments.of(
                    Coordinate(-0.001, 0.0),
                    Coordinate(0.0, 0.0),
                    Coordinate(0.0, 0.001),
                    111.1984f
                )
            )
        }
    }
}
