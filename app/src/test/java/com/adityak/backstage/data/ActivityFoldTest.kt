package com.adityak.backstage.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivityFoldTest {
    private val min = 60_000L

    @Test
    fun foregroundTimeComesFromResumePausePairs() {
        val ev = listOf(
            Ev("a", EvType.RESUMED, 10 * min),
            Ev("a", EvType.PAUSED, 25 * min),
            Ev("a", EvType.RESUMED, 40 * min),
            Ev("a", EvType.STOPPED, 45 * min),
        )
        val a = ActivityFold.fold(ev, 0, 60 * min).getValue("a")
        assertEquals(20 * min, a.foregroundMs)
        assertEquals(45 * min, a.lastUsed)
        assertFalse(a.inForeground)
    }

    @Test
    fun appOpenBeforeTheWindowCountsFromItsStart() {
        val a = ActivityFold.fold(listOf(Ev("a", EvType.PAUSED, 5 * min)), 0, 10 * min).getValue("a")
        assertEquals(5 * min, a.foregroundMs)
    }

    @Test
    fun stillResumedAppIsForegroundUntilNow() {
        val a = ActivityFold.fold(listOf(Ev("a", EvType.RESUMED, 50 * min)), 0, 60 * min).getValue("a")
        assertTrue(a.inForeground)
        assertEquals(10 * min, a.foregroundMs)
    }

    @Test
    fun overlappingServicesCountOnce() {
        val ev = listOf(
            Ev("m", EvType.FGS_START, 0),
            Ev("m", EvType.FGS_START, 10 * min),
            Ev("m", EvType.FGS_STOP, 20 * min),
            Ev("m", EvType.FGS_STOP, 30 * min),
            Ev("m", EvType.FGS_START, 50 * min),
        )
        val m = ActivityFold.fold(ev, 0, 60 * min).getValue("m")
        assertEquals(40 * min, m.serviceMs)
        assertTrue(m.serviceRunning)
    }

    @Test
    fun backgroundListSkipsForegroundStaleAndCleared() {
        val now = 600 * min
        val acts = listOf(
            PkgActivity("fg", now, true, false, 0, 0),
            PkgActivity("recent", now - 10 * min, false, false, 0, 0),
            PkgActivity("old", now - 400 * min, false, false, 0, 0),
            PkgActivity("music", now - 400 * min, false, true, 0, 0),
            PkgActivity("cleared", now - 30 * min, false, false, 0, 0),
        )
        val cleared = mapOf("cleared" to now - 5 * min)
        val out = ActivityFold.background(acts, now, 180 * min) { cleared[it] ?: 0L }.map { it.pkg }
        assertEquals(listOf("music", "recent"), out)
    }

    @Test
    fun appUsedAgainAfterClearingComesBack() {
        val now = 600 * min
        val acts = listOf(PkgActivity("a", now - 2 * min, false, false, 0, 0))
        val out = ActivityFold.background(acts, now, 180 * min) { now - 10 * min }
        assertEquals(1, out.size)
    }
}
