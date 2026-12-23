package com.kylecorry.sol.math.analysis

import com.kylecorry.sol.math.Vector2
import com.kylecorry.sol.math.trigonometry.CosineWave
import com.kylecorry.sol.math.trigonometry.Trigonometry
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.MethodSource
import java.util.stream.Stream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

internal class TrigonometryTest {

    @ParameterizedTest
    @CsvSource(
        "0, 0, true, 0",
        "0, 0, false, 0",
        "0, 90, true, 270",
        "0, 90, false, 90",
        "90, 0, true, 90",
        "90, 0, false, 270",
        "90, 90, true, 0",
        "90, 90, false, 0",
        "180, 0, true, 180",
        "180, 0, false, 180",
        "180, 90, true, 90",
        "180, 90, false, 270",
        "270, 0, true, 270",
        "270, 0, false, 90",
        "270, 90, true, 180",
        "270, 90, false, 180",
        "90, 360, true, 90",
        "90, 360, false, 270",
    )
    fun remapUnitAngle(
        originalAngle: Float,
        start: Float,
        isCounterClockwise: Boolean,
        expected: Float
    ) {
        val actual = Trigonometry.remapUnitAngle(originalAngle, start, isCounterClockwise)
        assertEquals(expected, actual, 0.0001f)
    }


    @ParameterizedTest
    @CsvSource(
        "0, 0, true, 0",
        "0, 0, false, 0",
        "0, 90, true, 90",
        "0, 90, false, 90",
        "90, 0, true, 90",
        "90, 0, false, 270",
        "90, 90, true, 180",
        "90, 90, false, 0",
        "180, 0, true, 180",
        "180, 0, false, 180",
        "180, 90, true, 270",
        "180, 90, false, 270",
        "270, 0, true, 270",
        "270, 0, false, 90",
        "270, 90, true, 0",
        "270, 90, false, 180",
        "90, 360, true, 90",
        "90, 360, false, 270",
        "450, 90, true, 180",
    )
    fun toUnitAngle(
        originalAngle: Float,
        start: Float,
        isCounterClockwise: Boolean,
        expected: Float
    ) {
        val actual = Trigonometry.toUnitAngle(originalAngle, start, isCounterClockwise)
        assertEquals(expected, actual, 0.0001f)
    }

    @ParameterizedTest
    @CsvSource(
        "0, 0, 0, 0",
        "0, 1, 1, 1",
        "1, 0, -1, 1",
        "1, 1, 0, 2",
    )
    fun getRangeY(amplitude: Float, verticalOffset: Float, expectedMin: Float, expectedMax: Float) {
        val wave = CosineWave(amplitude, 1f, 0f, verticalOffset)
        val range = Trigonometry.getRangeY(wave)
        assertEquals(expectedMin, range.start, 0.0001f)
        assertEquals(expectedMax, range.end, 0.0001f)
    }

    @Test
    fun getCombinationRangeY() {
        val waves = listOf(
            CosineWave(1f, 1f, 0f, 0f),
            CosineWave(2f, 3f, 1f, 1f),
            CosineWave(3f, 2f, 0f, 0f)
        )

        val range = Trigonometry.getCombinationRangeY(waves)

        assertEquals(-5f, range.start, 0.0001f)
        assertEquals(7f, range.end, 0.0001f)
    }

