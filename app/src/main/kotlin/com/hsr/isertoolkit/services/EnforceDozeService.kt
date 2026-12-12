package com.hsr.isertoolkit.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.hsr.isertoolkit.R
import com.hsr.isertoolkit.core.RootShell
import com.hsr.isertoolkit.data.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Enforce Doze: saat layar mati (setelah jeda), paksa deep idle dan opsional matikan sensor/WiFi/data.
 * Perintah dijalankan lewat shell biasa (butuh izin DUMP + DEVICE_POWER dari privapp) dengan fallback root.
 */
class EnforceDozeService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pending: Job? = null
    private var forced = false
    private lateinit var prefs: Prefs

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                Intent.ACTION_SCREEN_OFF -> schedule()
                Intent.ACTION_SCREEN_ON -> { pending?.cancel(); scope.launch { release() } }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Enforce Doze", NotificationManager.IMPORTANCE_MIN))
        val n = Notification.Builder(this, CHANNEL)
            .setContentTitle("Enforce Doze aktif")
            .setContentText("Memaksa deep idle saat layar mati")
            .setSmallIcon(R.drawable.ic_qs_doze)
            .setOngoing(true)
            .build()
        if (android.os.Build.VERSION.SDK_INT >= 34) {
            ServiceCompat.startForeground(this, 41, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(41, n)
        }
        registerReceiver(receiver, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_SCREEN_ON)
        })
    }

    private fun schedule() {
        pending?.cancel()
        pending = scope.launch {
            delay(prefs.int("doze.delay", 30) * 1000L)
            engage()
        }
    }

    private suspend fun engage() {
        val r = RootShell.auto("dumpsys deviceidle force-idle deep")
        forced = r.ok
        if (!forced) { prefs.setStr("doze.error", r.err.ifEmpty { r.out }.take(120)); return }
        prefs.setStr("doze.error", "")
        if (prefs.bool("doze.sensors")) RootShell.auto("dumpsys sensorservice restrict")
        if (prefs.bool("doze.data")) RootShell.auto("svc data disable")
        if (prefs.bool("doze.wifi")) RootShell.auto("svc wifi disable")
    }

    private suspend fun release() {
        if (!forced) return
        forced = false
        if (prefs.bool("doze.sensors")) RootShell.auto("dumpsys sensorservice enable")
        RootShell.auto("dumpsys deviceidle unforce")
        if (prefs.bool("doze.data")) RootShell.auto("svc data enable")
        if (prefs.bool("doze.wifi")) RootShell.auto("svc wifi enable")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        try { unregisterReceiver(receiver) } catch (e: Exception) { /* sudah dilepas */ }
        scope.launch { release(); scope.cancel() }
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "enforce_doze"

        /** Mulai/hentikan layanan sesuai pengaturan tersimpan. */
        fun sync(ctx: Context) {
            val i = Intent(ctx, EnforceDozeService::class.java)
            try {
                if (Prefs(ctx).bool("doze.enabled")) ctx.startForegroundService(i) else ctx.stopService(i)
            } catch (e: Exception) { /* app di latar belakang tanpa izin memulai FGS */ }
        }
    }
}
