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

/**
 * Buffers, filters, ranges, and searches over lists.
 * Generated: every short sequence of operations, longer random ones, small integer ranges, and point sets.
 */
class CollectionPropertyTest {

    private data class Reorder(val data: List<Int>, val indices: List<Int>)

    private data class Search(val points: List<List<Float>>, val cellSize: Float, val query: List<Float>) {
        // Within a cell of the query on every axis
        fun isNearby(point: List<Float>) = query.indices.all { abs(point[it] - query[it]) <= cellSize }
    }

    private data class Path(val points: List<Pair<Int, Int>>, val epsilon: Float) {
        val simplified get() = RDPFilter(epsilon, ::distance).filter(points)

        // Vertical distance from the line through the endpoints
        fun distance(p: Pair<Int, Int>, a: Pair<Int, Int>, b: Pair<Int, Int>): Float {
            val t = (p.first - a.first).toFloat() / (b.first - a.first)
            return p.second - (a.second + t * (b.second - a.second))
        }
    }

    // Every range with integer endpoints from 0 to size
    private fun ranges(size: Int) = (0..size).flatMap { start -> (start..size).map { Range(start, it) } }

    // Few distinct values, so that there are duplicates
    private fun Random.reorder(): Reorder {
        val data = List(nextInt(0, 12)) { nextInt(5) }
        return Reorder(data, data.indices.shuffled(this))
    }

    // Points in 1 to 3 dimensions
    private fun Random.search(): Search {
        val dimensions = nextInt(1, 4)
        val cellSize = nextDouble(0.1, 3.0).toFloat()
        val point = { List(dimensions) { edgeFloat(-5f, 5f) } }
        return Search(List(nextInt(0, 30)) { point() }, cellSize, point())
    }

    // A path with one point at each x
    private fun Random.path(): Path {
        return Path(List(nextInt(0, 30)) { it to edgeInt(-10..10) }, nextInt(0, 8).toFloat())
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
    fun `a ring buffer keeps the most recent values`() {
        verifyForAll(0..5) { capacity ->
            checkStateMachine(
                iterations = 10,
                model = { ArrayDeque<Int>() },
                system = { RingBuffer<Int>(capacity) },
                generate = { if (nextInt(10) == 0) null else edgeInt() }
            ) { model, buffer, value -> applyToRingBuffer(capacity, model, buffer, value) }
            true
        }
    }

    @Test
    fun `a ring buffer keeps the most recent values of every short sequence`() {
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

    @Test
    fun `the median filter returns the median of its window`() {
        verifyForAll(1..6) { size ->
            checkStateMachine(
                iterations = 10,
                model = { mutableListOf<Float>() },
                system = { MedianFilter(size) },
                generate = { edgeInt(-20..20).toFloat() }
            ) { window, filter, value -> applyToMedianFilter(size, window, filter, value) }
            true
        }
    }

    @Test
    fun `the median filter returns the median of every short sequence`() {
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

    // Every range is compared to every set of up to 2 ordered ranges which don't overlap
    @Test
    fun `range gaps are exactly the uncovered parts`() {
        val ranges = ranges(6)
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
    fun `a range intersection contains exactly the common values`() {
        verifyForAll(ranges(5), ranges(5)) { a, b ->
            val common = (0..5).filter { it in a && it in b }
            val intersection = a.intersection(b)
            common == (0..5).filter { intersection != null && it in intersection }
        }
    }

    @Test
    fun `reordering can be inverted`() {
        checkProperty(50, generate = { reorder() }) { (data, indices) ->
            Lists.reorder(Lists.reorder(data, indices), indices, inverse = true) == data
        }
    }

    @Test
    fun `reordering by the sort indices sorts the list`() {
        checkProperty(50, generate = { reorder() }) { (data, _) ->
            Lists.reorder(data, Lists.sortIndices(data)) == data.sorted() &&
                Lists.reorder(data, Lists.sortIndicesDescending(data)) == data.sortedDescending()
        }
    }

    @Test
    fun `binary search finds the first match`() {
        verifyForAll((0..20).flatMap { count -> (0..count).map { count to it } }) { (count, first) ->
            Lists.binarySearch(count) { it >= first } == first
        }
    }

    @Test
    fun `a spatial grid returns every nearby point`() {
        checkProperty(100, generate = { search() }) { search ->
            val candidates = SpatialGrid(search.points, search.cellSize).getCandidates(search.query)
            candidates.containsAll(search.points.indices.filter { search.isNearby(search.points[it]) })
        }
    }

    @Test
    fun `a spatial grid returns each point at most once`() {
        checkProperty(100, generate = { search() }) { search ->
            val candidates = SpatialGrid(search.points, search.cellSize).getCandidates(search.query)
            candidates.toSet().size == candidates.size
        }
    }

    @Test
    fun `a simplified path keeps its endpoints`() {
        checkProperty(50, generate = { path() }) { path ->
            val result = path.simplified
            result.firstOrNull() == path.points.firstOrNull() && result.lastOrNull() == path.points.lastOrNull()
        }
    }

    @Test
    fun `a simplified path only removes points`() {
        checkProperty(50, generate = { path() }) { path ->
            val result = path.simplified
            result == path.points.filter { it in result }
        }
    }

    @Test
    fun `removed points are within epsilon of the simplified path`() {
        checkProperty(50, generate = { path() }) { path ->
            path.simplified.zipWithNext().all { (a, b) ->
                path.points.filter { it.first > a.first && it.first < b.first }
                    .all { abs(path.distance(it, a, b)) <= path.epsilon }
            }
        }
    }
}
