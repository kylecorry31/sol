package com.kylecorry.sol.science.astronomy.meteors

import java.time.ZonedDateTime

/**
 * @param rate nominal zenithal hourly rate, excluding outbursts
 * @param populationIndex relative increase in meteor counts per fainter magnitude (IMO 2026 calendar, Table 5)
 * @param geocentricVelocity speed relative to Earth in km/s, before Earth's gravity accelerates the meteoroid
 * (IAU Meteor Data Center)
 */
enum class MeteorShower(
    val solarLongitude: Float,
    val rate: Int,
    val activeDays: Int,
    val populationIndex: Float,
    val geocentricVelocity: Float
) {
    Quadrantids(283.3f, 80, 20, 2.1f, 41.4f),
    Lyrids(32.4f, 18, 10, 2.1f, 46.6f),
    EtaAquariids(46.2f, 50, 40, 2.4f, 65.9f),
    DeltaAquariids(127.6f, 25, 25, 2.5f, 40.5f),
    Perseids(140.0f, 100, 35, 2.2f, 59.4f),
    Orionids(207.5f, 20, 40, 2.5f, 66.2f),
    Leonids(236.0f, 15, 30, 2.5f, 70.7f),
    Geminids(262.0f, 150, 20, 2.6f, 34.6f),
    Ursids(270.5f, 10, 10, 2.8f, 33f)
}

/**
 * @param rate the estimated visible meteors per hour
 */
data class MeteorShowerViewing(val time: ZonedDateTime, val rate: Float)

data class MeteorShowerPeak(
    val shower: MeteorShower,
    val start: ZonedDateTime,
    val peak: ZonedDateTime,
    val end: ZonedDateTime
)
