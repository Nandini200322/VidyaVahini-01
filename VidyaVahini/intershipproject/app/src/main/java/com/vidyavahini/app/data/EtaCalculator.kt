package com.vidyavahini.app.data

import kotlin.math.max

object EtaCalculator {
    fun calculateMinutes(
        route: BusRoute,
        lastPingLandmarkId: String?,
        studentLandmarkId: String,
        pingTimestampMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): Int? {
        if (lastPingLandmarkId == null || pingTimestampMillis <= 0L) return null

        val lastPingStop = route.landmarks.firstOrNull { it.id == lastPingLandmarkId } ?: return null
        val studentStop = route.landmarks.firstOrNull { it.id == studentLandmarkId } ?: return null
        val plannedTravel = studentStop.minutesFromStart - lastPingStop.minutesFromStart
        val elapsed = ((nowMillis - pingTimestampMillis) / 60_000L).toInt()

        return max(plannedTravel - elapsed, 0)
    }
}
