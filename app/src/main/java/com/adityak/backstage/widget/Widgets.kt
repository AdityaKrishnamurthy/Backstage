package com.adityak.backstage.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.adityak.backstage.R
import com.adityak.backstage.data.Access
import com.adityak.backstage.data.Apps
import com.adityak.backstage.data.Fmt
import com.adityak.backstage.data.NetReport
import com.adityak.backstage.data.Probe
import com.adityak.backstage.data.Report
import com.adityak.backstage.data.Span
import com.adityak.backstage.data.Timeline
import com.adityak.backstage.data.Words
import com.adityak.backstage.ui.MainActivity
import java.util.Calendar

enum class Kind(val layout: Int) {
    Small(R.layout.w_small),
    Medium(R.layout.w_medium),
    Large(R.layout.w_large),
    Net(R.layout.w_net),
    ;

    val cls: Class<*>
        get() = when (this) {
            Small -> SmallWidget::class.java
            Medium -> MediumWidget::class.java
            Large -> LargeWidget::class.java
            Net -> NetWidget::class.java
        }
}

/** Everything the widgets show, read once per refresh and shared between them. */
class Snapshot(private val ctx: Context) {
    val access = Access.hasUsage(ctx)
    val running by lazy { Probe.running(ctx) }
    val device by lazy { Probe.device(ctx) }
    val power by lazy { Probe.battery(ctx) }
    val today by lazy {
        val c = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val t = Probe.traffic(ctx, c.timeInMillis, System.currentTimeMillis())
        t.wifiTotal + t.mobileTotal
    }
    private val reports = HashMap<Span, NetReport>()

    fun report(span: Span): NetReport = reports.getOrPut(span) { Report.build(ctx, span) }
}

object Widgets {
    const val ACTION_CLEAR_ALL = "com.adityak.backstage.action.CLEAR_ALL"
    const val ACTION_CLEAR_ONE = "com.adityak.backstage.action.CLEAR_ONE"
    const val ACTION_REFRESH = "com.adityak.backstage.action.REFRESH"
    const val ACTION_SPAN = "com.adityak.backstage.action.SPAN"
    const val EXTRA_PKG = "pkg"

    fun refreshAll(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val snap = Snapshot(ctx)
        for (k in Kind.entries) {
            for (id in mgr.getAppWidgetIds(ComponentName(ctx, k.cls))) render(ctx, mgr, k, id, snap)
        }
    }

