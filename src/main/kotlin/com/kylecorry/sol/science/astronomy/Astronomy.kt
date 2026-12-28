package com.kylecorry.sol.science.astronomy

import com.kylecorry.sol.math.Range
import com.kylecorry.sol.math.Vector3Precise
import com.kylecorry.sol.science.astronomy.eclipse.Eclipse
import com.kylecorry.sol.science.astronomy.eclipse.EclipseType
import com.kylecorry.sol.science.astronomy.eclipse.LunarEclipseShadow
import com.kylecorry.sol.science.astronomy.locators.Planet
import com.kylecorry.sol.science.astronomy.meteors.MeteorShower
import com.kylecorry.sol.science.astronomy.meteors.MeteorShowerPeak
import com.kylecorry.sol.science.astronomy.meteors.MeteorShowerViewing
import com.kylecorry.sol.science.astronomy.moon.MoonPhase
import com.kylecorry.sol.science.astronomy.navigation.SkyImage
import com.kylecorry.sol.science.astronomy.navigation.StarIdentification
import com.kylecorry.sol.science.astronomy.navigation.StarIdentifierSettings
import com.kylecorry.sol.science.astronomy.stars.DetectedStar
import com.kylecorry.sol.science.astronomy.stars.Star
import com.kylecorry.sol.science.astronomy.stars.StarReading
import com.kylecorry.sol.science.astronomy.units.CelestialObservation
import com.kylecorry.sol.science.geophysics.VerticalDeflectionModel
import com.kylecorry.sol.science.shared.Season
import com.kylecorry.sol.units.Bearing
import com.kylecorry.sol.units.Coordinate
import com.kylecorry.sol.units.Distance
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime

object Astronomy {
    fun getSunEvents(
        date: ZonedDateTime,
        location: Coordinate,
        mode: SunTimesMode = SunTimesMode.Actual
    ): RiseSetTransitTimes {
        return SunFacade.getSunEvents(date, location, mode)
    }

    /**
     * Get the position of the sun at a given time and location.
     * @param time the observer's time
     * @param location the observer's location
     * @param withRefraction whether to factor in refraction
     * @param withParallax whether to factor in parallax
     * @return a celestial observation containing an altitude, azimuth,
     * angular diameter (won't be null), and distance (won't be null)
     */
    fun getSunPosition(
        time: ZonedDateTime,
        location: Coordinate,
        withRefraction: Boolean = false,
        withParallax: Boolean = false
    ): CelestialObservation {
        return SunFacade.getSunPosition(time, location, withRefraction, withParallax)
    }

    /**
     * Get the position of the sun relative to the center of the Earth.
     * @param time the time
     * @return the ECEF position in meters
     */
    fun getSunECEF(time: ZonedDateTime): Vector3Precise {
        return SunFacade.getSunECEF(time)
    }

    /**
     * Get the position of the moon relative to the center of the Earth.
     * @param time the time
     * @return the ECEF position in meters
     */
    fun getMoonECEF(time: ZonedDateTime): Vector3Precise {
        return MoonFacade.getMoonECEF(time)
    }

    /**
     * Gets the next time the sun sets, or null if it does not set by the end of the next day.
     */
    fun getNextSunset(
        time: ZonedDateTime,
        location: Coordinate,
        mode: SunTimesMode = SunTimesMode.Actual
    ): ZonedDateTime? {
        return SunFacade.getNextSunset(time, location, mode)
    }

    /**
     * Gets the next time the sun rises, or null if it does not rise by the end of the next day.
     */
    fun getNextSunrise(
        time: ZonedDateTime,
        location: Coordinate,
        mode: SunTimesMode = SunTimesMode.Actual
    ): ZonedDateTime? {
        return SunFacade.getNextSunrise(time, location, mode)
    }

    fun isSunUp(
        time: ZonedDateTime,
        location: Coordinate,
        withRefraction: Boolean = false,
        withParallax: Boolean = false
    ): Boolean {
        return SunFacade.isSunUp(time, location, withRefraction, withParallax)
    }

    fun getDaylightLength(
        date: ZonedDateTime,
        location: Coordinate,
        sunTimesMode: SunTimesMode = SunTimesMode.Actual
    ): Duration {
        return SunFacade.getDaylightLength(
            date,
            location,
            sunTimesMode
        )
    }

