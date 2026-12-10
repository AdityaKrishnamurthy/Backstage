package com.adityak.backstage.data

/**
 * Android keeps per-app battery numbers private to the system, so this is an
 * estimate from what apps may read: screen time, foreground-service time and
 * data moved. Shares are relative to the other apps, not to the battery.
 */
object BatteryEstimate {
    const val SCREEN_PER_MIN = 1.0
    const val SERVICE_PER_MIN = 0.3
    const val PER_MB = 0.05

    data class Load(val pkg: String, val screenMs: Long, val serviceMs: Long, val bytes: Long)

    fun weight(l: Load): Double =
        l.screenMs / 60_000.0 * SCREEN_PER_MIN +
            l.serviceMs / 60_000.0 * SERVICE_PER_MIN +
            l.bytes / 1_000_000.0 * PER_MB

    fun shares(loads: List<Load>): Map<String, Double> {
        val w = loads.associate { it.pkg to weight(it) }
        val total = w.values.sum()
        if (total <= 0) return w.mapValues { 0.0 }
        return w.mapValues { it.value / total }
    }
}