    fun render(ctx: Context, kind: Kind, ids: IntArray) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val snap = Snapshot(ctx)
        ids.forEach { render(ctx, mgr, kind, it, snap) }
    }

    /** Which provider class owns a widget id, so the config screen can redraw it. */
    fun kindOf(ctx: Context, id: Int): Kind? {
        val info = AppWidgetManager.getInstance(ctx).getAppWidgetInfo(id) ?: return null
        return Kind.entries.firstOrNull { it.cls.name == info.provider.className }
    }

    fun render(ctx: Context, mgr: AppWidgetManager, kind: Kind, id: Int, snap: Snapshot) {
        val p = WidgetPrefs.get(ctx, id).palette(ctx)
        val rv = RemoteViews(ctx.packageName, kind.layout)
        val opts = mgr.getAppWidgetOptions(id)
        rv.setInt(R.id.bg, "setColorFilter", p.bg)
        rv.setInt(R.id.bg, "setImageAlpha", p.bgAlpha)
        rv.setTextColor(R.id.title, p.text)
        rv.setTextColor(R.id.badge, p.dim)
        rv.setInt(R.id.refresh, "setColorFilter", p.dim)
        rv.setTextColor(R.id.footer, p.dim)
        rv.setTextColor(R.id.empty, p.dim)
        rv.setOnClickPendingIntent(R.id.root, openApp(ctx))
        rv.setOnClickPendingIntent(R.id.refresh, action(ctx, kind, ACTION_REFRESH, id))
        when (kind) {
            Kind.Small -> small(ctx, rv, kind, id, p, snap)
            Kind.Medium, Kind.Large -> list(ctx, rv, kind, id, p, snap, opts)
            Kind.Net -> net(ctx, rv, kind, id, p, snap, opts)
        }
        mgr.updateAppWidget(id, rv)
    }

    private fun small(ctx: Context, rv: RemoteViews, kind: Kind, id: Int, p: Palette, s: Snapshot) {
        rv.setTextColor(R.id.count, p.text)
        rv.setTextColor(R.id.caption, p.dim)
        rv.setInt(R.id.clear_bg, "setColorFilter", p.accent)
        rv.setInt(R.id.clear_icon, "setColorFilter", p.onAccent)
        if (!s.access) {
            rv.setTextViewText(R.id.count, "–")
            rv.setTextViewText(R.id.caption, ctx.getString(R.string.w_grant))
            rv.setViewVisibility(R.id.clear, View.GONE)
            return
        }
        val n = s.running.size
        rv.setTextViewText(R.id.count, n.toString())
        rv.setTextViewText(R.id.caption, if (n == 0) "All clear" else "in background")
        rv.setViewVisibility(R.id.clear, if (n == 0) View.GONE else View.VISIBLE)
        rv.setOnClickPendingIntent(R.id.clear, action(ctx, kind, ACTION_CLEAR_ALL, id))
    }

    private fun list(ctx: Context, rv: RemoteViews, kind: Kind, id: Int, p: Palette, s: Snapshot, opts: Bundle) {
        rv.setInt(R.id.clear_all_bg, "setColorFilter", p.accent)
        rv.setTextColor(R.id.clear_all_text, p.onAccent)
        rv.removeAllViews(R.id.rows)
        if (kind == Kind.Large) tiles(rv, p, s)
        if (!s.access) {
            rv.setTextViewText(R.id.badge, "")
            empty(rv, ctx.getString(R.string.w_grant))
            rv.setViewVisibility(R.id.clear_all, View.GONE)
            rv.setTextViewText(R.id.footer, "")
            return
        }
        val running = s.running
        rv.setTextViewText(R.id.badge, if (running.isEmpty()) "" else "${running.size} in background")
        if (running.isEmpty()) {
            empty(rv, "Nothing in the background")
        } else {
            rv.setViewVisibility(R.id.rows, View.VISIBLE)
            rv.setViewVisibility(R.id.empty, View.GONE)
        }
        val height = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, if (kind == Kind.Large) 300 else 160)
        val chrome = if (kind == Kind.Large) 28 + 30 + 66 + 40 else 28 + 30 + 40
        val fit = ((height - chrome) / 40).coerceIn(1, 8)
        val now = System.currentTimeMillis()
        val iconPx = (26 * ctx.resources.displayMetrics.density).toInt()
        for (r in running.take(fit)) {
            val row = RemoteViews(ctx.packageName, R.layout.w_row)
            Apps.icon(ctx, r.meta.pkg, iconPx)?.let { row.setImageViewBitmap(R.id.row_icon, it) }
            row.setTextViewText(R.id.row_name, r.meta.label)
            row.setTextColor(R.id.row_name, p.text)
            row.setTextViewText(R.id.row_detail, Words.activity(r.act, now))
            row.setTextColor(R.id.row_detail, if (r.act.serviceRunning) p.accent else p.dim)
            row.setInt(R.id.row_clear, "setColorFilter", p.dim)
            row.setOnClickPendingIntent(R.id.row_clear, clearOne(ctx, kind, id, r.meta.pkg))
            rv.addView(R.id.rows, row)
        }
        val more = running.size - fit
        rv.setTextViewText(
            R.id.footer,
            when {
                more > 0 -> "+$more more"
                kind == Kind.Medium -> "Data today ${Fmt.bytes(s.today)}"
                else -> "Updated ${android.text.format.DateFormat.getTimeFormat(ctx).format(now)}"
            },
        )
        rv.setViewVisibility(R.id.clear_all, if (running.isEmpty()) View.GONE else View.VISIBLE)
        rv.setOnClickPendingIntent(R.id.clear_all, action(ctx, kind, ACTION_CLEAR_ALL, id))
    }

    private fun tiles(rv: RemoteViews, p: Palette, s: Snapshot) {
        val used = s.device.total - s.device.free
        val pct = if (s.device.total > 0) used * 100 / s.device.total else 0
        val pw = s.power
        val vals = listOf(
            "$pct%" to "Storage · ${Fmt.bytes(s.device.free)} free",
            (if (pw.level < 0) "–" else "${pw.level}%") to (if (pw.charging) "Battery · charging" else "Battery"),
            (if (s.access) Fmt.bytes(s.today) else "–") to "Data today",
        )
        val ids = listOf(
            Triple(R.id.tile1_bg, R.id.tile1_value, R.id.tile1_label),
            Triple(R.id.tile2_bg, R.id.tile2_value, R.id.tile2_label),
            Triple(R.id.tile3_bg, R.id.tile3_value, R.id.tile3_label),
        )
        ids.forEachIndexed { i, (bg, v, l) ->
            rv.setInt(bg, "setColorFilter", p.surface)
            rv.setTextViewText(v, vals[i].first)
            rv.setTextColor(v, p.text)
            rv.setTextViewText(l, vals[i].second)
            rv.setTextColor(l, p.dim)
        }
    }

    private fun net(ctx: Context, rv: RemoteViews, kind: Kind, id: Int, p: Palette, s: Snapshot, opts: Bundle) {
        val span = WidgetPrefs.span(ctx, id)
        rv.setTextViewText(R.id.title, "Data usage")
        rv.setTextViewText(R.id.badge, span.short)
        rv.setTextColor(R.id.badge, p.accent)
        rv.setOnClickPendingIntent(R.id.badge, action(ctx, kind, ACTION_SPAN, id))
        rv.setTextColor(R.id.total, p.text)
        if (!s.access) {
            rv.setTextViewText(R.id.total, "–")
            rv.setTextViewText(R.id.footer, ctx.getString(R.string.w_grant))
            return
        }
        val r = s.report(span)
        val d = ctx.resources.displayMetrics.density
        val wDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
        val hDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 160)
        val w = ((wDp - 28) * d).toInt().coerceIn(120, 1000)
        val h = ((hDp - 28 - 30 - 34 - 6) * d).toInt().coerceIn(30, 600)
        rv.setImageViewBitmap(R.id.chart, Bars.draw(r.bins, w, h, p.accent, p.track))
        rv.setTextViewText(R.id.total, Fmt.bytes(r.total))
        val top = r.apps.firstOrNull { it.data > 0 }
        rv.setTextViewText(
            R.id.footer,
            if (top == null) "No traffic yet" else "Top: ${top.label} ${Fmt.bytes(top.data)}",
        )
        // Keep the chart and the span in step with Timeline: the label says what one bar is.
        rv.setContentDescription(R.id.chart, "Data usage, ${span.label}, ${Timeline.edges(span, System.currentTimeMillis()).size - 1} bars")
    }

    private fun empty(rv: RemoteViews, text: String) {
        rv.setViewVisibility(R.id.rows, View.GONE)
        rv.setViewVisibility(R.id.empty, View.VISIBLE)
        rv.setTextViewText(R.id.empty, text)
    }

    private fun openApp(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx,
        0,
        Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun action(ctx: Context, kind: Kind, act: String, id: Int): PendingIntent = PendingIntent.getBroadcast(
        ctx,
        id,
        Intent(ctx, kind.cls).setAction(act).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .setData(Uri.parse("backstage://$act/$id")),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun clearOne(ctx: Context, kind: Kind, id: Int, pkg: String): PendingIntent = PendingIntent.getBroadcast(
        ctx,
        id,
        Intent(ctx, kind.cls).setAction(ACTION_CLEAR_ONE).putExtra(EXTRA_PKG, pkg)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .setData(Uri.parse("backstage://clear/$id/$pkg")),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
