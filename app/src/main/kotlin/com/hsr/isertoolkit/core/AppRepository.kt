package com.hsr.isertoolkit.core

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

data class AppEntry(val pkg: String, val label: String, val suggested: Boolean)

object AppRepository {
    /** Aplikasi yang paling sering dipakai untuk tweak; dipin di atas jika terpasang. */
    private val suggested = setOf(
        "com.instagram.android", "com.snapchat.android", "com.whatsapp", "com.spotify.music",
        "com.pubg.mobile", "com.tencent.ig", "com.mobile.legends", "com.netflix.mediaclient",
        "com.google.android.apps.photos",
    )

    /** Seluruh aplikasi ber-launcher (kecuali aplikasi ini). Blocking; panggil dari thread IO. */
    fun launcherApps(ctx: Context): List<AppEntry> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val infos = if (Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return infos
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .distinctBy { it.first }
            .filter { it.first != ctx.packageName }
            .map { AppEntry(it.first, it.second, it.first in suggested) }
            .sortedWith(compareByDescending<AppEntry> { it.suggested }.thenBy { it.label.lowercase() })
    }
}
