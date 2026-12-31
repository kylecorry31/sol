package com.kylecorry.sol.science.geography

import com.kylecorry.sol.math.MathExtensions.real
import com.kylecorry.sol.math.MathExtensions.toDegrees
import com.kylecorry.sol.math.MathExtensions.toRadians
import com.kylecorry.sol.math.Vector3
import com.kylecorry.sol.math.Vector3Precise
import com.kylecorry.sol.math.arithmetic.Arithmetic
import com.kylecorry.sol.math.arithmetic.Arithmetic.clamp
import com.kylecorry.sol.math.arithmetic.Arithmetic.square
import com.kylecorry.sol.math.arithmetic.Arithmetic.wrap
import com.kylecorry.sol.math.optimization.LeastSquaresOptimizer
import com.kylecorry.sol.math.trigonometry.Trigonometry
import com.kylecorry.sol.math.trigonometry.Trigonometry.cosDegrees
import com.kylecorry.sol.math.trigonometry.Trigonometry.sinDegrees
import com.kylecorry.sol.science.geology.CoordinateBounds
import com.kylecorry.sol.science.geology.Geofence
import com.kylecorry.sol.science.geology.IGeoArea
import com.kylecorry.sol.science.geology.NavigationVector
import com.kylecorry.sol.science.geology.ReferenceEllipsoid
import com.kylecorry.sol.science.geology.Region
import com.kylecorry.sol.units.Bearing
import com.kylecorry.sol.units.Coordinate
import com.kylecorry.sol.units.Distance
import com.kylecorry.sol.units.DistanceUnits
import com.kylecorry.sol.units.Location
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.absoluteValue
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

object Geography {

    private const val EARTH_AVERAGE_RADIUS = 6371.2e3
    private const val CENTER_TOLERANCE = 1e-9

    /**
     * Converts a geographic coordinate to an ENU coordinate.
     * @param reference The reference location
     * @param destination The destination location
     * @return The ENU coordinate
     */
    fun toENU(
        reference: Location,
        destination: Location
    ): Vector3 {
        val bearing = reference.coordinate.bearingTo(destination.coordinate).value
        val distance = reference.horizontalDistanceTo(destination)
        val elevationAngle = reference.inclinationTo(destination)
        return toENU(bearing, elevationAngle, distance)
    }

    /**
     * Converts a spherical coordinate to a cartesian coordinate in the East-North-Up (ENU) coordinate system.
     * @param bearing The azimuth in degrees (positive is clockwise from north)
     * @param elevation The elevation in degrees (positive is up)
     * @param distance The distance in meters
     * @return The ENU coordinate
     */
    fun toENU(
        bearing: Float,
        elevation: Float,
        distance: Float
    ): Vector3 {
        return Trigonometry.toEastNorthUpVector(bearing, elevation, distance)
    }

    /**
     * Calculates the bearing from an ENU coordinate.
     * @param enu The ENU coordinate
     * @return The bearing (positive is clockwise from north)
     */
    fun getBearingFromENU(enu: Vector3): Bearing {
        return Bearing.from(atan2(enu.x, enu.y).toDegrees().real(0f))
    }

    /**
     * Calculates the elevation from an ENU coordinate.
     * @param enu The ENU coordinate
     * @return The elevation in degrees (positive is up)
     */
    fun getElevationFromENU(enu: Vector3): Float {
        return asin(enu.z / enu.magnitude()).toDegrees().real(0f)
    }

    /**
     * Calculates the distance from an ENU coordinate.
     * @param enu The ENU coordinate
     * @return The distance in the units of the ENU coordinate
     */
    fun getDistanceFromENU(enu: Vector3): Float {
        return enu.magnitude()
    }

    /**
     * Calculates the ECEF coordinate from a geographic coordinate.
     * @param location The geographic coordinate (elevation needs to be above WGS84 ellipsoid)
     * @return The ECEF coordinate in meters
     */
    fun getECEF(location: Location): Vector3 {
        val lat = location.coordinate.latitude.toRadians()
        val lon = location.coordinate.longitude.toRadians()
        val a = ReferenceEllipsoid.wgs84.a
        val b = ReferenceEllipsoid.wgs84.b
        val e = sqrt(1 - square(b) / square(a))
        val n = a / sqrt(1 - square(e) * square(sin(lat)))
        val x = (n + location.elevation.meters().value) * cos(lat) * cos(lon)
        val y = (n + location.elevation.meters().value) * cos(lat) * sin(lon)
        val z = (n * (1 - square(e)) + location.elevation.meters().value) * sin(lat)
        return Vector3(x.toFloat(), y.toFloat(), z.toFloat())
    }

