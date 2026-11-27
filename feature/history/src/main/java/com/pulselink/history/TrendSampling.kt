package com.pulselink.history

import com.pulselink.domain.SensorReading

/** Bounds drawing cost and includes both endpoints; this is not clinical signal processing. */
internal fun trendSamples(readings: List<SensorReading>, newestFirst: Boolean, maxPoints: Int = 120): List<Float> {
    require(maxPoints >= 2)
    val chronological = if (newestFirst) readings.asReversed() else readings
    if (chronological.size <= maxPoints) return chronological.map { it.heartRateBpm.toFloat() }
    return List(maxPoints) { index ->
        val sourceIndex = (index.toLong() * (chronological.size - 1) / (maxPoints - 1)).toInt()
        chronological[sourceIndex].heartRateBpm.toFloat()
    }
}
