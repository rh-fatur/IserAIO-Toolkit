package com.hsr.isertoolkit.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

data class ShellResult(val code: Int, val out: String, val err: String) {
    val ok: Boolean get() = code == 0
}

/** Eksekusi perintah shell biasa dan shell root (`su -c`). */
object RootShell {
    /** null = belum pernah dicek. Dicek hanya saat dibutuhkan agar prompt root tidak muncul tiba-tiba. */
    @Volatile
    var knownRoot: Boolean? = null
        private set

    suspend fun exec(command: String, timeoutMs: Long = 10_000): ShellResult = run("su", command, timeoutMs)

    suspend fun sh(command: String, timeoutMs: Long = 5_000): ShellResult = run("sh", command, timeoutMs)

    /** Coba shell biasa (cukup bila app punya izin DUMP/DEVICE_POWER dan sepolicy mengizinkan), lalu root bila ada. */
    suspend fun auto(command: String, timeoutMs: Long = 10_000): ShellResult {
        val r = sh(command, timeoutMs)
        if (r.ok || knownRoot == false) return r
        return if (isRootAvailable()) exec(command, timeoutMs) else r
    }

    suspend fun isRootAvailable(force: Boolean = false): Boolean {
        if (!force) {
            val cached = knownRoot
            if (cached != null) return cached
        }
        val r = exec("id", 20_000)
        val ok = r.ok && r.out.contains("uid=0")
        knownRoot = ok
        return ok
    }

    private suspend fun run(binary: String, command: String, timeoutMs: Long): ShellResult =
        withContext(Dispatchers.IO) {
            try {
                val p = ProcessBuilder(binary, "-c", command).start()
                coroutineScope {
                    val out = async { p.inputStream.bufferedReader().readText() }
                    val err = async { p.errorStream.bufferedReader().readText() }
                    val finished = p.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
                    if (!finished) {
                        p.destroyForcibly()
                        ShellResult(-1, "", "timeout")
                    } else {
                        ShellResult(p.exitValue(), out.await().trim(), err.await().trim())
                    }
                }
            } catch (e: Exception) {
                ShellResult(-1, "", e.message ?: e.javaClass.simpleName)
            }
        }
}