    /**
     * Calculates the geographic coordinate from an ECEF coordinate.
     * @param ecef The ECEF coordinate in meters
     * @return The geographic coordinate
     */
    fun getLocationFromECEF(ecef: Vector3): Location {
        val x = ecef.x.toDouble()
        val y = ecef.y.toDouble()
        val z = ecef.z.toDouble()
        val a = ReferenceEllipsoid.wgs84.a
        val b = ReferenceEllipsoid.wgs84.b
        val eSquared = 1 - square(b) / square(a)
        val secondESquared = eSquared / (1 - eSquared)
        val p = sqrt(square(x) + square(y))
        val theta = atan2(z * a, p * b)
        val lon = atan2(y, x)
        val lat = atan2(
            z + secondESquared * b * sin(theta).pow(3),
            p - eSquared * a * cos(theta).pow(3)
        )
        val alt = p * cos(lat) + z * sin(lat) - a * sqrt(1 - eSquared * square(sin(lat)))
        return Location(
            Coordinate(lat.toDegrees(), lon.toDegrees()),
            Distance.meters(alt.toFloat())
        )
    }

    /**
     * The center of the points on the globe, which is the direction of the average of their positions from the center
     * of the Earth. Unlike averaging latitudes and longitudes, this works across the antimeridian and the poles.
     * @return the center, or null if there are no points or they balance out (ex. two points on opposite sides of
     * the globe)
     */
    fun getCenter(points: List<Coordinate>): Coordinate? {
        var x = 0.0
        var y = 0.0
        var z = 0.0
        for (point in points) {
            x += cosDegrees(point.latitude) * cosDegrees(point.longitude)
            y += cosDegrees(point.latitude) * sinDegrees(point.longitude)
            z += sinDegrees(point.latitude)
        }
        val horizontal = hypot(x, y)
        return if (hypot(horizontal, z) <= CENTER_TOLERANCE * points.size) {
            null
        } else {
            Coordinate(atan2(z, horizontal).toDegrees(), atan2(y, x).toDegrees())
        }
    }

    fun trilaterate(
        readings: List<Geofence>,
        isWeighted: Boolean = false,
        calculateBias: Boolean = false
    ): TrilaterationResult {
        if (readings.size < 2) {
            return TrilaterationResult(readings.firstOrNull()?.center?.let { listOf(it) }.orEmpty())
        }

        // There are 2 possible solutions for 2 readings
        if (readings.size == 2) {
            return TrilaterationResult(trilaterate2(readings))
        }

        val optimizer = LeastSquaresOptimizer()
        val distanceFn = { point: List<Float>, guess: List<Float> ->
            Coordinate(point[0].toDouble(), point[1].toDouble()).degreesBetween(
                Coordinate(
                    guess[0].toDouble(),
                    guess[1].toDouble()
                )
            )
        }

        val distanceFnWithCorrection = { point: List<Float>, guess: List<Float> ->
            distanceFn(point, guess) + if (calculateBias) guess[2] else 0f
        }

        val weightingFn = { index: Int, point: List<Float>, error: Float ->
            if (isWeighted) {
                1f / (error * error + 1)
            } else {
                1f
            }
        }

        val errors = readings.map { it.radius.convertTo(DistanceUnits.NauticalMiles).value / 60f }

        val result = try {
            optimizer.optimize(
                readings.map {
                    listOf(
                        it.center.latitude.toFloat(),
                        it.center.longitude.toFloat()
                    ) + if (calculateBias) listOf(0f) else emptyList()
                },
                errors,
                maxIterations = 200,
                initialValue = getInitialGuess(readings, calculateBias),
                dampingFactor = 1f,
                tolerance = 0.000001f,
                weightingFn = weightingFn,
                distanceFn = distanceFnWithCorrection,
                jacobianFn = { index, point, guess ->
                    val distance = distanceFn(point, guess)
                    val location = Coordinate(guess[0].toDouble(), guess[1].toDouble())
                    val bearing = location.bearingTo(Coordinate(point[0].toDouble(), point[1].toDouble()), false)
                    point.indices.map { j ->
                        if (j >= 2) {
                            1f
                        } else if (distance == 0f) {
                            0f
                        } else {
                            getDistanceSlope(location, bearing, j == 0) * weightingFn(index, point, errors[index])
                        }
                    }
                }
            )
        } catch (_: IllegalStateException) {
            return TrilaterationResult(emptyList())
        }

        if (result.any { !it.isFinite() }) {
            return TrilaterationResult(emptyList())
        }

        return TrilaterationResult(
            listOf(
                Coordinate(
                    result[0].toDouble(),
                    Coordinate.toLongitude(result[1].toDouble())
                )
            ), if (calculateBias) result[2] else null
        )
    }

