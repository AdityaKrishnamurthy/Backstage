package com.adityak.backstage.data

import android.content.Context

/** Per-app usage over a span: what the Apps tab and the large widget show. */
data class AppUsage(
    val pkg: String?,
    val uid: Int,
    val label: String,
    val screenMs: Long,
    val serviceMs: Long,
    val wifi: Long,
    val mobile: Long,
    var battery: Double = 0.0,
    var storage: Probe.AppStorage? = null,
) {
    val data get() = wifi + mobile
}

data class NetReport(
    val span: Span,
    val edges: LongArray,
    val bins: LongArray,
    val wifi: Long,
    val mobile: Long,
    val apps: List<AppUsage>,
    val byUid: Map<Int, List<Sample>>,
) {
    val total get() = wifi + mobile

    fun binsFor(uid: Int?): LongArray =
        if (uid == null) bins else Timeline.spread(byUid[uid].orEmpty(), edges)
}

object Report {
    fun build(ctx: Context, span: Span, now: Long = System.currentTimeMillis()): NetReport {
        val edges = Timeline.edges(span, now)
        val from = edges.first()
        val t = Probe.traffic(ctx, from, now)
        val screen = Probe.screenTime(ctx, from, now)

        val rows = HashMap<String, AppUsage>()
        val anon = ArrayList<AppUsage>()
        for (uid in (t.wifiBytes.keys + t.mobileBytes.keys)) {
            val (pkg, label) = Apps.labelForUid(ctx, uid)
            val u = AppUsage(pkg, uid, label, 0, 0, t.wifiBytes[uid] ?: 0, t.mobileBytes[uid] ?: 0)
            if (pkg == null) anon += u else rows[pkg] = u
        }
        for ((pkg, s) in screen) {
            if (s.screenMs <= 0 && s.serviceMs <= 0) continue
            val r = rows[pkg]
            if (r != null) {
                rows[pkg] = r.copy(screenMs = s.screenMs, serviceMs = s.serviceMs)
            } else {
                val m = Apps.meta(ctx, pkg) ?: continue
                rows[pkg] = AppUsage(pkg, m.uid, m.label, s.screenMs, s.serviceMs, 0, 0)
            }
        }
        val all = rows.values + anon
        val shares = BatteryEstimate.shares(
            all.map { BatteryEstimate.Load(it.pkg ?: "uid:${it.uid}", it.screenMs, it.serviceMs, it.data) },
        )
        all.forEach { it.battery = shares[it.pkg ?: "uid:${it.uid}"] ?: 0.0 }
        return NetReport(
            span = span,
            edges = edges,
            bins = Timeline.spread(t.all, edges),
            wifi = t.wifiTotal,
            mobile = t.mobileTotal,
            apps = all.sortedByDescending { it.data },
            byUid = t.byUid,
        )
    }

    /** The report's apps plus every launchable app that had no activity in the span. */
    fun withInstalled(ctx: Context, r: NetReport): List<AppUsage> {
        val have = r.apps.mapNotNull { it.pkg }.toHashSet()
        val extra = Apps.launchable(ctx).filter { it !in have && it != ctx.packageName }.mapNotNull { pkg ->
            Apps.meta(ctx, pkg)?.let { AppUsage(pkg, it.uid, it.label, 0, 0, 0, 0) }
        }
        return r.apps.map { it.copy(storage = it.storage) } + extra
    }

    /** Storage per app is a slow call per package, so it is only filled in on demand. */
    fun fillStorage(ctx: Context, apps: List<AppUsage>) {
        apps.forEach { a -> if (a.storage == null && a.pkg != null) a.storage = Probe.storage(ctx, a.pkg) }
    }
}
