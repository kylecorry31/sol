package com.kylecorry.sol.math.filters

import com.kylecorry.sol.math.Vector2
import com.kylecorry.sol.math.geometry.Geometry
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * The Ramer–Douglas–Peucker path simplification algorithm
 * Adapted from https://www.youtube.com/watch?v=nSYw9GrakjY
 */
class RDPFilter<T>(
    private val epsilon: Float,
    private val crossTrackDistance: (point: T, start: T, end: T) -> Float
) {

    fun filter(points: List<T>): List<T> {
        if (points.size < 2) {
            return points
        }

        val keep = select(points.size) { start, end -> findFurthest(start, end, points) }
        val size = points.size
        val filtered = ArrayList<T>(keep.count { it })
        for (i in 0..<size) {
            if (keep[i]) {
                filtered.add(points[i])
            }
        }

        return filtered
    }

    private fun findFurthest(startIndex: Int, endIndex: Int, allPoints: List<T>): Int {
        if (endIndex - startIndex < 2) {
            return -1
        }

        var maxDistance = epsilon
        var maxIndex = -1
        val start = allPoints[startIndex]
        val end = allPoints[endIndex]

        for (i in (startIndex + 1)..<endIndex) {
            val distance = abs(crossTrackDistance(allPoints[i], start, end))
            if (distance > maxDistance) {
                maxDistance = distance
                maxIndex = i
            }
        }

        return maxIndex
    }

    companion object {
        /** Indices retained by perpendicular distance to the infinite line through each segment. */
        fun filterIndices(points: List<Vector2>, epsilon: Float): IntArray {
            if (points.size < 2) return IntArray(points.size) { it }
            val keep = select(points.size) { start, end ->
                val a = points[start]
                val b = points[end]
                val dx = b.x - a.x
                val dy = b.y - a.y
                val length = sqrt(dx * dx + dy * dy)
                var maxDistance = epsilon
                var furthest = -1
                for (i in start + 1 until end) {
                    val point = points[i]
                    val distance = if (a == b) {
                        point.distanceTo(a)
                    } else {
                        Geometry.pointLineDistance(point, a, dx, dy, length)
                    }
                    if (distance > maxDistance) {
                        maxDistance = distance
                        furthest = i
                    }
                }
                furthest
            }
            val indices = IntArray(keep.count { it })
            var index = 0
            for (i in keep.indices) {
                if (keep[i]) indices[index++] = i
            }
            return indices
        }

        private inline fun select(size: Int, furthest: (Int, Int) -> Int): BooleanArray {
            val lastIndex = size - 1
            val keep = BooleanArray(size)
            keep[0] = true
            keep[lastIndex] = true

            // WHY: Pending segments have disjoint edges and span at least two edges each.
            val pendingSegments = IntArray(size)
            var pendingSize = 0
            pendingSegments[pendingSize++] = 0
            pendingSegments[pendingSize++] = lastIndex

            while (pendingSize > 0) {
                val endIndex = pendingSegments[--pendingSize]
                val startIndex = pendingSegments[--pendingSize]
                val nextIndex = furthest(startIndex, endIndex)
                if (nextIndex != -1) {
                    keep[nextIndex] = true
                    if (nextIndex + 1 < endIndex) {
                        pendingSegments[pendingSize++] = nextIndex
                        pendingSegments[pendingSize++] = endIndex
                    }
                    if (startIndex + 1 < nextIndex) {
                        pendingSegments[pendingSize++] = startIndex
                        pendingSegments[pendingSize++] = nextIndex
                    }
                }
            }

            return keep
        }
    }
}
