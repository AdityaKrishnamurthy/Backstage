package com.adityak.backstage.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF

/** Draws a bar chart into a bitmap; widgets can't host custom views. */
object Bars {
    fun draw(bins: LongArray, w: Int, h: Int, accent: Int, track: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w.coerceAtLeast(1), h.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        if (bins.isEmpty()) return bmp
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val max = bins.max().coerceAtLeast(1)
        val slot = w.toFloat() / bins.size
        val gap = (slot * 0.28f).coerceIn(1f, 10f)
        val bw = (slot - gap).coerceAtLeast(1f)
        val r = (bw / 2).coerceAtMost(8f)
        val floor = (bw * 0.6f).coerceIn(2f, 6f)
        bins.forEachIndexed { i, v ->
            val x = i * slot + gap / 2
            val bh = if (v == 0L) floor else (v.toFloat() / max * (h - 1)).coerceAtLeast(floor)
            paint.color = if (v == 0L) track else accent
            if (v != 0L && i != bins.lastIndex) paint.alpha = 200
            c.drawRoundRect(RectF(x, h - bh, x + bw, h.toFloat()), r, r, paint)
        }
        return bmp
    }
}