    /**
     * How much the angle to a point changes per degree the location moves. Moving a degree of longitude covers
     * less distance closer to the poles.
     * @param bearing the bearing from the location to the point
     * @param isLatitude true if the location moves north, otherwise it moves east
     */
    private fun getDistanceSlope(location: Coordinate, bearing: Bearing, isLatitude: Boolean): Float {
        val slope = if (isLatitude) {
            -cosDegrees(bearing.value.toDouble())
        } else {
            -sinDegrees(bearing.value.toDouble()) * cosDegrees(location.latitude)
        }
        return slope.toFloat()
    }

    private fun getInitialGuess(readings: List<Geofence>, calculateBias: Boolean): List<Float> {
        val center = getCenter(readings.map { it.center }) ?: readings.first().center
        val location = listOf(center.latitude.toFloat(), center.longitude.toFloat())
        return if (calculateBias) location + 0f else location
    }

    private fun trilaterate2(readings: List<Geofence>): List<Coordinate> {
        val scale = 1000.0
        val cartesianPoints = readings.map {
            listOf(
                cos(it.center.longitude.toRadians()) * cos(it.center.latitude.toRadians()) * scale,
                sin(it.center.longitude.toRadians()) * cos(it.center.latitude.toRadians()) * scale,
                sin(it.center.latitude.toRadians()) * scale
            )
        }

        val radii = readings.map { (it.radius.convertTo(DistanceUnits.NauticalMiles).value / 60f).toRadians() }

        val x1 = Vector3Precise.from(cartesianPoints[0].toDoubleArray())
        val x2 = Vector3Precise.from(cartesianPoints[1].toDoubleArray())
        val q = x1.dot(x2) / square(scale)
        val denominator = 1 - q * q
        if (abs(denominator) < 1e-12) {
            return emptyList()
        }

        val a = (cos(radii[0]) - cos(radii[1]) * q) / denominator
        val b = (cos(radii[1]) - cos(radii[0]) * q) / denominator
        val n = x1.cross(x2)
        val nDot = n.dot(n)
        if (abs(nDot) < 1e-12) {
            return emptyList()
        }

        val x0 = x1.times(a) + x2.times(b)
        val discriminant = (square(scale) - x0.dot(x0)) / nDot
        if (!discriminant.isFinite() || discriminant < 0) {
            return emptyList()
        }

        val t = sqrt(discriminant)

        val p1 = (x0 + n.times(t)).times(1 / scale)
        val p2 = (x0 - n.times(t)).times(1 / scale)

        val latitude1 = (atan2(p1.z, sqrt(square(p1.x) + square(p1.y)))).toDegrees()
        val longitude1 = (atan2(p1.y, p1.x)).toDegrees()

        val latitude2 = (atan2(p2.z, sqrt(square(p2.x) + square(p2.y)))).toDegrees()
        val longitude2 = (atan2(p2.y, p2.x)).toDegrees()

        val firstPointIsFinite = latitude1.isFinite() && longitude1.isFinite()
        val secondPointIsFinite = latitude2.isFinite() && longitude2.isFinite()

        if (!firstPointIsFinite || !secondPointIsFinite) {
            return emptyList()
        }

        return listOf(Coordinate(latitude1, longitude1), Coordinate(latitude2, longitude2))
    }

    /**
     * Computes the distance and bearing between two locations using the Vincenty formula.
     *
     * Based on http://www.ngs.noaa.gov/PUBS_LIB/inverse.pdf using the "Inverse Formula" (section 4).
     * Originally from the Android Open Source Project (Apache 2.0), modified by Kyle Corry in 2021.
     *
     * @return a 3 element float array of the following
     * [distance (m), initial bearing (true north), final bearing (true north)]
     */
    fun vincenty(
        location1: Coordinate,
        location2: Coordinate
    ): FloatArray {
        val results = FloatArray(3)
        vincenty(location1, location2, bearingOnly = false, results)
        return results
    }

