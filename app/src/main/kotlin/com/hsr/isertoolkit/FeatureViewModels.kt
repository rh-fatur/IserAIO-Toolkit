package com.hsr.isertoolkit

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hsr.isertoolkit.core.ActionResult
import com.hsr.isertoolkit.core.BatteryInfo
import com.hsr.isertoolkit.core.BatteryTuner
import com.hsr.isertoolkit.core.Cluster
import com.hsr.isertoolkit.core.ClusterCfg
import com.hsr.isertoolkit.core.Confirm
import com.hsr.isertoolkit.core.CpuTuner
import com.hsr.isertoolkit.core.DisplayTuner
import com.hsr.isertoolkit.core.IoDev
import com.hsr.isertoolkit.core.IoTuner
import com.hsr.isertoolkit.core.NightLight
import com.hsr.isertoolkit.core.ThermalTuner
import com.hsr.isertoolkit.core.UiBus
import com.hsr.isertoolkit.data.Prefs
import com.hsr.isertoolkit.services.EnforceDozeService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun Application.safety(): Boolean = Prefs(this).safetyMode

/** Tampilkan konfirmasi hanya bila mode aman aktif. */
private fun Application.guarded(title: String, msg: String, ok: String = "Apply", action: () -> Unit) {
    if (safety()) UiBus.confirm(Confirm(title, msg, ok, true, action)) else action()
}

// =============================================================== CPU

data class CpuUi(
    val loading: Boolean = true,
    val clusters: List<Cluster> = emptyList(),
    val draft: Map<Int, ClusterCfg> = emptyMap(),
    val preset: String = "",
    val advanced: Boolean = false,
    val busy: Boolean = false,
)

class CpuViewModel(private val app: Application) : AndroidViewModel(app) {
    private val tuner = CpuTuner(app)
    private val prefs = Prefs(app)
    private val _ui = MutableStateFlow(CpuUi())
    val ui: StateFlow<CpuUi> = _ui.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            val cl = withContext(Dispatchers.IO) { tuner.scan() }
            val saved = tuner.saved()
            _ui.update {
                it.copy(
                    loading = false, clusters = cl, preset = prefs.str("cpu.preset"),
                    draft = cl.associate { c -> c.policy to (saved?.get(c.policy) ?: ClusterCfg(c.gov, c.min, c.max)) },
                )
            }
        }
    }

    fun setAdvanced(on: Boolean) = _ui.update { it.copy(advanced = on) }

    fun edit(policy: Int, cfg: ClusterCfg) = _ui.update { it.copy(draft = it.draft + (policy to cfg), preset = "") }

    fun applyPreset(name: String) {
        val go: () -> Unit = {
            val plan = tuner.plan(name, _ui.value.clusters)
            _ui.update { it.copy(draft = plan, preset = name) }
            commit(plan, name)
        }
        if (name == "performance") app.guarded("Performance preset", "Clocks stay at maximum. Expect more heat and faster battery drain.", "Apply", go) else go()
    }

    fun applyDraft() = app.guarded(
        "Apply CPU limits?", "Very low maximum clocks can make the phone feel frozen. You can reset with the Balanced preset.", "Apply",
    ) { commit(_ui.value.draft, "") }

    private fun commit(cfg: Map<Int, ClusterCfg>, preset: String) {
        _ui.update { it.copy(busy = true) }
        viewModelScope.launch {
            val r = tuner.apply(cfg, _ui.value.clusters)
            if (r.ok) prefs.setStr("cpu.preset", preset)
            UiBus.toast(r.message)
            _ui.update { it.copy(busy = false) }
            if (r.ok) refreshQuiet()
        }
    }

    private suspend fun refreshQuiet() {
        val cl = withContext(Dispatchers.IO) { tuner.scan() }
        _ui.update { it.copy(clusters = cl) }
    }
}

// =============================================================== I/O

