package com.adityak.backstage.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.util.LruCache
import androidx.core.graphics.drawable.toBitmap

data class AppMeta(val pkg: String, val label: String, val uid: Int, val system: Boolean)

/** Labels and icons, cached for the life of the process. */
object Apps {
    private val meta = HashMap<String, AppMeta?>()
    private val icons = LruCache<String, Bitmap>(64)

    fun meta(ctx: Context, pkg: String): AppMeta? = synchronized(meta) {
        meta.getOrPut(pkg) {
            try {
                val pm = ctx.packageManager
                val ai = pm.getApplicationInfo(pkg, 0)
                AppMeta(
                    pkg = pkg,
                    label = pm.getApplicationLabel(ai).toString(),
                    uid = ai.uid,
                    system = ai.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0,
                )
            } catch (_: PackageManager.NameNotFoundException) {
                null
            }
        }
    }

    fun icon(ctx: Context, pkg: String, px: Int): Bitmap? {
        val key = "$pkg@$px"
        icons.get(key)?.let { return it }
        return try {
            ctx.packageManager.getApplicationIcon(pkg).toBitmap(px, px).also { icons.put(key, it) }
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }

    /** Apps with a launcher entry: the ones a person would recognise. */
    fun launchable(ctx: Context): Set<String> {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return ctx.packageManager.queryIntentActivities(i, 0).map { it.activityInfo.packageName }.toSet()
    }

    /** Packages that must never be cleared: the home screen, System UI and ourselves. */
    fun protectedPackages(ctx: Context): Set<String> {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val launcher = ctx.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName
        return setOfNotNull(ctx.packageName, launcher, "com.android.systemui", "android")
    }

    /** First package name for a uid, or a readable name for shared/system uids. */
    fun labelForUid(ctx: Context, uid: Int): Pair<String?, String> = when (uid) {
        UID_REMOVED -> null to "Removed apps"
        UID_TETHERING -> null to "Hotspot and tethering"
        android.os.Process.SYSTEM_UID -> null to "Android system"
        else -> {
            val pkgs = ctx.packageManager.getPackagesForUid(uid).orEmpty()
            val m = pkgs.firstNotNullOfOrNull { meta(ctx, it) }
            if (m == null) null to "uid $uid" else m.pkg to (if (pkgs.size > 1) "${m.label} and others" else m.label)
        }
    }

    // NetworkStats.Bucket.UID_REMOVED / UID_TETHERING
    private const val UID_REMOVED = -4
    private const val UID_TETHERING = -5
}
