package com.hsr.isertoolkit.core

/** Hasil sebuah aksi sistem. [message] ditampilkan apa adanya ke pengguna. */
data class ActionResult(val ok: Boolean, val message: String) {
    companion object {
        fun ok(message: String = "OK") = ActionResult(true, message)
        fun fail(message: String) = ActionResult(false, message)
    }
}

/** Kutip string untuk shell: 'abc' dengan escape untuk tanda kutip tunggal. */
fun shQuote(s: String): String = "'" + s.replace("'", "'\\''") + "'"
