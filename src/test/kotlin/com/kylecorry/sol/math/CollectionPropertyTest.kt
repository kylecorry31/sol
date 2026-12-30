package com.kylecorry.sol.math

import com.kylecorry.lynx.checkProperty
import com.kylecorry.lynx.checkStateMachine
import com.kylecorry.lynx.edgeFloat
import com.kylecorry.lynx.edgeInt
import com.kylecorry.lynx.verifyForAll
import com.kylecorry.lynx.verifyStateMachine
import com.kylecorry.sol.math.filters.MedianFilter
import com.kylecorry.sol.math.filters.RDPFilter
import com.kylecorry.sol.math.geometry.SpatialGrid
import com.kylecorry.sol.math.lists.Lists
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.random.Random

class CollectionPropertyTest {

    @Test
    fun ringBufferKeepsTheMostRecentValues() {
        verifyForAll(0..5) { capacity ->
            checkStateMachine(
                iterations = 10,
                seed = 1,
                model = { ArrayDeque<Int>() },
                system = { RingBuffer<Int>(capacity) },
                generate = { if (nextInt(10) == 0) null else edgeInt() }
            ) { model, buffer, value -> applyToRingBuffer(capacity, model, buffer, value) }
            true
        }
    }

    @Test
    fun ringBufferKeepsTheMostRecentValuesForEveryShortSequence() {
        verifyForAll(0..3) { capacity ->
            verifyStateMachine(
                depth = 7,
                model = { ArrayDeque<Int>() },
                system = { RingBuffer<Int>(capacity) },
                operations = { listOf(1, 2, null) }
            ) { model, buffer, value -> applyToRingBuffer(capacity, model, buffer, value) }
            true
        }
    }

    // A null value clears the buffer
    private fun applyToRingBuffer(capacity: Int, model: ArrayDeque<Int>, buffer: RingBuffer<Int>, value: Int?): Boolean {
        if (value == null) {
            model.clear()
            buffer.clear()
        } else {
            buffer.add(value)
            model.addLast(value)
            while (model.size > capacity) model.removeFirst()
        }
        return buffer.toList() == model.toList() && buffer.size == model.size &&
            buffer.isFull() == (model.size == capacity)
    }

    private fun applyToMedianFilter(size: Int, window: MutableList<Float>, filter: MedianFilter, value: Float): Boolean {
        window.add(value)
        val sorted = window.takeLast(size).sorted()
        val expected = (sorted[(sorted.size - 1) / 2] + sorted[sorted.size / 2]) / 2
        return filter.filter(value) == expected
    }

    @Test
    fun medianFilterReturnsTheMedianOfEveryShortSequence() {
        verifyForAll(1..4) { size ->
            verifyStateMachine(
                depth = 6,
                model = { mutableListOf<Float>() },
                system = { MedianFilter(size) },
                operations = { listOf(-1f, 0f, 1f) }
            ) { window, filter, value -> applyToMedianFilter(size, window, filter, value) }
            true
        }
    }

    @Test
    fun medianFilterReturnsTheMedianOfTheWindow() {
        verifyForAll(1..6) { size ->
            checkStateMachine(
                iterations = 10,
                seed = 1,
                model = { mutableListOf<Float>() },
                system = { MedianFilter(size) },
                generate = { edgeInt(-20..20).toFloat() }
            ) { window, filter, value -> applyToMedianFilter(size, window, filter, value) }
            true
        }
    }

    @Test
    fun rangeGapsAreExactlyTheUncoveredParts() {
        // Every range with integer endpoints, compared to every set of up to 2 ordered, non-overlapping ranges
        val ranges = (0..6).flatMap { start -> (start..6).map { Range(start, it) } }
        val covers = listOf(emptyList<Range<Int>>()) + ranges.map { listOf(it) } +
            ranges.flatMap { a -> ranges.filter { it.start >= a.end }.map { listOf(a, it) } }
        verifyForAll(ranges, covers) { range, cover ->
            val gaps = range.getGaps(cover)
            (0..<6).all { unit ->
                val inside = unit >= range.start && unit < range.end
                val covered = cover.any { unit >= it.start && unit < it.end }
                gaps.count { unit >= it.start && unit < it.end } == if (inside && !covered) 1 else 0
            }
        }
    }

    @Test
    fun rangeIntersectionContainsTheCommonValues() {
        val ranges = (0..5).flatMap { start -> (start..5).map { Range(start, it) } }
        verifyForAll(ranges, ranges) { a, b ->
            val common = (0..5).filter { it in a && it in b }
            val intersection = a.intersection(b)
            common == (0..5).filter { intersection != null && it in intersection }
        }
    }

    @Test
    fun reorderingCanBeInverted() {
        checkProperty(50, seed = 1, generate = {
            val data = List(nextInt(0, 12)) { nextInt(5) }
            data to data.indices.shuffled(this)
        }) { (data, indices) ->
            Lists.reorder(Lists.reorder(data, indices), indices, inverse = true) == data &&
                Lists.reorder(data, Lists.sortIndices(data)) == data.sorted() &&
                Lists.reorder(data, Lists.sortIndicesDescending(data)) == data.sortedDescending()
        }
    }

    @Test
    fun binarySearchFindsTheFirstMatch() {
        verifyForAll((0..20).flatMap { count -> (0..count).map { count to it } }) { (count, first) ->
            Lists.binarySearch(count) { it >= first } == first
        }
    }

    @Test
    fun spatialGridReturnsEveryNearbyPointOnce() {
        checkProperty(100, seed = 1, generate = {
            val dimensions = nextInt(1, 4)
            val cellSize = nextDouble(0.1, 3.0).toFloat()
            val point = { List(dimensions) { edgeFloat(-5f, 5f) } }
            Triple(List(nextInt(0, 30)) { point() }, cellSize, point())
        }) { (points, cellSize, query) ->
            val candidates = SpatialGrid(points, cellSize).getCandidates(query)
            val nearby = points.indices.filter { i ->
                query.indices.all { abs(points[i][it] - query[it]) <= cellSize }
            }
            candidates.toSet().size == candidates.size && candidates.containsAll(nearby)
        }
    }

    @Test
    fun simplifiedPathStaysWithinEpsilon() {
        checkProperty(50, seed = 1, generate = {
            val points = List(nextInt(0, 30)) { it to edgeInt(-10..10) }
            points to nextInt(0, 8).toFloat()
        }) { (points, epsilon) ->
            // Vertical distance from the line through the endpoints
            val distance = { p: Pair<Int, Int>, a: Pair<Int, Int>, b: Pair<Int, Int> ->
                val t = (p.first - a.first).toFloat() / (b.first - a.first)
                p.second - (a.second + t * (b.second - a.second))
            }
            val result = RDPFilter(epsilon, distance).filter(points)
            val endpointsKept = result.firstOrNull() == points.firstOrNull() &&
                result.lastOrNull() == points.lastOrNull()
            val isOrderedSubset = result == points.filter { it in result }
            endpointsKept && isOrderedSubset && result.zipWithNext().all { (a, b) ->
                points.filter { it.first > a.first && it.first < b.first }
                    .all { abs(distance(it, a, b)) <= epsilon }
            }
        }
    }
}
