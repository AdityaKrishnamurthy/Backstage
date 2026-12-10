package com.adityak.backstage.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.adityak.backstage.data.Cleaner
import com.adityak.backstage.data.Probe
import com.adityak.backstage.data.Words
import kotlin.concurrent.thread

/**
 * Widgets update every 30 minutes (the system minimum), when resized, and when
 * tapped. Work runs on a short-lived thread under goAsync, never in a service.
 */
abstract class BaseWidget(private val kind: Kind) : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) =
        async { Widgets.render(ctx, kind, ids) }

    override fun onAppWidgetOptionsChanged(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle) =
        async { Widgets.render(ctx, kind, intArrayOf(id)) }

    override fun onDeleted(ctx: Context, ids: IntArray) = ids.forEach { WidgetPrefs.remove(ctx, it) }

    override fun onReceive(ctx: Context, intent: Intent) {
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        when (intent.action) {
            Widgets.ACTION_CLEAR_ALL -> async {
                val running = Probe.running(ctx)
                val n = Cleaner.clear(ctx, running.map { it.meta.pkg })
                val kept = running.count { it.act.serviceRunning }
                toast(ctx, Words.cleared(n, kept))
                Widgets.refreshAll(ctx)
            }
            Widgets.ACTION_CLEAR_ONE -> async {
                val pkg = intent.getStringExtra(Widgets.EXTRA_PKG) ?: return@async
                val service = Probe.running(ctx).any { it.meta.pkg == pkg && it.act.serviceRunning }
                Cleaner.clear(ctx, listOf(pkg))
                if (service) toast(ctx, "Still running a service. Force-stop it in App info.")
                Widgets.refreshAll(ctx)
            }
            Widgets.ACTION_REFRESH -> async { Widgets.refreshAll(ctx) }
            Widgets.ACTION_SPAN -> async {
                WidgetPrefs.setSpan(ctx, id, WidgetPrefs.span(ctx, id).next())
                Widgets.render(ctx, kind, intArrayOf(id))
            }
            else -> super.onReceive(ctx, intent)
        }
    }

    private fun async(block: () -> Unit) {
        val pending = goAsync()
        thread(name = "widget") {
            try {
                block()
            } finally {
                pending.finish()
            }
        }
    }

    private fun toast(ctx: Context, text: String) =
        Handler(Looper.getMainLooper()).post { Toast.makeText(ctx, text, Toast.LENGTH_SHORT).show() }
}

class SmallWidget : BaseWidget(Kind.Small)
class MediumWidget : BaseWidget(Kind.Medium)
class LargeWidget : BaseWidget(Kind.Large)
class NetWidget : BaseWidget(Kind.Net)
