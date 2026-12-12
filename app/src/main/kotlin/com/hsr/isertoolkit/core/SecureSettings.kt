package com.hsr.isertoolkit.core

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Akses Settings.Global / Settings.Secure. Tulis: WRITE_SECURE_SETTINGS -> fallback root. */
class SecureSettings(private val ctx: Context) {

    fun hasPermission(): Boolean =
        ctx.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    fun getGlobal(name: String): String? =
        try { Settings.Global.getString(ctx.contentResolver, name) } catch (e: Exception) { null }

    fun getSecure(name: String): String? =
        try { Settings.Secure.getString(ctx.contentResolver, name) } catch (e: Exception) { null }

    suspend fun putGlobal(name: String, value: String): ActionResult = put("global", name, value)

    suspend fun putSecure(name: String, value: String): ActionResult = put("secure", name, value)

    suspend fun putSystem(name: String, value: String): ActionResult = put("system", name, value)

    fun getSystem(name: String): String? =
        try { Settings.System.getString(ctx.contentResolver, name) } catch (e: Exception) { null }

    private suspend fun put(table: String, name: String, value: String): ActionResult =
        withContext(Dispatchers.IO) {
            if (hasPermission()) {
                try {
                    val done = when (table) {
                        "global" -> Settings.Global.putString(ctx.contentResolver, name, value)
                        "system" -> Settings.System.putString(ctx.contentResolver, name, value)
                        else -> Settings.Secure.putString(ctx.contentResolver, name, value)
                    }
                    if (done) return@withContext ActionResult.ok("$table/$name=$value")
                } catch (e: Exception) { /* coba root */ }
            }
            if (RootShell.isRootAvailable()) {
                val r = RootShell.exec("settings put $table ${shQuote(name)} ${shQuote(value)}")
                return@withContext if (r.ok) {
                    ActionResult.ok("$table/$name=$value (root)")
                } else {
                    ActionResult.fail("settings put gagal: ${r.err}")
                }
            }
            ActionResult.fail("Butuh izin WRITE_SECURE_SETTINGS (lihat Settings → System) atau root")
        }
}
