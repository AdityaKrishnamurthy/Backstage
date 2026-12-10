package com.adityak.backstage.data

import java.util.Locale
import kotlin.math.abs

/** Short, human numbers for tight widget rows. */
object Fmt {
    fun bytes(b: Long): String {
        val v = abs(b).toDouble()
        return when {
            v < 1_000 -> "$b B"
            v < 1_000_000 -> one(v / 1_000) + " KB"
            v < 1_000_000_000 -> one(v / 1_000_000) + " MB"
            else -> String.format(Locale.US, "%.2f GB", v / 1_000_000_000)
        }
    }

    /** "2h 5m", "12m", "<1m". */
    fun duration(ms: Long): String {
        val m = ms / 60_000
        return when {
            ms <= 0 -> "0m"
            m < 1 -> "<1m"
            m < 60 -> "${m}m"
            m % 60 == 0L -> "${m / 60}h"
            else -> "${m / 60}h ${m % 60}m"
        }
    }

    /** "now", "5m ago", "3h ago", "2d ago". */
    fun ago(ms: Long): String {
        val m = ms / 60_000
        return when {
            m < 1 -> "now"
            m < 60 -> "${m}m ago"
            m < 48 * 60 -> "${m / 60}h ago"
            else -> "${m / 1440}d ago"
        }
    }

    fun percent(share: Double): String = when {
        share <= 0 -> "0%"
        share < 0.01 -> "<1%"
        else -> "${(share * 100).toInt().coerceAtMost(100)}%"
    }

    private fun one(v: Double): String =
        if (v >= 100) v.toLong().toString() else String.format(Locale.US, "%.1f", v).removeSuffix(".0")
}
