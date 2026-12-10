package com.adityak.backstage.data

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatAndBatteryTest {
    @Test
    fun bytes() {
        assertEquals("512 B", Fmt.bytes(512))
        assertEquals("1.5 KB", Fmt.bytes(1_500))
        assertEquals("2 MB", Fmt.bytes(2_000_000))
        assertEquals("120 MB", Fmt.bytes(120_400_000))
        assertEquals("3.25 GB", Fmt.bytes(3_250_000_000))
    }

    @Test
    fun durationsAndAges() {
        assertEquals("<1m", Fmt.duration(30_000))
        assertEquals("45m", Fmt.duration(45 * 60_000L))
        assertEquals("2h", Fmt.duration(120 * 60_000L))
        assertEquals("2h 5m", Fmt.duration(125 * 60_000L))
        assertEquals("now", Fmt.ago(10_000))
        assertEquals("3h ago", Fmt.ago(3 * 3_600_000L))
        assertEquals("3d ago", Fmt.ago(72 * 3_600_000L))
    }

    @Test
    fun batterySharesAddUpAndFollowTheWeights() {
        val s = BatteryEstimate.shares(
            listOf(
                BatteryEstimate.Load("screen", 60 * 60_000L, 0, 0),
                BatteryEstimate.Load("service", 0, 100 * 60_000L, 0),
                BatteryEstimate.Load("idle", 0, 0, 0),
            ),
        )
        assertEquals(1.0, s.values.sum(), 1e-9)
        assertEquals(60.0 / 90.0, s.getValue("screen"), 1e-9)
        assertEquals(0.0, s.getValue("idle"), 0.0)
    }

    @Test
    fun noLoadMeansNoShares() {
        val s = BatteryEstimate.shares(listOf(BatteryEstimate.Load("a", 0, 0, 0)))
        assertEquals(0.0, s.getValue("a"), 0.0)
    }
}