data class IoUi(val loading: Boolean = true, val devs: List<IoDev> = emptyList(), val choice: Map<String, String> = emptyMap(), val busy: Boolean = false)

class IoViewModel(app: Application) : AndroidViewModel(app) {
    private val tuner = IoTuner(app)
    private val _ui = MutableStateFlow(IoUi())
    val ui: StateFlow<IoUi> = _ui.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            val d = withContext(Dispatchers.IO) { tuner.scan() }
            _ui.update { it.copy(loading = false, devs = d, choice = d.associate { x -> x.name to x.current }) }
        }
    }

    fun pick(dev: String, sched: String) = _ui.update { it.copy(choice = it.choice + (dev to sched)) }

    fun apply() {
        _ui.update { it.copy(busy = true) }
        viewModelScope.launch {
            val r = tuner.apply(_ui.value.choice)
            UiBus.toast(r.message)
            _ui.update { it.copy(busy = false) }
            if (r.ok) refresh()
        }
    }
}

// =============================================================== Thermal

data class ThermalUi(val mode: String = "default", val capC: Int = 45, val adaptiveC: Int = 44, val busy: Boolean = false)

class ThermalViewModel(private val app: Application) : AndroidViewModel(app) {
    private val tuner = ThermalTuner(app)
    private val _ui = MutableStateFlow(ThermalUi(tuner.mode, tuner.capC, tuner.adaptiveC))
    val ui: StateFlow<ThermalUi> = _ui.asStateFlow()

    fun setCap(v: Int) = _ui.update { it.copy(capC = v) }
    fun setAdaptive(v: Int) { tuner.adaptiveC = v; _ui.update { it.copy(adaptiveC = v) } }

    fun setMode(mode: String) {
        val go: () -> Unit = {
            _ui.update { it.copy(busy = true) }
            viewModelScope.launch {
                val r = tuner.apply(mode, _ui.value.capC)
                UiBus.toast(if (r.ok) "Thermal mode: $mode" else r.message)
                _ui.update { it.copy(mode = tuner.mode, busy = false) }
            }
        }
        if (mode == "disabled") app.guarded("Disable thermal control?", "The chip will no longer slow down when hot. Sustained heat can damage the battery.", "Disable", go)
        else if (mode == "custom") app.guarded("Custom thermal limit?", "A limit that is too high lets the phone run hot before it slows down.", "Apply", go)
        else go()
    }
}

// =============================================================== Display

data class DisplayUi(
    val native: Pair<Int, Int> = 0 to 0,
    val current: Pair<Int, Int> = 0 to 0,
    val presets: List<Triple<Int, Int, Int>> = emptyList(),
    val pendingPct: Int? = null,
    val countdown: Int = 0,
    val rates: List<Int> = emptyList(),
    val lockedRate: Int? = null,
    val night: NightLight = NightLight(false, 3000, 0, 22 * 60, 6 * 60),
    val dimOn: Boolean = false,
    val dimLevel: Int = 50,
    val colorOn: Boolean = false,
    val r: Int = 100, val g: Int = 100, val b: Int = 100, val sat: Int = 100, val warm: Int = 0,
    val busy: Boolean = false,
)

