package com.hsr.isertoolkit.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Dialog konfirmasi (mode aman / aksi berisiko). */
data class Confirm(
    val title: String,
    val message: String,
    val okLabel: String = "Continue",
    val danger: Boolean = true,
    val onOk: () -> Unit,
)

/** Kanal UI bersama: toast dan konfirmasi dapat dipanggil dari ViewModel mana pun. */
object UiBus {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()

    private val _confirm = MutableStateFlow<Confirm?>(null)
    val confirm: StateFlow<Confirm?> = _confirm.asStateFlow()

    fun toast(msg: String) {
        job?.cancel()
        _toast.value = msg
        job = scope.launch { delay(2600); _toast.value = null }
    }

    fun confirm(c: Confirm) { _confirm.value = c }
    fun dismissConfirm() { _confirm.value = null }
}
