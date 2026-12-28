package com.kylecorry.sol.science.geography.projections

import com.kylecorry.sol.science.geology.CoordinateBounds
import com.kylecorry.sol.units.Coordinate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** A rectangular view centered on the projection, with azimuth in degrees. */
class OrthographicViewport(private val globe: OrthographicProjection, azimuth: Float = 0f) {
    private val center = globe.center
    private val cx = globe.centerPixel.x
    private val cy = globe.centerPixel.y
    private val radius = globe.radius
    private val lat = Math.toRadians(center.latitude)
    private val c = cos(lat)
    private val s = sin(lat)
    private val cornerDistance = hypot(cx.toDouble(), cy.toDouble())

    private val localView = azimuth == 0f && cornerDistance < radius * c

    val nearlyFlat = localView && cornerDistance < radius * c * 0.02

    val bounds: CoordinateBounds by lazy { calculateBounds() }

    /** Areas which together cover everything visible, some of which may extend past the view. */
    val visibleRegions: List<CoordinateBounds> by lazy {
        if (nearlyFlat) listOf(bounds) else mergeRows((0 until GRID_ROWS).map(::getVisibleRuns))
    }

    private fun calculateBounds(): CoordinateBounds {
        if (localView) {
            val x = cx / radius
            val y = cy / radius
            val corner = sqrt(1 - x*x - y*y)
            val mid = sqrt(1 - y*y)
            val span = Math.toDegrees(atan2(x, corner * c - y * abs(s)))
            val north = asin(y * c + max(mid * s, corner * s))
            val south = asin(-y * c + min(mid * s, corner * s))
            return CoordinateBounds(
                Math.toDegrees(north),
                Coordinate.toLongitude(center.longitude + span),
                Math.toDegrees(south),
                Coordinate.toLongitude(center.longitude - span)
            )
        }
        val angle = asin((hypot(cx, cy) / radius).coerceAtMost(1.0))
        val delta = Math.toDegrees(angle)
        val full = abs(lat) + angle >= PI / 2
        val span = if (full) 180.0 else Math.toDegrees(asin(sin(angle) / c))
        return CoordinateBounds(
            min(90.0, center.latitude + delta),
            if (full) 180.0 else Coordinate.toLongitude(center.longitude + span),
            max(-90.0, center.latitude - delta),
            if (full) -180.0 else Coordinate.toLongitude(center.longitude - span)
        )
    }

    private val rotation = Math.toRadians(azimuth.toDouble())
    private val cr = cos(rotation)
    private val sr = sin(rotation)
    fun isVisible(location: Coordinate): Boolean {
        val p = globe.point(location)
        return p.z >= 0 && abs(p.x * cr - p.y * sr) * radius <= cx &&
            abs(p.y * cr + p.x * sr) * radius <= cy
    }

    private inner class Plane(east: Double, north: Double, forward: Double, val limit: Double) {
        val vertical = north * c + forward * s
        private val horizontal = forward * c - north * s
        val length = hypot(horizontal, east)
        val longitude = Math.toDegrees(atan2(east, horizontal)) + center.longitude
    }

    private val planes = buildList {
        add(Plane(0.0, 0.0, 1.0, 0.0))
        if (radius > cx) {
            add(Plane(cr, -sr, 0.0, -cx / radius))
            add(Plane(-cr, sr, 0.0, -cx / radius))
        }
        if (radius > cy) {
            add(Plane(sr, cr, 0.0, -cy / radius))
            add(Plane(-sr, -cr, 0.0, -cy / radius))
        }
    }

    fun intersects(area: CoordinateBounds): Boolean {
        return area.south <= bounds.north && area.north >= bounds.south && isInsidePlanes(area)
    }

    /**
     * Determines if any great circle path between points in the area may be visible.
     * @param area the bounds of the points in the path
     */
    fun intersectsPath(area: CoordinateBounds): Boolean {
        val width = area.widthDegrees()
        return when {
            intersects(area) || width >= 180.0 -> true
            width == 0.0 -> false
            // WHY: The great circle between two points on the same latitude bows toward the pole.
            else -> intersects(
                area.copy(
                    north = if (area.north > 0) getGreatCirclePeak(area.north, width) else area.north,
                    south = if (area.south < 0) getGreatCirclePeak(area.south, width) else area.south
                )
            )
        }
    }

    private fun getGreatCirclePeak(latitude: Double, longitudeSpan: Double): Double {
        val angle = Math.toRadians(latitude)
        return Math.toDegrees(atan2(sin(angle), cos(angle) * cos(Math.toRadians(longitudeSpan / 2))))
    }

    private fun isInsidePlanes(area: CoordinateBounds): Boolean {
        val north = Math.toRadians(area.north)
        val south = Math.toRadians(area.south)
        val halfSpan = area.widthDegrees() / 2
        val middle = area.west + halfSpan
        val sn = sin(north)
        val cn = cos(north)
        val ss = sin(south)
        val cs = cos(south)
        for (plane in planes) {
            val delta = abs(Coordinate.toLongitude(middle - plane.longitude))
            val b = plane.length * cos(Math.toRadians(max(0.0, delta - halfSpan)))
            val a = plane.vertical
            val threshold = plane.limit - 1e-12
            if (a * sn + b * cn >= threshold || a * ss + b * cs >= threshold) continue
            if (b <= 0 || atan2(a, b) !in south..north) return false
        }
        return true
    }

    private fun getVisibleRuns(row: Int): List<CoordinateBounds> {
        val runs = mutableListOf<CoordinateBounds>()
        var isRunOpen = false
        for (column in 0 until GRID_COLUMNS) {
            val cell = getCell(row, column)
            val isCellVisible = intersects(cell)
            when {
                isCellVisible && isRunOpen -> runs[runs.lastIndex] = runs.last().copy(east = cell.east)
                isCellVisible -> runs.add(cell)
            }
            isRunOpen = isCellVisible
        }
        return runs
    }

    private fun getCell(row: Int, column: Int): CoordinateBounds {
        val cellHeight = bounds.heightDegrees() / GRID_ROWS
        return CoordinateBounds(
            bounds.north - row * cellHeight,
            getColumnEdge(column + 1),
            bounds.north - (row + 1) * cellHeight,
            getColumnEdge(column)
        )
    }

    private fun getColumnEdge(column: Int): Double {
        if (column == GRID_COLUMNS) return bounds.east
        return Coordinate.toLongitude(bounds.west + column * bounds.widthDegrees() / GRID_COLUMNS)
    }

    private fun mergeRows(rows: List<List<CoordinateBounds>>): List<CoordinateBounds> {
        val merged = mutableListOf<CoordinateBounds>()
        for (run in rows.flatten()) {
            val above = merged.indexOfLast { it.south == run.north && it.east == run.east && it.west == run.west }
            if (above < 0) merged.add(run) else merged[above] = merged[above].copy(south = run.south)
        }
        return merged
    }

    private companion object {
        const val GRID_COLUMNS = 32
        const val GRID_ROWS = 16
    }
}
