package com.adityak.backstage.data

import java.util.Calendar
import java.util.TimeZone

/** Ranges offered for network history. */
enum class Span(val label: String, val short: String) {
    H24("24 hours", "24h"),
    D7("7 days", "7d"),
    D30("30 days", "30d"),
    M12("12 months", "12m"),
    ;

    fun next(): Span = entries[(ordinal + 1) % entries.size]
}

/** A traffic sample as NetworkStats reports it: one bucket of time for one uid. */
data class Sample(val start: Long, val end: Long, val bytes: Long)

object Timeline {
    /**
     * Bin edges ending at the current hour, day or month: hourly for 24 h,
     * daily for 7 and 30 days, calendar months for 12 months. Returns bins + 1 edges.
     */
    fun edges(span: Span, now: Long, zone: TimeZone = TimeZone.getDefault()): LongArray {
        val c = Calendar.getInstance(zone).apply { timeInMillis = now }
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        val (field, count) = when (span) {
            Span.H24 -> Calendar.HOUR_OF_DAY to 24
            Span.D7 -> Calendar.DAY_OF_MONTH to 7
            Span.D30 -> Calendar.DAY_OF_MONTH to 30
            Span.M12 -> Calendar.MONTH to 12
        }
        if (field != Calendar.HOUR_OF_DAY) c.set(Calendar.HOUR_OF_DAY, 0)
        if (field == Calendar.MONTH) c.set(Calendar.DAY_OF_MONTH, 1)
        // c is now the start of the current bin; step forward once for its end.
        c.add(field, 1)
        val out = LongArray(count + 1)
        out[count] = c.timeInMillis
        for (i in count - 1 downTo 0) {
            c.add(field, -1)
            out[i] = c.timeInMillis
        }
        return out
    }

    /**
     * Spreads each sample over the bins it overlaps, in proportion to the overlap.
     * NetworkStats buckets are often two hours wide, so an hourly chart needs this.
     */
    fun spread(samples: Iterable<Sample>, edges: LongArray): LongArray {
        val bins = LongArray(edges.size - 1)
        if (bins.isEmpty()) return bins
        for (s in samples) {
            if (s.bytes == 0L || s.end <= edges.first() || s.start >= edges.last()) continue
            val width = (s.end - s.start).coerceAtLeast(1)
            var i = edges.binarySearch(s.start).let { if (it >= 0) it else -it - 2 }.coerceAtLeast(0)
            while (i < bins.size && edges[i] < s.end) {
                val overlap = minOf(s.end, edges[i + 1]) - maxOf(s.start, edges[i])
                if (overlap > 0) bins[i] += s.bytes * overlap / width
                i++
            }
        }
        return bins
    }
}