    internal fun vincenty(
        location1: Coordinate,
        location2: Coordinate,
        bearingOnly: Boolean,
        results: FloatArray? = null
    ): Float {
        val lat1 = location1.latitude
        val lat2 = location2.latitude
        val L = longitudeDifference(location2.longitude - location1.longitude).toRadians()
        if (abs(lat1) == abs(lat2)) {
            symmetricVincentyRoute(lat1, lat2, L) { distance, initial, final ->
                if (results != null) {
                    results[0] = distance
                    results[1] = initial
                    results[2] = final
                }
                return if (bearingOnly) initial else distance
            }
        }
        return solveVincenty(L, lat1, lat2, bearingOnly, results)
    }

    private fun solveVincenty(
        longitude: Double, lat1: Double, lat2: Double, bearingOnly: Boolean, results: FloatArray?
    ): Float {
        val f = ReferenceEllipsoid.wgs84.flattening
        val tanU1 = (1.0 - f) * tan(lat1.toRadians())
        val tanU2 = (1.0 - f) * tan(lat2.toRadians())
        val cosU1 = 1.0 / sqrt(1.0 + tanU1 * tanU1)
        val cosU2 = 1.0 / sqrt(1.0 + tanU2 * tanU2)
        val sinU1 = tanU1 * cosU1
        val sinU2 = tanU2 * cosU2
        val cosU1cosU2 = cosU1 * cosU2
        val sinU1sinU2 = sinU1 * sinU2
        // WHY: The local east-west scale gives a closer initial longitude on short routes.
        var lambda = if (abs(longitude) < 0.01) longitude / sqrt(1 - f * (2 - f) * cosU1cosU2) else longitude
        val direction = sign(longitude)
        var lower = abs(longitude)
        var upper = PI
        var previousLambda = 0.0
        var previousDelta = 0.0
        val maxIterations = 20
        val bisectionIterations = 50
        var iteration = 0
        while (true) {
            iteration++
            val lambdaOrig = lambda
            val cosLambda = cos(lambda)
            val sinLambda = sin(lambda)
            val t1 = cosU2 * sinLambda
            val t2 = cosU1 * sinU2 - sinU1 * cosU2 * cosLambda
            val sinSqSigma = t1 * t1 + t2 * t2 // (14)
            val sinSigma = sqrt(sinSqSigma)
            val cosSigma = sinU1sinU2 + cosU1cosU2 * cosLambda // (15)
            val sigma = atan2(sinSigma, cosSigma) // (16)
            val sinAlpha = if (sinSigma == 0.0) 0.0 else cosU1cosU2 * sinLambda / sinSigma // (17)
            val cosSqAlpha = 1.0 - sinAlpha * sinAlpha
            val cos2SM =
                if (cosSqAlpha == 0.0) 0.0 else cosSigma - 2.0 * sinU1sinU2 / cosSqAlpha // (18)
            lambda = longitude + longitudeCorrection(sinAlpha, sigma, sinSigma, cosSigma, cos2SM)
            val delta = lambda - lambdaOrig
            if (abs(delta) <= 1e-12 * abs(lambda) || iteration == maxIterations + bisectionIterations) {
                if (bearingOnly) return atan2(t1, t2).toFloat().toDegrees()
                val distance = vincentyDistance(cosSqAlpha, sigma, sinSigma, cosSigma, cos2SM)
                if (results != null) {
                    results[0] = distance
                    results[1] = atan2(t1, t2).toFloat().toDegrees()
                    results[2] = atan2(
                        cosU1 * sinLambda,
                        -sinU1 * cosU2 + cosU1 * sinU2 * cosLambda
                    ).toFloat().toDegrees()
                }
                return distance
            }

            // WHY: The secant step accelerates convergence but can overshoot near antipodes.
            if (iteration > 1) {
                lambda = lambdaOrig - delta * (lambdaOrig - previousLambda) / (delta - previousDelta)
            }
            previousLambda = lambdaOrig
            previousDelta = delta
            if (delta * longitude > 0) lower = abs(lambdaOrig) else upper = abs(lambdaOrig)
            if (iteration >= maxIterations || lambda * direction !in lower..upper) {
                lambda = direction * (lower + upper) / 2
            }
        }
    }

