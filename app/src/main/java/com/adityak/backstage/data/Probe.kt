package com.adityak.backstage.data

import android.app.ActivityManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.app.usage.StorageStatsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.os.BatteryManager
import android.os.Build
import android.os.Process
import android.os.storage.StorageManager

/** Live reads from the system services. Every call is one-shot: nothing runs in the background. */
object Probe {
    const val RECENT_MS = 3 * 60 * 60 * 1000L
    private const val EVENTS_MS = 24 * 60 * 60 * 1000L

    data class Running(val meta: AppMeta, val act: PkgActivity)

    /** Apps left in the background in the last few hours, plus anything holding a foreground service. */
    fun running(ctx: Context, now: Long = System.currentTimeMillis()): List<Running> {
        if (!Access.hasUsage(ctx)) return emptyList()
        val usm = ctx.getSystemService(UsageStatsManager::class.java) ?: return emptyList()
        val from = now - EVENTS_MS
        val list = ArrayList<Ev>()
        val events = usm.queryEvents(from, now)
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            when (e.eventType) {
                EvType.RESUMED, EvType.PAUSED, EvType.STOPPED, EvType.FGS_START, EvType.FGS_STOP ->
                    list += Ev(e.packageName, e.eventType, e.timeStamp)
            }
        }
        val acts = ActivityFold.fold(list, from, now)
        val skip = Apps.protectedPackages(ctx)
        val cleared = Cleaner.clearedAt(ctx)
        return ActivityFold.background(acts.values.filter { it.pkg !in skip }, now, RECENT_MS) { cleared[it] ?: 0L }
            .mapNotNull { a -> Apps.meta(ctx, a.pkg)?.let { Running(it, a) } }
    }

    data class Screen(val screenMs: Long, val serviceMs: Long, val lastUsed: Long)

    /** Screen and service time per package over [from, to]. */
    fun screenTime(ctx: Context, from: Long, to: Long): Map<String, Screen> {
        if (!Access.hasUsage(ctx)) return emptyMap()
        val usm = ctx.getSystemService(UsageStatsManager::class.java) ?: return emptyMap()
        return usm.queryAndAggregateUsageStats(from, to).mapValues { (_, s) ->
            val svc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) s.totalTimeForegroundServiceUsed else 0L
            Screen(s.totalTimeInForeground, svc, s.lastTimeUsed)
        }
    }

    class Traffic {
        /** Per-uid samples, Wi-Fi and mobile together. */
        val byUid = HashMap<Int, MutableList<Sample>>()
        val wifiBytes = HashMap<Int, Long>()
        val mobileBytes = HashMap<Int, Long>()
        val all = ArrayList<Sample>()
        var wifiTotal = 0L
        var mobileTotal = 0L
    }

    /** Network use per app over [from, to]. Needs usage access for other apps. */
    fun traffic(ctx: Context, from: Long, to: Long): Traffic {
        val t = Traffic()
        if (!Access.hasUsage(ctx)) return t
        val nsm = ctx.getSystemService(NetworkStatsManager::class.java) ?: return t
        @Suppress("DEPRECATION")
        for (type in intArrayOf(ConnectivityManager.TYPE_WIFI, ConnectivityManager.TYPE_MOBILE)) {
            val stats: NetworkStats = try {
                nsm.queryDetails(type, null, from, to)
            } catch (_: Exception) {
                continue // SecurityException without access, RemoteException, or no such network
            }
            val b = NetworkStats.Bucket()
            stats.use {
                while (it.hasNextBucket()) {
                    it.getNextBucket(b)
                    val bytes = b.rxBytes + b.txBytes
                    if (bytes == 0L) continue
                    val s = Sample(b.startTimeStamp, b.endTimeStamp, bytes)
                    t.byUid.getOrPut(b.uid) { ArrayList() } += s
                    t.all += s
                    val per = if (type == ConnectivityManager.TYPE_WIFI) t.wifiBytes else t.mobileBytes
                    per[b.uid] = (per[b.uid] ?: 0L) + bytes
                    if (type == ConnectivityManager.TYPE_WIFI) t.wifiTotal += bytes else t.mobileTotal += bytes
                }
            }
        }
        return t
    }

    data class AppStorage(val app: Long, val data: Long, val cache: Long) {
        val total get() = app + data + cache
    }

    fun storage(ctx: Context, pkg: String): AppStorage? {
        val ssm = ctx.getSystemService(StorageStatsManager::class.java) ?: return null
        return try {
            val s = ssm.queryStatsForPackage(StorageManager.UUID_DEFAULT, pkg, Process.myUserHandle())
            AppStorage(s.appBytes, s.dataBytes - s.cacheBytes, s.cacheBytes)
        } catch (_: Exception) {
            null
        }
    }

    data class Device(val total: Long, val free: Long)

    fun device(ctx: Context): Device {
        val ssm = ctx.getSystemService(StorageStatsManager::class.java)
        return try {
            Device(ssm.getTotalBytes(StorageManager.UUID_DEFAULT), ssm.getFreeBytes(StorageManager.UUID_DEFAULT))
        } catch (_: Exception) {
            val f = ctx.filesDir
            Device(f.totalSpace, f.usableSpace)
        }
    }

    data class Power(val level: Int, val charging: Boolean, val tempC: Float)

    fun battery(ctx: Context): Power {
        val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val temp = (i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        return Power(
            level = if (level < 0 || scale <= 0) -1 else level * 100 / scale,
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL,
            tempC = temp,
        )
    }

    fun memory(ctx: Context): ActivityManager.MemoryInfo {
        val mi = ActivityManager.MemoryInfo()
        ctx.getSystemService(ActivityManager::class.java)?.getMemoryInfo(mi)
        return mi
    }
}