    /**
     * Gets the solar radiation for the given time in kW/m^2
     */
    fun getSolarRadiation(
        date: ZonedDateTime,
        location: Coordinate,
        withRefraction: Boolean = false,
        withParallax: Boolean = false
    ): Double {
        return SunFacade.getSolarRadiation(date, location, withRefraction, withParallax)
    }

    /**
     * Gets the solar radiation for the given time in kW/m^2
     */
    fun getSolarRadiation(
        date: ZonedDateTime,
        location: Coordinate,
        tilt: Float,
        azimuth: Bearing,
        withRefraction: Boolean = false,
        withParallax: Boolean = false
    ): Double {
        return SunFacade.getSolarRadiation(
            date,
            location,
            tilt,
            azimuth,
            withRefraction,
            withParallax
        )
    }

    /**
     * Gets the times the sun is above the horizon within approximately a day.
     * If the sun does not set, it will return from the last rise (or start of day) until the end of the day.
     * @param location The location of the observer
     * @param time The current time
     * @param nextRiseOffset The duration before the next rise to switch to the next day's times
     * @param mode The mode to use for calculating sun times
     * @return The range of times the sun is above the horizon or null if it is not above the horizon
     * within approximately a day.
     */
    fun getSunAboveHorizonTimes(
        location: Coordinate,
        time: ZonedDateTime,
        nextRiseOffset: Duration = Duration.ofHours(6),
        mode: SunTimesMode = SunTimesMode.Actual
    ): Range<ZonedDateTime>? {
        return SunFacade.getSunAboveHorizonTimes(
            location,
            time,
            nextRiseOffset,
            mode
        )
    }

    fun getMoonEvents(
        date: ZonedDateTime,
        location: Coordinate
    ): RiseSetTransitTimes {
        return MoonFacade.getMoonEvents(date, location)
    }

    /**
     * Get the position of the moon at a given time and location.
     * @param time the observer's time
     * @param location the observer's location
     * @param withRefraction whether to factor in refraction
     * @param withParallax whether to factor in parallax
     * @return a celestial observation containing an altitude, azimuth,
     * angular diameter (won't be null), and distance (won't be null)
     */
    fun getMoonPosition(
        time: ZonedDateTime,
        location: Coordinate,
        withRefraction: Boolean = false,
        withParallax: Boolean = false
    ): CelestialObservation {
        return MoonFacade.getMoonPosition(time, location, withRefraction, withParallax)
    }

    /**
     * Gets the next time the moon sets, or null if it does not set by the end of the next day.
     */
    fun getNextMoonset(
        time: ZonedDateTime,
        location: Coordinate
    ): ZonedDateTime? {
        return MoonFacade.getNextMoonset(time, location)
    }

    /**
     * Gets the next time the moon rises, or null if it does not rise by the end of the next day.
     */
    fun getNextMoonrise(
        time: ZonedDateTime,
        location: Coordinate
    ): ZonedDateTime? {
        return MoonFacade.getNextMoonrise(time, location)
    }

    fun getMoonPhase(date: ZonedDateTime): MoonPhase {
        return MoonFacade.getMoonPhase(date)
    }

    fun isMoonUp(
        time: ZonedDateTime,
        location: Coordinate,
        withRefraction: Boolean = false,
        withParallax: Boolean = false
    ): Boolean {
        return MoonFacade.isMoonUp(time, location, withRefraction, withParallax)
    }

    fun isSuperMoon(time: ZonedDateTime): Boolean {
        return MoonFacade.isSuperMoon(time)
    }

    /**
     * Gets the times the moon is above the horizon within approximately a day.
     * If the sun does not set, it will return from the last rise (or start of day) until the end of the day.
     * @param location The location of the observer
     * @param time The current time
     * @param nextRiseOffset The duration before the next rise to switch to the next day's times
     * @return The range of times the moon is above the horizon or null if it is not above the horizon
     * within approximately a day.
     */
    fun getMoonAboveHorizonTimes(
        location: Coordinate,
        time: ZonedDateTime,
        nextRiseOffset: Duration = Duration.ofHours(6)
    ): Range<ZonedDateTime>? {
        return MoonFacade.getMoonAboveHorizonTimes(
            location,
            time,
            nextRiseOffset
        )
    }