class DisplayViewModel(private val app: Application) : AndroidViewModel(app) {
    private val tuner = DisplayTuner(app)
    private val prefs = Prefs(app)
    private val _ui = MutableStateFlow(DisplayUi())
    val ui: StateFlow<DisplayUi> = _ui.asStateFlow()
    private var countdownJob: Job? = null
    private var previous: Pair<Int, Int>? = null

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            val snap = withContext(Dispatchers.IO) {
                val d = tuner.readDim()
                DisplayUi(
                    native = tuner.nativeSize(), current = tuner.currentSize(), presets = tuner.presets(),
                    rates = tuner.refreshRates(), lockedRate = tuner.lockedRate(), night = tuner.readNight(),
                    dimOn = d.first, dimLevel = d.second, colorOn = prefs.bool("color.on"),
                    r = prefs.int("color.r", 100), g = prefs.int("color.g", 100), b = prefs.int("color.b", 100),
                    sat = prefs.int("color.sat", 100), warm = prefs.int("color.warm", 0),
                )
            }
            _ui.update { snap.copy(pendingPct = it.pendingPct, countdown = it.countdown) }
        }
    }

    // ----- resolusi (dengan konfirmasi 15 detik, otomatis kembali bila tidak dikonfirmasi)

    fun pickResolution(pct: Int, w: Int, h: Int) {
        app.guarded("Change resolution?", "The screen will switch to $w x $h. If you do not confirm within 15 seconds it returns by itself.", "Change") {
            viewModelScope.launch {
                previous = _ui.value.current
                val r = tuner.setSize(w, h)
                if (!r.ok) { UiBus.toast(r.message); return@launch }
                _ui.update { it.copy(pendingPct = pct, countdown = 15, current = w to h) }
                countdownJob?.cancel()
                countdownJob = launch {
                    for (i in 15 downTo 1) { _ui.update { it.copy(countdown = i) }; delay(1000) }
                    revertResolution()
                }
            }
        }
    }

    fun confirmResolution() {
        countdownJob?.cancel()
        _ui.update { it.copy(pendingPct = null, countdown = 0) }
        UiBus.toast("Resolution kept")
    }

    fun revertResolution() {
        countdownJob?.cancel()
        viewModelScope.launch {
            val prev = previous
            val r = if (prev == null || prev == _ui.value.native) tuner.resetSize() else tuner.setSize(prev.first, prev.second)
            _ui.update { it.copy(pendingPct = null, countdown = 0, current = prev ?: it.native) }
            UiBus.toast(if (r.ok) "Resolution restored" else r.message)
        }
    }

    fun resetResolution() {
        viewModelScope.launch {
            val r = tuner.resetSize()
            _ui.update { it.copy(current = it.native, pendingPct = null) }
            UiBus.toast(r.message)
        }
    }

    // ----- refresh rate

    fun lockRate(rate: Int?) {
        viewModelScope.launch {
            val r = tuner.lockRate(rate)
            if (r.ok && rate != null) prefs.setInt("refresh.pref", rate)
            UiBus.toast(r.message)
            _ui.update { it.copy(lockedRate = tuner.lockedRate()) }
        }
    }

    // ----- Eye Care (Night Light)

    fun setNight(n: NightLight) {
        _ui.update { it.copy(night = n) }
        viewModelScope.launch {
            val r = tuner.writeNight(n)
            if (!r.ok) UiBus.toast(r.message)
        }
    }

    fun editNight(n: NightLight) = _ui.update { it.copy(night = n) }

    // ----- Extra Dim

    fun setDim(on: Boolean, level: Int) {
        _ui.update { it.copy(dimOn = on, dimLevel = level) }
        viewModelScope.launch {
            val r = tuner.writeDim(on, level)
            if (!r.ok) UiBus.toast(r.message)
        }
    }

    // ----- warna

    fun editColor(r: Int = _ui.value.r, g: Int = _ui.value.g, b: Int = _ui.value.b, sat: Int = _ui.value.sat, warm: Int = _ui.value.warm) =
        _ui.update { it.copy(r = r, g = g, b = b, sat = sat, warm = warm) }

    fun applyColor(on: Boolean) {
        val s = _ui.value
        _ui.update { it.copy(colorOn = on, busy = true) }
        viewModelScope.launch {
            val r = tuner.applyColor(on, s.r, s.g, s.b, s.sat, s.warm)
            UiBus.toast(r.message)
            _ui.update { it.copy(busy = false, colorOn = if (r.ok) on else !on) }
        }
    }

    fun resetColor() {
        _ui.update { it.copy(r = 100, g = 100, b = 100, sat = 100, warm = 0) }
        applyColor(false)
    }

    fun presetColor(name: String) {
        when (name) {
            "warm" -> editColor(100, 94, 82, 100, 40)
            "cool" -> editColor(94, 98, 100, 100, -40)
            "vivid" -> editColor(100, 100, 100, 130, 0)
            "soft" -> editColor(100, 100, 100, 80, 10)
        }
        applyColor(true)
    }
}