    /**
     * Computes the distance and bearing between two locations using the Haversine formula.
     * Adapted from https://www.movable-type.co.uk/scripts/latlong.html
     *
     * @return a 3 element float array of the following
     * [distance (m), initial bearing (true north), final bearing (true north)]
     */
    fun haversine(
        location1: Coordinate,
        location2: Coordinate,
        radius: Double = 6371.2e3
    ): FloatArray {
        val cos1 = cosDegrees(location1.latitude)
        val cos2 = cosDegrees(location2.latitude)
        val x1 = cos1 * sinDegrees(location2.latitude)
        val x2 = cos2 * sinDegrees(location1.latitude)
        val deltaLongitude = (location2.longitude - location1.longitude).toRadians()
        val sinDelta = sin(deltaLongitude)
        val cosDelta = cos(deltaLongitude)

        val distance = getGreatCircleDistance(location1, location2, radius, cos1, cos2)
        val initial = greatCircleBearing(sinDelta * cos2, x1 - x2 * cosDelta)
        val reverse = greatCircleBearing(-sinDelta * cos1, x2 - x1 * cosDelta)
        return floatArrayOf(distance, initial, Bearing.getBearing(reverse + 180))
    }

    internal fun getInitialGreatCircleBearing(from: Coordinate, to: Coordinate): Float {
        val deltaLongitude = (to.longitude - from.longitude).toRadians()
        val cosTo = cosDegrees(to.latitude)
        val x = cosDegrees(from.latitude) * sinDegrees(to.latitude) -
            sinDegrees(from.latitude) * cosTo * cos(deltaLongitude)
        return greatCircleBearing(sin(deltaLongitude) * cosTo, x)
    }

    private fun greatCircleBearing(y: Double, x: Double): Float {
        return Bearing.getBearing(atan2(y, x).toDegrees().toFloat())
    }

    internal fun getGreatCircleDistance(from: Coordinate, to: Coordinate, radius: Double): Float {
        return getGreatCircleDistance(from, to, radius, cosDegrees(from.latitude), cosDegrees(to.latitude))
    }

    fun containedByArea(coordinate: Coordinate, area: IGeoArea): Boolean {
        return area.contains(coordinate)
    }

    fun getRegion(coordinate: Coordinate): Region {
        return when {
            coordinate.latitude.absoluteValue >= 66.5 -> Region.Polar
            coordinate.latitude.absoluteValue >= 23.5 -> Region.Temperate
            else -> Region.Tropical
        }
    }

    fun getMapDistance(
        measurement: Distance,
        scaleFrom: Distance,
        scaleTo: Distance
    ): Distance {
        val scaledMeasurement = measurement.convertTo(scaleFrom.units)
        return Distance.from(
            scaleTo.value * scaledMeasurement.value / scaleFrom.value,
            scaleTo.units
        )
    }

    fun getMapDistance(measurement: Distance, ratioFrom: Float, ratioTo: Float): Distance {
        return Distance.from(ratioTo * measurement.value / ratioFrom, measurement.units)
    }

    fun getBounds(points: List<Coordinate>): CoordinateBounds {
        return CoordinateBounds.from(points)
    }

