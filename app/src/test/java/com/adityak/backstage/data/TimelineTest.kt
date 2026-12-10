package com.adityak.backstage.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class TimelineTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private val hour = 3_600_000L

    private fun at(y: Int, m: Int, d: Int, h: Int = 0, min: Int = 0): Long =
        Calendar.getInstance(utc).apply {
            clear()
            set(y, m - 1, d, h, min)
        }.timeInMillis

    @Test
    fun hourlyEdgesEndAtTheNextHour() {
        val e = Timeline.edges(Span.H24, at(2026, 3, 10, 14, 25), utc)
        assertEquals(25, e.size)
        assertEquals(at(2026, 3, 10, 15), e.last())
        assertEquals(at(2026, 3, 9, 15), e.first())
    }

    @Test
    fun dailyEdgesAlignToMidnight() {
        val e = Timeline.edges(Span.D7, at(2026, 3, 10, 14), utc)
        assertEquals(8, e.size)
        assertEquals(at(2026, 3, 11), e.last())
        assertEquals(at(2026, 3, 4), e.first())
    }

    @Test
    fun monthlyEdgesFollowTheCalendar() {
        val e = Timeline.edges(Span.M12, at(2026, 3, 10), utc)
        assertEquals(13, e.size)
        assertEquals(at(2026, 4, 1), e.last())
        assertEquals(at(2025, 4, 1), e.first())
        assertEquals(at(2026, 3, 1), e[11])
    }

    @Test
    fun twoHourBucketSplitsEvenlyAcrossHourlyBins() {
        val edges = longArrayOf(0, hour, 2 * hour, 3 * hour)
        val bins = Timeline.spread(listOf(Sample(hour, 3 * hour, 1000)), edges)
        assertArrayEquals(longArrayOf(0, 500, 500), bins)
    }

    @Test
    fun samplesOutsideTheRangeAreDropped() {
        val edges = longArrayOf(10 * hour, 11 * hour)
        val bins = Timeline.spread(
            listOf(Sample(0, hour, 99), Sample(12 * hour, 13 * hour, 99), Sample(9 * hour, 11 * hour, 100)),
            edges,
        )
        assertArrayEquals(longArrayOf(50), bins)
    }
}
