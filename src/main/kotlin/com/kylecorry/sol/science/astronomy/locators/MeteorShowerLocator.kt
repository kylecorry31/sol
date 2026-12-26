package com.kylecorry.sol.science.astronomy.locators

import com.kylecorry.sol.science.astronomy.meteors.MeteorShower
import com.kylecorry.sol.science.astronomy.units.EquatorialCoordinate
import com.kylecorry.sol.science.astronomy.units.UniversalTime
import com.kylecorry.sol.units.Distance

internal class MeteorShowerLocator(private val shower: MeteorShower) : ICelestialLocator {
    override fun getCoordinates(ut: UniversalTime): EquatorialCoordinate {
        return when (shower) {
            // WHY: The rounded IMO declination changes circumpolar visibility near 41° N. Use the IAU MDC value from https://fireballs.ndc.nasa.gov/cmor-radiants/iau-mdc/
            MeteorShower.Quadrantids -> EquatorialCoordinate(49.5, 230.0)
            MeteorShower.Lyrids -> EquatorialCoordinate(34.0, 271.0)
            MeteorShower.EtaAquariids -> EquatorialCoordinate(-1.0, 338.0)
            MeteorShower.DeltaAquariids -> EquatorialCoordinate(-16.0, 340.0)
            MeteorShower.Perseids -> EquatorialCoordinate(58.0, 48.0)
            MeteorShower.Orionids -> EquatorialCoordinate(16.0, 95.0)
            MeteorShower.Leonids -> EquatorialCoordinate(22.0, 152.0)
            MeteorShower.Geminids -> EquatorialCoordinate(33.0, 112.0)
            MeteorShower.Ursids -> EquatorialCoordinate(76.0, 217.0)
        }
    }

    override fun getDistance(ut: UniversalTime): Distance? {
        return null
    }

}
