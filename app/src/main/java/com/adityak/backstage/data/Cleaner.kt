package com.adityak.backstage.data

import android.app.ActivityManager
import android.content.Context

/**
 * Asks Android to stop apps' background processes. This is the only kill switch
 * a normal app gets: it stops cached processes, but an app running a foreground
 * service (music, navigation, a download) keeps going until the user
 * force-stops it from App info.
 */
object Cleaner {
    private const val PREFS = "cleared"

    fun clear(ctx: Context, pkgs: Collection<String>): Int {
        val am = ctx.getSystemService(ActivityManager::class.java) ?: return 0
        val skip = Apps.protectedPackages(ctx)
        val now = System.currentTimeMillis()
        val edit = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        var n = 0
        for (p in pkgs) {
            if (p in skip) continue
            try {
                am.killBackgroundProcesses(p)
                edit.putLong(p, now)
                n++
            } catch (_: SecurityException) {
                // Not allowed for this package; leave it listed.
            }
        }
        edit.apply()
        return n
    }

    fun clearedAt(ctx: Context): Map<String, Long> =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all.mapNotNull { (k, v) ->
            (v as? Long)?.let { k to it }
        }.toMap()
}