    /**
     * The position angle of the midpoint of the Moon's illuminated limb relative to the
     * observer's local zenith, in degrees. Positive angles are eastward (counterclockwise in an
     * upright, non-mirrored view of the sky).
     */
    fun getMoonZenithAngleOfBrightLimb(time: ZonedDateTime, location: Coordinate): Float {
        return MoonFacade.getZenithAngleOfBrightLimb(time, location)
    }

    /**
     * The position angle of the midpoint of the Moon's illuminated limb relative to the
     * moon's North Pole, in degrees. Positive angles are eastward (counterclockwise in an
     * upright, non-mirrored view of the sky).
     */
    fun getMoonPositionAngleOfBrightLimb(time: ZonedDateTime): Float {
        return MoonFacade.getPositionAngleOfBrightLimb(time)
    }

    /**
     * The parallactic angle of the moon in degrees.
     */
    fun getMoonParallacticAngle(time: ZonedDateTime, location: Coordinate): Float {
        return MoonFacade.getMoonParallacticAngle(time, location)
    }

    fun getSeason(location: Coordinate, date: ZonedDateTime): Season {
        return SeasonFacade.getSeason(location, date)
    }

    fun getNextEclipse(
        time: ZonedDateTime,
        location: Coordinate,
        type: EclipseType,
        maxSearch: Duration? = null
    ): Eclipse? {
        return EclipseFacade.getNextEclipse(time, location, type, maxSearch)
    }

    fun getEclipseMagnitude(time: ZonedDateTime, location: Coordinate, type: EclipseType): Float? {
        return EclipseFacade.getEclipseMagnitude(time, location, type)
    }

    fun getEclipseObscuration(time: ZonedDateTime, location: Coordinate, type: EclipseType): Float? {
        return EclipseFacade.getEclipseObscuration(time, location, type)
    }

    fun getLunarEclipseShadow(
        time: ZonedDateTime,
        location: Coordinate,
        withRefraction: Boolean = false,
        withParallax: Boolean = false
    ): LunarEclipseShadow {
        return EclipseFacade.getLunarEclipseShadow(time, location, withRefraction, withParallax)
    }

    fun getMeteorShower(location: Coordinate, date: ZonedDateTime): MeteorShowerPeak? {
        return MeteorFacade.getMeteorShower(location, date)
    }

    /**
     * Get a list of meteor showers which are active.
     * This does not check the time of day, so the shower may not currently be visible.
     */
    fun getActiveMeteorShowers(
        location: Coordinate,
        date: ZonedDateTime
    ): List<MeteorShowerPeak> {
        return MeteorFacade.getActiveMeteorShowers(location, date)
    }

    /**
     * Approximate faintest naked-eye stellar magnitude at the zenith under clear skies.
     * @param lightPollutionRatio artificial zenith brightness divided by natural moonless sky brightness
     */
    fun getLimitingMagnitude(
        location: Coordinate,
        time: ZonedDateTime,
        lightPollutionRatio: Float = 0f
    ): Float {
        require(lightPollutionRatio.isFinite() && lightPollutionRatio >= 0f)
        val sun = getSunPosition(time, location)
        val moon = getMoonPosition(time, location, withParallax = true)
        val illumination = if (moon.altitude > 0f) getMoonPhase(time).illumination else 0f
        return SkyVisibility.limit(sun.altitude, moon.altitude, illumination, lightPollutionRatio)
    }

    /**
     * @param limitingMagnitude zenith magnitude from getLimitingMagnitude
     * @param altitude apparent object elevation in degrees
     * @return adjusted magnitude or negative infinity at or below the horizon
     */
    fun adjustLimitingMagnitude(limitingMagnitude: Float, altitude: Float): Float {
        return SkyVisibility.adjust(limitingMagnitude, altitude)
    }

    /**
     * Estimated visible shower meteors per hour assuming peak activity and a clear sky.
     * Estimates below 10 degrees radiant elevation are uncertain.
     * @param lightPollutionRatio artificial zenith brightness divided by natural moonless sky brightness
     */
    fun getMeteorShowerRate(
        shower: MeteorShower,
        location: Coordinate,
        time: ZonedDateTime,
        lightPollutionRatio: Float = 0f
    ): Float {
        val limit = getLimitingMagnitude(location, time, lightPollutionRatio)
        val radiant = getMeteorShowerPosition(shower, location, time.toInstant())
        return MeteorFacade.visibleRate(shower, radiant.altitude, limit)
    }