// =============================================================== Baterai + Doze

data class BatteryUi(
    val info: BatteryInfo? = null,
    val limit: Int = 100,
    val resume: Int = 90,
    val bypass: Boolean = false,
    val limitNode: Boolean = false,
    val bypassNode: Boolean = false,
    val force: Boolean = false,
    val dozeOn: Boolean = false,
    val dozeDelay: Int = 30,
    val dozeSensors: Boolean = false,
    val dozeWifi: Boolean = false,
    val dozeData: Boolean = false,
    val dozeError: String = "",
    val busy: Boolean = false,
)

class BatteryViewModel(private val app: Application) : AndroidViewModel(app) {
    private val tuner = BatteryTuner(app)
    private val prefs = Prefs(app)
    private val _ui = MutableStateFlow(snapshot())
    val ui: StateFlow<BatteryUi> = _ui.asStateFlow()

    private fun snapshot() = BatteryUi(
        limit = tuner.limit, resume = tuner.resume, bypass = tuner.bypass, force = tuner.forceControls,
        dozeOn = prefs.bool("doze.enabled"), dozeDelay = prefs.int("doze.delay", 30),
        dozeSensors = prefs.bool("doze.sensors"), dozeWifi = prefs.bool("doze.wifi"), dozeData = prefs.bool("doze.data"),
    )

    /** Dipanggil berkala saat layar terbuka. */
    fun refresh() {
        viewModelScope.launch {
            val (info, ln, bn) = withContext(Dispatchers.IO) { Triple(tuner.read(), tuner.limitNodeVisible(), tuner.bypassNodeVisible()) }
            _ui.update { it.copy(info = info, limitNode = ln, bypassNode = bn, dozeError = prefs.str("doze.error")) }
        }
    }

    fun setLimit(v: Int) = _ui.update { it.copy(limit = v, resume = minOf(it.resume, v - 1)) }
    fun setResume(v: Int) = _ui.update { it.copy(resume = minOf(v, it.limit - 1)) }

    fun setForce(on: Boolean) { tuner.forceControls = on; _ui.update { it.copy(force = on) } }

    fun applyCharge(bypass: Boolean = _ui.value.bypass) {
        val s = _ui.value
        _ui.update { it.copy(busy = true, bypass = bypass) }
        viewModelScope.launch {
            val r: ActionResult = tuner.apply(s.limit, s.resume, bypass)
            UiBus.toast(r.message)
            _ui.update { it.copy(busy = false, bypass = if (r.ok) bypass else tuner.bypass) }
        }
    }

    fun toggleBypass(on: Boolean) {
        if (on) app.guarded("Bypass charging", "Charging is paused and the phone runs from the charger. If the node does not support it, charging may stop completely until you turn this off.", "Turn on") { applyCharge(true) }
        else applyCharge(false)
    }

    // ----- Enforce Doze

    fun setDoze(on: Boolean) {
        prefs.setBool("doze.enabled", on)
        _ui.update { it.copy(dozeOn = on) }
        EnforceDozeService.sync(app)
    }

    fun setDozeDelay(v: Int) { prefs.setInt("doze.delay", v); _ui.update { it.copy(dozeDelay = v) } }
    fun setDozeOpt(key: String, on: Boolean) {
        prefs.setBool("doze.$key", on)
        _ui.update {
            when (key) {
                "sensors" -> it.copy(dozeSensors = on)
                "wifi" -> it.copy(dozeWifi = on)
                else -> it.copy(dozeData = on)
            }
        }
    }
}