    @ParameterizedTest
    @CsvSource(
        // Identical points
        "0.0, 0.0, 0.0, 0.0, 0.0",
        "123.4, 45.6, 123.4, 45.6, 0.0",
        // Along the horizon
        "0.0, 0.0, 45.0, 0.0, 45.0",
        "0.0, 0.0, 90.0, 0.0, 90.0",
        "0.0, 0.0, 180.0, 0.0, 180.0",
        // Along the same azimuth
        "0.0, 0.0, 0.0, 45.0, 45.0",
        "0.0, -45.0, 0.0, 0.0, 45.0",
        "0.0, 0.0, 0.0, -90.0, 90.0",
        // Zenith and nadir
        "0.0, 90.0, 0.0, -90.0, 180.0",
        "0.0, 90.0, 45.0, 0.0, 90.0",
        "0.0, 90.0, 135.0, 90.0, 0.0",
        // Across the 0/360 azimuth boundary
        "359.0, 0.0, 1.0, 0.0, 2.0",
        // Antipodal points
        "10.0, 45.0, 190.0, -45.0, 180.0",
        // Same altitude, different azimuth
        "0.0, 60.0, 90.0, 60.0, 41.40962",
        // Arbitrary points (and symmetry)
        "30.0, 60.0, 100.0, -30.0, 106.55474",
        "100.0, -30.0, 30.0, 60.0, 106.55474",
        // Small separation
        "0.0, 0.0, 0.5, 0.0, 0.5"
    )
    fun getAngularDistance(
        azimuth1: Float,
        altitude1: Float,
        azimuth2: Float,
        altitude2: Float,
        expected: Float
    ) {
        val distance = Trigonometry.getAngularDistance(azimuth1, altitude1, azimuth2, altitude2)
        assertEquals(expected, distance, 0.05f)
    }

    @ParameterizedTest
    @CsvSource(
        "0.0, 0.0, 0.0, 0.0, 0.0, 0.0",
        "0.0, 0.0, 1.0, 0.0, 1.0, 0.0",
        "0.0, 0.0, 359.0, 0.0, -1.0, 0.0",
        "0.0, 0.0, 0.0, 1.0, 0.0, 1.0",
        "0.0, 1.0, 0.0, 0.0, 0.0, -1.0",
        "359.0, 0.0, 0.0, 0.0, 1.0, 0.0",
        "0.0, 30.0, 1.0, 30.0, 0.8660144, 0.0037791",
        "30.0, 45.0, 31.0, 46.0, 0.6947468, 1.0043609",
        "350.0, 60.0, 10.0, 61.0, 9.5533876, 2.4858885",
        "45.0, 30.0, 50.0, 32.0, 4.2415596, 2.0982498",
    )
    fun getAngularOffset(
        azimuth1: Float,
        altitude1: Float,
        azimuth2: Float,
        altitude2: Float,
        expectedEast: Float,
        expectedZenith: Float
    ) {
        val offset = Trigonometry.getAngularOffset(azimuth1, altitude1, azimuth2, altitude2)
        assertEquals(expectedEast, offset.x, 0.0001f)
        assertEquals(expectedZenith, offset.y, 0.0001f)
    }

    @Test
    fun normalizeAngle() {
        assertEquals(0.0, Trigonometry.normalizeAngle(0.0), 0.0)
        assertEquals(180.0, Trigonometry.normalizeAngle(180.0), 0.0)
        assertEquals(0.0, Trigonometry.normalizeAngle(0.0), 0.0)
        assertEquals(1.0, Trigonometry.normalizeAngle(361.0), 0.0)
        assertEquals(359.0, Trigonometry.normalizeAngle(-1.0), 0.0)
        assertEquals(180.0, Trigonometry.normalizeAngle(-180.0), 0.0)
        assertEquals(0.0, Trigonometry.normalizeAngle(720.0), 0.0)
    }

    @ParameterizedTest
    @MethodSource("provideDeltaAngle")
    fun deltaAngle(angle1: Float, angle2: Float, expected: Float) {
        val actual = Trigonometry.deltaAngle(angle1, angle2)
        assertEquals(expected, actual, 0.00001f)
    }

    @ParameterizedTest
    @MethodSource("provideTanDegrees")
    fun tanDegreesDouble(angle: Double, expected: Double) {
        val actual = Trigonometry.tanDegrees(angle)
        assertEquals(expected, actual, 0.00001)
    }

    @ParameterizedTest
    @MethodSource("provideTanDegrees")
    fun tanDegreesFloat(angle: Double, expected: Double) {
        val actual = Trigonometry.tanDegrees(angle.toFloat())
        assertEquals(expected.toFloat(), actual, 0.00001f)
    }

    @ParameterizedTest
    @MethodSource("provideSinDegrees")
    fun sinDegreesDouble(angle: Double, expected: Double) {
        val actual = Trigonometry.sinDegrees(angle)
        assertEquals(expected, actual, 0.00001)
    }

