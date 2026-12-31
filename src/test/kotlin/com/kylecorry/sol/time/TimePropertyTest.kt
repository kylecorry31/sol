package com.kylecorry.sol.time

import com.kylecorry.lynx.anyElement
import com.kylecorry.lynx.anyLong
import com.kylecorry.lynx.anyOf
import com.kylecorry.lynx.anyPair
import com.kylecorry.lynx.anyValue
import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.everyPair
import com.kylecorry.lynx.value
import com.kylecorry.sol.time.Time.roundNearestMinute
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.Temporal

/**
 * Rounding times, taking readings over a range, and daylight savings.
 * Generated: times from 1970 to 2033 in zones with unusual offsets and daylight savings rules.
 */
class TimePropertyTest {

    private data class Readings(val start: ZonedDateTime, val length: Duration, val step: Duration) {
        val end: ZonedDateTime get() = start.plus(length)
        val times get() = Time.getReadings(start, end, step) { it }.map { it.time }
    }

    private val zones = listOf(
        "UTC", "America/New_York", "Europe/London", "Australia/Lord_Howe", "America/Santiago",
        "Asia/Kathmandu", "Africa/Casablanca", "Europe/Dublin", "America/Havana"
    ).map { ZoneId.of(it) }

    private fun anyTime() = anyValue {
        val seconds = anyLong(0, 2_000_000_000).value
        ZonedDateTime.ofInstant(Instant.ofEpochSecond(seconds), anyElement(zones).value)
    }

    private fun anyRoundingMinutes() = anyOf(1, 2, 5, 10, 15, 30)

    private fun anyReadings() = anyValue {
        Readings(
            anyTime().value,
            Duration.ofMinutes(anyLong(0, 3000).value),
            Duration.ofMinutes(anyLong(1, 200).value)
        )
    }

    private fun isWithinHalf(a: Temporal, b: Temporal, minutes: Int): Boolean {
        return Duration.between(a, b).abs() <= Duration.ofSeconds(minutes * 30L)
    }

    @Test
    fun `a zoned time rounds to the nearest multiple of minutes`() {
        checkThat(anyPair(anyTime(), anyRoundingMinutes())).satisfies { time, minutes ->
            val rounded = time.roundNearestMinute(minutes)
            rounded.minute % minutes == 0 && rounded.second == 0 && isWithinHalf(time, rounded, minutes)
        }
    }

    @Test
    fun `a local time rounds to the nearest multiple of minutes`() {
        checkThat(anyPair(anyTime(), anyRoundingMinutes())).satisfies { time, minutes ->
            val rounded = time.toLocalDateTime().roundNearestMinute(minutes)
            rounded.minute % minutes == 0 && isWithinHalf(time.toLocalDateTime(), rounded, minutes)
        }
    }

    @Test
    fun `readings start and end on the ends of the range`() {
        checkThat(anyReadings()).satisfies { readings ->
            val times = readings.times
            times.first() == readings.start.toInstant() && times.last() == readings.end.toInstant()
        }
    }

    @Test
    fun `readings are in order and no more than a step apart`() {
        checkThat(anyReadings()).satisfies { readings ->
            readings.times.zipWithNext().all { (a, b) -> a < b && Duration.between(a, b) <= readings.step }
        }
    }

    // Transitions which do not change the daylight savings are not reported
    @Test
    fun `daylight savings transitions match the zone rules`() {
        checkThat(everyPair(zones, 1970..2040)).satisfies { zone, year ->
            val start = ZonedDateTime.of(year, 1, 1, 0, 0, 0, 0, zone).toInstant()
            val expected = generateSequence(zone.rules.nextTransition(start)) { zone.rules.nextTransition(it.instant) }
                .takeWhile { ZonedDateTime.ofInstant(it.instant, zone).year == year }
                .map { it.instant to zone.rules.getDaylightSavings(it.instant) }
                .fold(emptyList<Pair<Instant, Duration>>()) { list, next ->
                    if (list.lastOrNull()?.second == next.second) list else list + next
                }
            Time.getDaylightSavingsTransitions(zone, year).map { it.first.toInstant() to it.second } == expected
        }
    }
}
