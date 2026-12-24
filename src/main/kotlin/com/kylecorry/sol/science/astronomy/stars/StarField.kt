package com.kylecorry.sol.science.astronomy.stars

import com.kylecorry.sol.math.trigonometry.Trigonometry
import com.kylecorry.sol.science.astronomy.CelestialRotation
import com.kylecorry.sol.science.astronomy.units.CelestialObservation
import com.kylecorry.sol.units.Coordinate
import java.time.Duration
import java.time.Instant

/**
 * Quickly approximates the positions of many stars within a few days of when they were observed
 * @param location the location the stars were observed from
 * @param time the time the stars were observed
 * @param observations the positions of the stars at the time
 */
class StarField(
    private val location: Coordinate,
    private val time: Instant,
    observations: List<CelestialObservation>
) {

    private val directions = observations.map {
        Trigonometry.toEastNorthUpVector(it.azimuth.value, it.altitude, 1f)
    }

    /**
     * @return the positions of the stars in the order they were provided
     */
    fun getPositions(time: Instant): List<CelestialObservation> {
        val rotation = CelestialRotation(location.latitude, Duration.between(this.time, time))
        return directions.map(rotation::rotate)
    }
}
