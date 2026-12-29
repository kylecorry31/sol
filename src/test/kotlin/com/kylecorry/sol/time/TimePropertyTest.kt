package com.kylecorry.sol.time

import com.kylecorry.lynx.checkProperty
import com.kylecorry.lynx.verifyForAll
import com.kylecorry.sol.time.Time.roundNearestMinute
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.random.Random

class TimePropertyTest {

    private val zones = listOf(
        "UTC", "America/New_York", "Europe/London", "Australia/Lord_Howe", "America/Santiago",
        "Asia/Kathmandu", "Africa/Casablanca", "Europe/Dublin", "America/Havana"
    ).map { ZoneId.of(it) }

    private fun Random.time(): ZonedDateTime {
        val seconds = nextLong(0, 2_000_000_000)
        return ZonedDateTime.ofInstant(Instant.ofEpochSecond(seconds), zones.random(this))
    }

    @Test
    fun roundsToTheNearestMultipleOfMinutes() {
        checkProperty(3000, seed = 1, generate = { time() to listOf(1, 2, 5, 10, 15, 30).random(this) }) {
                (time, minutes) ->
            val rounded = time.roundNearestMinute(minutes)
            val local = time.toLocalDateTime().roundNearestMinute(minutes)
            rounded.minute % minutes == 0 && rounded.second == 0 &&
                Duration.between(time, rounded).abs() <= Duration.ofSeconds(minutes * 30L) &&
                local.minute % minutes == 0 &&
                Duration.between(time.toLocalDateTime(), local).abs() <= Duration.ofSeconds(minutes * 30L)
        }
    }

    @Test
    fun readingsCoverTheRange() {
        checkProperty(1000, seed = 1, generate = {
            Triple(time(), Duration.ofMinutes(nextLong(0, 3000)), Duration.ofMinutes(nextLong(1, 200)))
        }) { (start, length, step) ->
            val end = start.plus(length)
            val times = Time.getReadings(start, end, step) { it }.map { it.time }
            times.first() == start.toInstant() && times.last() == end.toInstant() &&
                times.zipWithNext().all { (a, b) -> a < b && Duration.between(a, b) <= step }
        }
    }

    @Test
    fun daylightSavingsTransitionsMatchTheZoneRules() {
        verifyForAll(zones.flatMap { zone -> (1970..2040).map { zone to it } }) { (zone, year) ->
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
