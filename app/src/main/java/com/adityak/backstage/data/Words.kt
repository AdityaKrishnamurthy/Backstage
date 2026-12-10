package com.adityak.backstage.data

/** Wording shared by the app and the widgets. */
object Words {
    fun activity(a: PkgActivity, now: Long): String = when {
        a.serviceRunning && a.lastUsed == 0L -> "Running a service"
        a.serviceRunning -> "Running a service · used ${Fmt.ago(now - a.lastUsed)}"
        else -> "Used ${Fmt.ago(now - a.lastUsed)}"
    }

    fun cleared(n: Int, kept: Int): String {
        val base = if (n == 1) "Cleared 1 app" else "Cleared $n apps"
        return when (kept) {
            0 -> base
            1 -> "$base. 1 is running a service and keeps going."
            else -> "$base. $kept are running services and keep going."
        }
    }
}