    /**
     * @param peak the night to check, as local viewing conditions can be best at another time than the peak
     * @return when the most meteors are visible, as estimated by getMeteorShowerRate
     */
    fun getBestMeteorShowerViewing(peak: MeteorShowerPeak, location: Coordinate): MeteorShowerViewing {
        return MeteorFacade.getBestViewing(peak) { getMeteorShowerRate(peak.shower, location, it) }
    }

    fun getMeteorShowerPosition(
        shower: MeteorShower,
        location: Coordinate,
        time: Instant
    ): CelestialObservation {
        return MeteorFacade.getMeteorShowerPosition(shower, location, time)
    }

    fun getStarPosition(
        star: Star,
        time: ZonedDateTime,
        location: Coordinate,
        withRefraction: Boolean = false
    ): CelestialObservation {
        return StarFacade.getStarPosition(star, time, location, withRefraction)
    }

    /**
     * Get the color temperature of a star in Kelvin
     */
    fun getColorTemperature(star: Star): Float {
        return StarFacade.getColorTemperature(star)
    }

    /**
     * Matches the readings to stars. Readings are compared by the angles between them, so a constant
     * compass error doesn't matter.
     * @param readings the altitude and azimuth of each observed star
     * @param approximateLocation the location to within ~30° (the whole sky is searched if null)
     * @param tolerance the fractional tolerance on the angular separation between readings
     * @param minMatches the minimum number of identified stars
     * @param minMagnitude the faintest catalog stars to consider
     */
    fun plateSolve(
        readings: List<CelestialObservation>,
        time: ZonedDateTime,
        approximateLocation: Coordinate? = null,
        tolerance: Float = 0.04f,
        minMatches: Int = 5,
        minMagnitude: Float = 4f
    ): List<DetectedStar> {
        return StarFacade.plateSolve(
            readings,
            time,
            approximateLocation,
            tolerance,
            minMatches,
            minMagnitude
        )
    }

    fun getZenithDistance(altitude: Float): Distance {
        return StarFacade.getZenithDistance(altitude)
    }

    fun getLocationFromStars(
        starReadings: List<StarReading>,
        approximateLocation: Coordinate? = null
    ): Coordinate? {
        return StarFacade.getLocationFromStars(starReadings, approximateLocation)
    }

    /**
     * Identifies the stars in a photo of the sky. Only the angles between stars are used, so no compass is needed.
     */
    fun identifyStars(
        image: SkyImage,
        approximateLocation: Coordinate,
        settings: StarIdentifierSettings = StarIdentifierSettings()
    ): StarIdentification? {
        return CelestialNavigationFacade.identifyStars(image, approximateLocation, settings)
    }

    /**
     * Gets the location from a photo of the sky using gravity's up direction (SkyImage.up)
     * @param deflection converts the astronomic location to geodetic, if provided
     */
    fun getLocationFromStars(
        image: SkyImage,
        approximateLocation: Coordinate,
        settings: StarIdentifierSettings = StarIdentifierSettings(),
        deflection: VerticalDeflectionModel? = null
    ): Coordinate? {
        return CelestialNavigationFacade.getLocationFromStars(image, approximateLocation, settings, deflection)
    }

    /**
     * Gets the camera's true orientation from a photo of the sky at a known location. Gravity is
     * optional, it only narrows the search.
     * @return the identification, with a rotation from the camera's frame to East-North-Up
     */
    fun getOrientationFromStars(
        image: SkyImage,
        location: Coordinate,
        settings: StarIdentifierSettings = StarIdentifierSettings(maxZenithOffsetDegrees = 5.0)
    ): StarIdentification? {
        return CelestialNavigationFacade.getOrientationFromStars(image, location, settings)
    }

    fun getPlanetPosition(
        planet: Planet,
        time: ZonedDateTime,
        location: Coordinate,
        withRefraction: Boolean = false,
        withParallax: Boolean = false
    ): CelestialObservation {
        return PlanetFacade.getPlanetPosition(
            planet,
            time,
            location,
            withRefraction,
            withParallax
        )
    }

    fun getPlanetEvents(
        planet: Planet,
        date: ZonedDateTime,
        location: Coordinate,
        withRefraction: Boolean = false,
        withParallax: Boolean = false
    ): RiseSetTransitTimes {
        return PlanetFacade.getPlanetEvents(planet, date, location, withRefraction, withParallax)
    }
}
