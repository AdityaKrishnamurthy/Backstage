package com.adityak.backstage.data

/** One row from UsageEvents, reduced to what we need. */
data class Ev(val pkg: String, val type: Int, val time: Long)

/** What an app has been doing over a window of usage events. */
data class PkgActivity(
    val pkg: String,
    val lastUsed: Long,
    val inForeground: Boolean,
    val serviceRunning: Boolean,
    val foregroundMs: Long,
    val serviceMs: Long,
)

/** Raw UsageEvents.Event types; kept as ints so the folding logic is plain JVM and testable. */
object EvType {
    const val RESUMED = 1 // ACTIVITY_RESUMED, MOVE_TO_FOREGROUND before API 29
    const val PAUSED = 2 // ACTIVITY_PAUSED, MOVE_TO_BACKGROUND before API 29
    const val FGS_START = 19
    const val FGS_STOP = 20
    const val STOPPED = 23
}

object ActivityFold {
    /**
     * Folds a time-ordered event list into per-package state. An app whose first
     * event in the window is a pause was already open at [from], so its time
     * counts from there; the same goes for services.
     */
    fun fold(events: List<Ev>, from: Long, now: Long): Map<String, PkgActivity> {
        class S {
            var seen = false
            var svcSeen = false
            var fgStart = -1L
            var fgMs = 0L
            var svcCount = 0
            var svcStart = -1L
            var svcMs = 0L
            var last = 0L
        }
        val states = HashMap<String, S>()
        for (e in events) {
            val s = states.getOrPut(e.pkg) { S() }
            when (e.type) {
                EvType.RESUMED -> {
                    if (s.fgStart < 0) s.fgStart = e.time
                    s.last = maxOf(s.last, e.time)
                }
                EvType.PAUSED, EvType.STOPPED -> {
                    if (s.fgStart >= 0) {
                        s.fgMs += e.time - s.fgStart
                        s.fgStart = -1
                    } else if (!s.seen && e.type == EvType.PAUSED) {
                        s.fgMs += e.time - from
                    }
                    s.last = maxOf(s.last, e.time)
                }
                EvType.FGS_START -> {
                    if (s.svcCount == 0) s.svcStart = e.time
                    s.svcCount++
                    s.svcSeen = true
                }
                EvType.FGS_STOP -> {
                    if (s.svcCount > 0) {
                        s.svcCount--
                        if (s.svcCount == 0) s.svcMs += e.time - s.svcStart
                    } else if (!s.svcSeen) {
                        s.svcMs += e.time - from
                    }
                    s.svcSeen = true
                    s.last = maxOf(s.last, e.time)
                }
                else -> continue
            }
            s.seen = true
        }
        return states.mapValues { (pkg, s) ->
            val fg = s.fgStart >= 0
            PkgActivity(
                pkg = pkg,
                lastUsed = if (fg) now else s.last,
                inForeground = fg,
                serviceRunning = s.svcCount > 0,
                foregroundMs = s.fgMs + if (fg) now - s.fgStart else 0,
                serviceMs = s.svcMs + if (s.svcCount > 0) now - s.svcStart else 0,
            )
        }.filterValues { it.lastUsed > 0 || it.serviceRunning }
    }

    /**
     * Apps that are probably still alive in the background: left recently, or
     * holding a foreground service. Apps cleared after their last activity drop out
     * unless a service is still running.
     */
    fun background(
        acts: Collection<PkgActivity>,
        now: Long,
        recentMs: Long,
        clearedAt: (String) -> Long,
    ): List<PkgActivity> = acts
        .filter { !it.inForeground }
        .filter { it.serviceRunning || (now - it.lastUsed <= recentMs && it.lastUsed > clearedAt(it.pkg)) }
        .sortedWith(compareByDescending<PkgActivity> { it.serviceRunning }.thenByDescending { it.lastUsed })
}