    @ParameterizedTest
    @MethodSource("provideSinDegrees")
    fun sinDegreesFloat(angle: Double, expected: Double) {
        val actual = Trigonometry.sinDegrees(angle.toFloat())
        assertEquals(expected.toFloat(), actual, 0.00001f)
    }

    @ParameterizedTest
    @MethodSource("provideCosDegrees")
    fun cosDegreesDouble(angle: Double, expected: Double) {
        val actual = Trigonometry.cosDegrees(angle)
        assertEquals(expected, actual, 0.00001)
    }

    @ParameterizedTest
    @MethodSource("provideCosDegrees")
    fun cosDegreesFloat(angle: Double, expected: Double) {
        val actual = Trigonometry.cosDegrees(angle.toFloat())
        assertEquals(expected.toFloat(), actual, 0.00001f)
    }

    @ParameterizedTest
    @CsvSource(
        // Tide gaps in hours, using the M2 constituent (period of 12.4206 hours)
        "0, 1.2, 6.21, -0.3, , 1",
        "0, 1.2, 6.21, -0.3, 12.4206, 1",
        "0, 1.2, 9, -0.3, 12.4206, 1",
        "0, -0.3, 9, 1.2, 12.4206, 1",
        "0, 1.2, 5, -0.3, 12.4206, 1",
        "3, 1.2, 21.63, -0.3, 12.4206, 3",
        "0, 1.2, 31.05, -0.3, 12.4206, 5",
        "0, 1.2, 43.47, -0.3, 12.4206, 7",
    )
    fun connect(x1: Float, y1: Float, x2: Float, y2: Float, approximatePeriod: Float?, expectedHalfCycles: Int) {
        val wave = Trigonometry.connect(
            Vector2(x1, y1),
            Vector2(x2, y2),
            approximatePeriod?.let { 2 * PI.toFloat() / it }
        )

        assertEquals(y1, wave.calculate(x1), 0.001f)
        assertEquals(y2, wave.calculate(x2), 0.001f)
        assertEquals(expectedHalfCycles * PI.toFloat() / (x2 - x1), wave.frequency, 0.0001f)
    }

    companion object {
        @JvmStatic
        fun provideDeltaAngle(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(0.0f, 0.0f, 0.0f),
                Arguments.of(15.0f, 15.0f, 0.0f),
                Arguments.of(15.0f, 25.0f, 10.0f),
                Arguments.of(25.0f, 15.0f, -10.0f),
                Arguments.of(0.0f, 360.0f, 0.0f),
                Arguments.of(0.0f, 720.0f, 0.0f),
                Arguments.of(10.0f, 370.0f, 0.0f),
                Arguments.of(-10.0f, 370.0f, 20.0f),
                Arguments.of(370.0f, -10.0f, -20.0f),
                Arguments.of(10.0f, 180.0f, 170.0f),
                Arguments.of(-10.0f, 180.0f, -170.0f),
                Arguments.of(0.0f, 180.0f, 180.0f),
            )
        }

        @JvmStatic
        fun provideTanDegrees(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(45.0, tan(Math.toRadians(45.0))),
                Arguments.of(80.0, tan(Math.toRadians(80.0))),
                Arguments.of(0.0, tan(Math.toRadians(0.0))),
                Arguments.of(-80.0, tan(Math.toRadians(-80.0))),
                Arguments.of(720.0, tan(Math.toRadians(720.0))),
            )
        }

        @JvmStatic
        fun provideSinDegrees(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(45.0, sin(Math.toRadians(45.0))),
                Arguments.of(90.0, sin(Math.toRadians(90.0))),
                Arguments.of(0.0, sin(Math.toRadians(0.0))),
                Arguments.of(-90.0, sin(Math.toRadians(-90.0))),
                Arguments.of(720.0, sin(Math.toRadians(720.0))),
            )
        }

        @JvmStatic
        fun provideCosDegrees(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(45.0, cos(Math.toRadians(45.0))),
                Arguments.of(90.0, cos(Math.toRadians(90.0))),
                Arguments.of(0.0, cos(Math.toRadians(0.0))),
                Arguments.of(-90.0, cos(Math.toRadians(-90.0))),
                Arguments.of(720.0, cos(Math.toRadians(720.0))),
            )
        }
    }
}
