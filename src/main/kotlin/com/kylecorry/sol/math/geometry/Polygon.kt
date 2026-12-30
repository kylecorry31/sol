package com.kylecorry.sol.math.geometry

import com.kylecorry.sol.math.Vector2
import com.kylecorry.sol.math.arithmetic.Arithmetic
import com.kylecorry.sol.math.statistics.Statistics
import kotlin.math.absoluteValue
import kotlin.math.atan2

data class Polygon(val vertices: List<Vector2>) {
    val edges: List<Line>
        get() {
            val edges = mutableListOf<Line>()
            for (i in vertices.indices) {
                val start = vertices[i]
                val end = vertices[getIndex(i + 1)]
                edges.add(Line(start, end))
            }
            return edges
        }

    fun area(): Float {
        return signedArea().absoluteValue
    }

    fun signedArea(): Float {
        var area2 = 0.0
        forEachSide { x1, y1, x2, y2 ->
            area2 += x1 * y2 - x2 * y1
        }
        return (area2 / 2).toFloat()
    }

    fun centroid(): Vector2 {
        var cx = 0.0
        var cy = 0.0
        var area2 = 0.0
        forEachSide { x1, y1, x2, y2 ->
            val cross = x1 * y2 - x2 * y1
            area2 += cross
            cx += (x1 + x2) * cross
            cy += (y1 + y2) * cross
        }
        val origin = vertices.firstOrNull() ?: Vector2.zero
        val area = area2 / 2
        if (Arithmetic.isZero(area.toFloat())) {
            return origin
        }

        return Vector2((origin.x + cx / (6 * area)).toFloat(), (origin.y + cy / (6 * area)).toFloat())
    }

    /**
     * The coordinates are relative to the first vertex, so that precision isn't lost far from the origin
     */
    private inline fun forEachSide(action: (x1: Double, y1: Double, x2: Double, y2: Double) -> Unit) {
        val origin = vertices.firstOrNull() ?: return
        for (i in vertices.indices) {
            val start = vertices[i]
            val end = vertices[getIndex(i + 1)]
            action(
                start.x.toDouble() - origin.x,
                start.y.toDouble() - origin.y,
                end.x.toDouble() - origin.x,
                end.y.toDouble() - origin.y
            )
        }
    }

    fun isConvex(): Boolean {
        var isPositive: Boolean? = null

        for (i in vertices.indices) {
            val a = vertices[i]
            val b = vertices[getIndex(i + 1)]
            val c = vertices[getIndex(i + 2)]
            val cross = (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x)
            if (Arithmetic.isZero(cross)) {
                return false
            }

            if (isPositive == null) {
                isPositive = cross > 0f
            } else if (isPositive != cross > 0f) {
                return false
            }
        }

        return true
    }

    private fun getIndex(i: Int): Int {
        return i % vertices.size
    }

    companion object {
        fun connectCounterClockwise(points: List<Vector2>): Polygon {
            val centerX = Statistics.mean(points.map { it.x })
            val centerY = Statistics.mean(points.map { it.y })
            val ordered = points.sortedBy {
                atan2(it.y - centerY, it.x - centerX)
            }
            return Polygon(ordered)
        }
    }
}