    /**
     * Triangulate a coordinate using two known coordinates and the bearings from the unknown
     * coordinate to the known coordinates.
     * Use this if you want to find your location by taking readings to two known locations.
     * @param referenceA The first known coordinate
     * @param selfToReferenceBearingA The bearing from the unknown coordinate to the first known coordinate (True North)
     * @param referenceB The second known coordinate
     * @param selfToReferenceBearingB The bearing from the unknown coordinate to the second known
     * coordinate (True North)
     * @return The triangulated coordinate, if possible
     */
    fun triangulateSelf(
        referenceA: Coordinate,
        selfToReferenceBearingA: Bearing,
        referenceB: Coordinate,
        selfToReferenceBearingB: Bearing
    ): Coordinate? {
        val deltaLat = referenceA.latitude - referenceB.latitude
        val deltaLng = referenceA.longitude - referenceB.longitude
        val angularDist = 2 * asin(
            sqrt(
                sinDegrees(deltaLat / 2) * sinDegrees(deltaLat / 2) + cosDegrees(referenceA.latitude) * cosDegrees(
                    referenceB.latitude
                ) * sinDegrees(deltaLng / 2) * sinDegrees(deltaLng / 2)
            )
        )

        if (Arithmetic.isZero((angularDist * EARTH_AVERAGE_RADIUS).toFloat())) {
            return null
        }

        // Rounding can push the cosines past 1 when the references are on the same meridian
        val initialBearing = acos(
            ((sinDegrees(referenceB.latitude) - sinDegrees(referenceA.latitude) * cos(angularDist)) / (sin(
                angularDist
            ) * cosDegrees(referenceA.latitude))).coerceIn(-1.0, 1.0)
        )
        val finalBearing = acos(
            ((sinDegrees(referenceA.latitude) - sinDegrees(referenceB.latitude) * cos(angularDist)) / (sin(
                angularDist
            ) * cosDegrees(referenceB.latitude))).coerceIn(-1.0, 1.0)
        )

        val a1: Double
        val a2: Double
        if (sinDegrees(referenceB.longitude - referenceA.longitude) > 0) {
            a1 = selfToReferenceBearingA.inverse().value.toDouble().toRadians() - initialBearing
            a2 = 2 * Math.PI - finalBearing - selfToReferenceBearingB.inverse().value.toDouble().toRadians()
        } else {
            a1 = selfToReferenceBearingA.inverse().value.toDouble().toRadians() - (2 * Math.PI - initialBearing)
            a2 = finalBearing - selfToReferenceBearingB.inverse().value.toDouble().toRadians()
        }

        if (sin(a1) == 0.0 && sin(a2) == 0.0) {
            return null
        }

        if (sin(a1) * sin(a2) < 0.0) {
            return null
        }

        val a3 = acos(-cos(a1) * cos(a2) + sin(a1) * sin(a2) * cos(angularDist))
        val angularDist13 = atan2(sin(angularDist) * sin(a1) * sin(a2), cos(a2) + cos(a1) * cos(a3))
        val angularDist23 = atan2(sin(angularDist) * sin(a1) * sin(a2), cos(a1) + cos(a2) * cos(a3))
        val p3Lat = asin(
            sinDegrees(referenceA.latitude) * cos(angularDist13) + cosDegrees(referenceA.latitude) * sin(
                angularDist13
            ) * cosDegrees(selfToReferenceBearingA.inverse().value.toDouble())
        )
        val deltaP3Long = atan2(
            sinDegrees(selfToReferenceBearingA.inverse().value.toDouble()) *
                    sin(angularDist13) * cosDegrees(referenceA.latitude),
            cos(angularDist13) - sinDegrees(referenceA.latitude) * sin(p3Lat)
        )
        val p3Lng = referenceA.longitude.toRadians() + deltaP3Long

        val normalizedLat = clamp(p3Lat.toDegrees(), -90.0, 90.0)
        val normalizedLng = wrap(p3Lng.toDegrees(), -180.0, 180.0)

        // The great circles also cross on the opposite side of the globe. If that point is closer to the references,
        // the bearings point away from each other.
        val isOppositeCloser = angularDist13 + angularDist23 > Math.PI

        if (isOppositeCloser || normalizedLat.isNaN() || normalizedLng.isNaN()) {
            return null
        }

        return Coordinate(normalizedLat, normalizedLng)
    }

    /**
     * Triangulate a coordinate using two known coordinates and the bearings from the known
     * coordinates to the unknown coordinate.
     * Use this if you want to find the location of a destination by taking readings at two known locations.
     * @param referenceA The first known coordinate
     * @param referenceAToDestinationBearing The bearing from the first known coordinate to the
     * unknown coordinate (True North)
     * @param referenceB The second known coordinate
     * @param referenceBToDestinationBearing The bearing from the second known coordinate to the
     * unknown coordinate (True North)
     * @return The triangulated coordinate, if possible
     */
    fun triangulateDestination(
        referenceA: Coordinate,
        referenceAToDestinationBearing: Bearing,
        referenceB: Coordinate,
        referenceBToDestinationBearing: Bearing
    ): Coordinate? {
        return triangulateSelf(
            referenceA,
            referenceAToDestinationBearing.inverse(),
            referenceB,
            referenceBToDestinationBearing.inverse()
        )
    }

    fun deadReckon(
        lastLocation: Coordinate,
        distanceTravelled: Float,
        bearingToLast: Bearing
    ): Coordinate {
        return lastLocation.plus(distanceTravelled.toDouble(), bearingToLast.inverse())
    }

    fun navigate(
        from: Coordinate,
        to: Coordinate,
        declination: Float = 0f,
        useTrueNorth: Boolean = true,
        highAccuracy: Boolean = true
    ): NavigationVector {
        val results = if (highAccuracy) {
            vincenty(from, to)
        } else {
            haversine(from, to, EARTH_AVERAGE_RADIUS)
        }

        val declinationAdjustment = if (useTrueNorth) {
            0f
        } else {
            -declination
        }

        return NavigationVector(
            Bearing.from(results[1]).withDeclination(declinationAdjustment),
            results[0]
        )
    }

