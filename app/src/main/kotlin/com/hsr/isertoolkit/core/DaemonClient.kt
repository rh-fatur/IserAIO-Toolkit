package com.hsr.isertoolkit.core

import android.net.LocalSocket
import android.net.LocalSocketAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Klien daemon vendor (/dev/socket/hsr_daemon). Protokol: satu baris "CMD:VALUE\n", balasan satu baris.
 * Balasan berawalan FAIL/ERR dianggap gagal. Daemon yang tidak ada = gagal dengan pesan jelas.
 */
object DaemonClient {
    const val SOCKET_PATH = "/dev/socket/hsr_daemon"

    suspend fun send(command: String, value: String = ""): ActionResult = withContext(Dispatchers.IO) {
        var socket: LocalSocket? = null
        try {
            socket = LocalSocket()
            socket.connect(LocalSocketAddress(SOCKET_PATH, LocalSocketAddress.Namespace.FILESYSTEM))
            socket.soTimeout = 3000
            socket.outputStream.write("$command:$value\n".toByteArray())
            socket.outputStream.flush()
            val resp = BufferedReader(InputStreamReader(socket.inputStream)).readLine()
            when {
                resp == null -> ActionResult.fail("Daemon tidak merespons")
                resp.startsWith("FAIL") || resp.startsWith("ERR") -> ActionResult.fail(resp)
                else -> ActionResult.ok(resp)
            }
        } catch (e: Exception) {
            ActionResult.fail("Daemon offline (${e.message ?: e.javaClass.simpleName})")
        } finally {
            try { socket?.close() } catch (e: Exception) { /* abaikan */ }
        }
    }

    suspend fun ping(): ActionResult = send("GET_STATUS")
}