    private inline fun <T> trackAngles(
        point: Coordinate,
        start: Coordinate,
        end: Coordinate,
        result: (Double, Float, Double) -> T
    ): T {
        val angle = getGreatCircleDistance(start, point, EARTH_AVERAGE_RADIUS) / EARTH_AVERAGE_RADIUS
        val delta = getInitialGreatCircleBearing(start, point).toRadians() -
            getInitialGreatCircleBearing(start, end).toRadians()
        return result(angle, delta, asin(sin(angle) * sin(delta)))
    }

    fun getCrossTrackDistance(
        point: Coordinate,
        start: Coordinate,
        end: Coordinate
    ): Distance {
        // Adapted from https://www.movable-type.co.uk/scripts/latlong.html
        if (point == start || point == end) {
            return Distance.meters(0f)
        }

        val crossTrackDistanceRadians = trackAngles(point, start, end) { _, _, cross -> cross }
        val crossTrackDistance = crossTrackDistanceRadians * EARTH_AVERAGE_RADIUS

        return Distance.meters(crossTrackDistance.toFloat())
    }

    fun getAlongTrackDistance(
        point: Coordinate,
        start: Coordinate,
        end: Coordinate
    ): Distance {

        if (point == start) {
            return Distance.meters(0f)
        }

        if (point == end) {
            return Distance.meters(start.distanceTo(end))
        }

        return trackAngles(point, start, end) { angle, delta, cross ->
            val radians = acos(cos(angle) / abs(cos(cross)))
            Distance.meters((radians * EARTH_AVERAGE_RADIUS * sign(cos(delta))).toFloat())
        }
    }

    fun getNearestPoint(
        point: Coordinate,
        start: Coordinate,
        end: Coordinate
    ): Coordinate {
        val alongTrack = getAlongTrackDistance(point, start, end)

        // The along track distance is undefined when the point is too far from the line
        if (alongTrack.value.isNaN()) {
            return if (point.distanceTo(start) <= point.distanceTo(end)) start else end
        }

        if (alongTrack.value < 0) {
            return start
        }

        val line = vincenty(start, end)
        if (alongTrack.value > line[0]) {
            return end
        }

        return start.plus(alongTrack, Bearing.from(line[1]))
    }

    fun destination(from: Coordinate, distance: Float, bearing: Bearing): Coordinate {
        return from.plus(distance.toDouble(), bearing)
    }

    fun getPathDistance(points: List<Coordinate>, highAccuracy: Boolean = true): Distance {
        if (points.size < 2) {
            return Distance.meters(0f)
        }

        var distance = 0f
        for (i in 0..<points.lastIndex) {
            distance += points[i].distanceTo(points[i + 1], highAccuracy)
        }

        return Distance.meters(distance)
    }

    fun getElevationGain(elevations: List<Distance>): Distance {
        var sum = 0f

        if (elevations.isEmpty()) {
            return Distance.meters(0f)
        }

        for (i in 1..<elevations.size) {
            val current = elevations[i].meters().value
            val last = elevations[i - 1].meters().value
            val change = current - last
            if (change > 0) {
                sum += change
            }
        }
        return Distance.meters(sum)
    }

    fun getElevationLoss(elevations: List<Distance>): Distance {
        var sum = 0f

        if (elevations.isEmpty()) {
            return Distance.meters(0f)
        }

        for (i in 1..<elevations.size) {
            val current = elevations[i].meters().value
            val last = elevations[i - 1].meters().value
            val change = current - last
            if (change < 0) {
                sum += change
            }
        }
        return Distance.meters(sum)
    }
}

private fun longitudeCorrection(
    sinAlpha: Double, sigma: Double, sinSigma: Double, cosSigma: Double, cos2SM: Double
): Double {
    val f = ReferenceEllipsoid.wgs84.flattening
    val cosSqAlpha = 1.0 - sinAlpha * sinAlpha
    val c = f / 16.0 * cosSqAlpha * (4.0 + f * (4.0 - 3.0 * cosSqAlpha))
    return (1.0 - c) * f * sinAlpha *
            (sigma + c * sinSigma * (cos2SM + c * cosSigma * (-1.0 + 2.0 * cos2SM * cos2SM)))
}

private fun longitudeDifference(delta: Double): Double {
    return when {
        delta > 180 -> delta - 360
        delta < -180 -> delta + 360
        else -> delta
    }
}

private inline fun symmetricVincentyRoute(
    lat1: Double, lat2: Double, longitude: Double,
    finish: (Float, Float, Float) -> Unit
) {
    val earth = ReferenceEllipsoid.wgs84
    val f = earth.flattening
    when {
        lat1 == lat2 && longitude == 0.0 -> finish(0f, 0f, 0f)
        lat1 != -lat2 || abs(longitude) <= PI * (1 - f) -> return
        abs(longitude) == PI -> {
            val uSquared = (earth.a * earth.a - earth.b * earth.b) / (earth.b * earth.b)
            val distance = (earth.b * vincentyScale(uSquared) * PI).toFloat()
            val south = sign(longitude).toFloat() * 180f
            if (lat1 < 0) finish(distance, south, 0f) else finish(distance, 0f, south)
        }
        else -> {
            val tanU1 = (1 - f) * tan(lat1.toRadians())
            oppositeLatitudeRoute(longitude, 1 / sqrt(1 + tanU1 * tanU1), lat1 < 0, finish)
        }
    }
}

private fun vincentyDistance(
    cosSqAlpha: Double, sigma: Double, sinSigma: Double, cosSigma: Double, cos2SM: Double
): Float {
    val earth = ReferenceEllipsoid.wgs84
    val uSquared = cosSqAlpha * (earth.a * earth.a - earth.b * earth.b) / (earth.b * earth.b)
    val scale = vincentyScale(uSquared)
    val coefficient = uSquared / 1024.0 *  // (4)
            (256.0 + uSquared *
                    (-128.0 + uSquared * (74.0 - 47.0 * uSquared)))
    val cos2SMSq = cos2SM * cos2SM
    val deltaSigma = (coefficient * sinSigma *  // (6)
            (cos2SM + coefficient / 4.0 *
                    (cosSigma * (-1.0 + 2.0 * cos2SMSq) -
                            coefficient / 6.0 * cos2SM *
                            (-3.0 + 4.0 * sinSigma * sinSigma) *
                            (-3.0 + 4.0 * cos2SMSq))))
    return (ReferenceEllipsoid.wgs84.b * scale * (sigma - deltaSigma)).toFloat()
}

private fun vincentyScale(uSquared: Double): Double {
    return 1 + uSquared / 16384.0 *  // (3)
            (4096.0 + uSquared *
                    (-768 + uSquared * (320.0 - 175.0 * uSquared)))
}

// WHY: At opposite latitudes the auxiliary arc can be π, making the bearing in (17) indeterminate.
private inline fun oppositeLatitudeRoute(
    longitude: Double, cosU1: Double, south: Boolean,
    finish: (Float, Float, Float) -> Unit
) {
    val earth = ReferenceEllipsoid.wgs84
    val f = earth.flattening
    val deficit = (PI - abs(longitude)) / (PI * f)
    var sinAlpha = deficit
    repeat(6) {
        val cosSqAlpha = 1.0 - sinAlpha * sinAlpha
        val c = f / 16.0 * cosSqAlpha * (4.0 + f * (4.0 - 3.0 * cosSqAlpha))
        sinAlpha = deficit / (1.0 - c)
    }
    if (sinAlpha > cosU1) return

    val uSquared = (1.0 - sinAlpha * sinAlpha) * (earth.a * earth.a - earth.b * earth.b) / (earth.b * earth.b)
    val distance = earth.b * vincentyScale(uSquared) * PI
    val angle = asin(sinAlpha / cosU1).toDegrees()
    val initial = if (south) 180.0 - angle else angle
    val direction = sign(longitude)
    finish(
        distance.toFloat(),
        (direction * initial).toFloat(),
        (direction * (180.0 - initial)).toFloat()
    )
}

private fun getGreatCircleDistance(
    from: Coordinate,
    to: Coordinate,
    radius: Double,
    cosFrom: Double,
    cosTo: Double
): Float {
    val deltaLatitude = to.latitude.toRadians() - from.latitude.toRadians()
    val deltaLongitude = to.longitude.toRadians() - from.longitude.toRadians()
    val sinLat = sin(deltaLatitude / 2)
    val sinLon = sin(deltaLongitude / 2)
    val a = sinLat * sinLat + cosFrom * cosTo * (sinLon * sinLon)
    // Rounding can put antipodal points just over 1
    val c = 2 * atan2(sqrt(a), sqrt((1 - a).coerceAtLeast(0.0)))
    return (radius * c).toFloat()
}
