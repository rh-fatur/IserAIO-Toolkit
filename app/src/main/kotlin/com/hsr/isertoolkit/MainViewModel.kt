package com.hsr.isertoolkit

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlin.math.roundToInt
import com.hsr.isertoolkit.core.ActionResult
import com.hsr.isertoolkit.core.Confirm
import com.hsr.isertoolkit.core.PerAppExport
import com.hsr.isertoolkit.core.ThermalTuner
import com.hsr.isertoolkit.core.UiBus
import com.hsr.isertoolkit.core.AppEntry
import com.hsr.isertoolkit.core.AppRepository
import com.hsr.isertoolkit.core.DaemonClient
import com.hsr.isertoolkit.core.DeviceInfo
import com.hsr.isertoolkit.core.DeviceInfoReader
import com.hsr.isertoolkit.core.FlashlightController
import com.hsr.isertoolkit.core.InitBridge
import com.hsr.isertoolkit.core.RomDetector
import com.hsr.isertoolkit.core.RomInfo
import com.hsr.isertoolkit.core.RootShell
import com.hsr.isertoolkit.core.StatsReader
import com.hsr.isertoolkit.core.SystemController
import com.hsr.isertoolkit.core.SystemProps
import com.hsr.isertoolkit.core.SystemStats
import com.hsr.isertoolkit.data.COOLDOWN_SECONDS
import com.hsr.isertoolkit.data.CustomPropKeys
import com.hsr.isertoolkit.data.DevicePresets
import com.hsr.isertoolkit.data.Levels
import com.hsr.isertoolkit.data.Prefs
import com.hsr.isertoolkit.data.SpoofTargets
import com.hsr.isertoolkit.data.Tweaks
import com.hsr.isertoolkit.data.presetByName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class EnvStatus(
    /** null = belum dicek (pengecekan root memunculkan prompt, jadi dilakukan atas permintaan). */
    val root: Boolean? = null,
    val daemon: Boolean? = null,
    val secureGranted: Boolean = false,
    val rebootGranted: Boolean = false,
    val gameModeGranted: Boolean = false,
    val powerSaverGranted: Boolean = false,
    val initReady: Boolean = false,
)

data class UiState(
    val themeId: String = "mountains",
    val activeTab: String = "home",
    val activeProfile: String = "balanced",
    val displayName: String = "haiser",
    val device: DeviceInfo? = null,
    val rom: RomInfo = RomInfo("aosp", 0, 0),
    val romOverride: String = "auto",
    val stats: SystemStats? = null,
    val toggles: Map<String, Boolean> = emptyMap(),
    val levels: Map<String, Int> = emptyMap(),
    val busy: Set<String> = emptySet(),
    val flashMode: String = "",
    val flashNote: String? = null,
    val screenLight: Boolean = false,
    val cooldownRemaining: Int? = null,
    val toast: String? = null,
    val restartPrompt: String? = null,
    val spoofEnabled: Map<String, Boolean> = emptyMap(),
    val spoofDevice: Map<String, String> = emptyMap(),
    val customProps: Map<String, String> = emptyMap(),
    val spoofOriginals: Map<String, String> = emptyMap(),
    val apps: List<AppEntry> = emptyList(),
    val appsLoading: Boolean = true,
    val appQuery: String = "",
    val perApp: Map<String, Map<String, Boolean>> = emptyMap(),
    val env: EnvStatus = EnvStatus(),
    val stack: List<String> = emptyList(),
    val showSetup: Boolean = false,
    val safety: Boolean = true,
    val language: String = "auto",
    val bootNote: String = "",
    val perAppPresets: Map<String, String> = emptyMap(),
)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = Prefs(app)
    private val ctl = SystemController(app)
    private val statsReader = StatsReader(app)
    private val flash = FlashlightController(app)

    private val _state = MutableStateFlow(initialState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var foreground = true
    private var cooldownJob: Job? = null
    private var flashJob: Job? = null
    private var blurForcedByBattery = false
    private var flashUsesHardware = false
    private var flashUsesDaemon = false

    val secureGrantCommand: String =
        "adb shell pm grant ${app.packageName} android.permission.WRITE_SECURE_SETTINGS"

    private fun initialState(): UiState {
        val toggles = Tweaks.all.mapNotNull { d -> prefs.toggle(d.id)?.let { d.id to it } }.toMap()
        return UiState(
            themeId = prefs.themeId,
            activeProfile = prefs.activeProfile,
            displayName = prefs.displayName,
            romOverride = prefs.romOverride,
            showSetup = !prefs.setupDone,
            safety = prefs.safetyMode,
            language = prefs.language,
            bootNote = prefs.str("boot.last"),
            perAppPresets = loadPresets(),
            toggles = toggles,
            levels = loadLevelsFromPrefs(),
            spoofEnabled = SpoofTargets.associate { it.id to prefs.spoofEnabled(it.id) },
            spoofDevice = SpoofTargets.mapNotNull { t -> prefs.spoofDevice(t.id)?.let { t.id to it } }.toMap(),
            customProps = CustomPropKeys.associateWith { prefs.customProp(it) },
            perApp = prefs.perApp(),
            env = envPerms(EnvStatus()),
        )
    }

    private fun envPerms(e: EnvStatus): EnvStatus = e.copy(
        secureGranted = ctl.secure.hasPermission(),
        rebootGranted = ctl.hasPerm("android.permission.REBOOT"),
        gameModeGranted = ctl.hasPerm(SystemController.PERM_GAME_MODE),
        powerSaverGranted = ctl.hasPerm(SystemController.PERM_POWER_SAVER),
    )

    private fun loadPresets(): Map<String, String> =
        prefs.allWithPrefix("pa_preset|").mapNotNull { (k, v) -> (v as? String)?.let { k.removePrefix("pa_preset|") to it } }.toMap()

    private fun loadLevelsFromPrefs(): Map<String, Int> = mapOf(
        Levels.HYPER_V to prefs.level(Levels.HYPER_V, 2),
        Levels.HYPER_C to prefs.level(Levels.HYPER_C, 2),
        Levels.HYPER_G to prefs.level(Levels.HYPER_G, 2),
        Levels.OPLUS to prefs.level(Levels.OPLUS, 3),
    )

    init {
        flash.onAllOff = { onTorchAllOff() }
        viewModelScope.launch { loadSystemInfo() }
        viewModelScope.launch { loadApps() }
        viewModelScope.launch {
            while (isActive) {
                if (foreground) {
                    val s = try { statsReader.read() } catch (e: Exception) { null }
                    if (s != null) {
                        _state.update { it.copy(stats = s) }
                        adaptiveThermalCheck(s.cpuTemp)
                    }
                }
                delay(2000)
            }
        }
    }

    // ================================================================== lifecycle

    fun onForeground(fg: Boolean) {
        foreground = fg
        if (fg) {
            viewModelScope.launch {
                refreshStates()
                loadApps()
            }
        }
    }

    private suspend fun loadSystemInfo() {
        val (device, rom) = withContext(Dispatchers.IO) {
            DeviceInfoReader.read(getApplication<Application>()) to RomDetector.detect(prefs.romOverride)
        }
        _state.update { it.copy(device = device, rom = rom) }
        refreshStates()
    }

    /** Sinkronkan toggle dengan keadaan nyata sistem (bisa berubah di luar aplikasi). */
    private suspend fun refreshStates() {
        val (toggles, levels) = withContext(Dispatchers.IO) {
            val t = HashMap<String, Boolean>()
            for (d in Tweaks.all) {
                t[d.id] = d.read(ctl) ?: prefs.toggle(d.id) ?: false
            }
            val lv = loadLevelsFromPrefs().toMutableMap()
            SystemProps.get(Levels.OPLUS_PROP, "").toIntOrNull()?.let { lv[Levels.OPLUS] = it.coerceIn(1, 5) }
            t.toMap() to lv.toMap()
        }
        _state.update {
            it.copy(
                toggles = toggles,
                levels = levels,
                env = envPerms(it.env.copy(root = RootShell.knownRoot ?: it.env.root)),
                spoofOriginals = CustomPropKeys.mapNotNull { k -> prefs.original(k)?.let { v -> k to v } }.toMap(),
            )
        }
        val initReady = withContext(Dispatchers.IO) { InitBridge.ready() }
        val daemonUp = DaemonClient.ping().ok
        _state.update { it.copy(env = it.env.copy(initReady = initReady, daemon = daemonUp)) }
    }

    private suspend fun loadApps() {
        val list = withContext(Dispatchers.IO) { AppRepository.launcherApps(getApplication<Application>()) }
        _state.update { it.copy(apps = list, appsLoading = false) }
    }

    // ================================================================== UI umum

    fun selectTab(id: String) = _state.update { it.copy(activeTab = id, stack = emptyList()) }

    fun push(route: String) = _state.update { it.copy(stack = it.stack + route) }
    fun pop(): Boolean {
        if (_state.value.stack.isEmpty()) return false
        _state.update { it.copy(stack = it.stack.dropLast(1)) }
        return true
    }

    fun finishSetup() {
        prefs.setupDone = true
        _state.update { it.copy(showSetup = false) }
    }

    fun resetSetup() {
        prefs.setupDone = false
        _state.update { it.copy(showSetup = true, stack = emptyList()) }
    }

    fun setSafety(on: Boolean) {
        prefs.safetyMode = on
        _state.update { it.copy(safety = on) }
    }

    fun setLanguage(l: String) {
        prefs.language = l
        _state.update { it.copy(language = l) }
    }

    /** Menyembunyikan/menampilkan ikon launcher. App tetap bisa dibuka dari tile (tekan lama) atau Settings. */
    fun setLauncherIcon(visible: Boolean) {
        val app = getApplication<Application>()
        val cn = android.content.ComponentName(app, "com.hsr.isertoolkit.LauncherAlias")
        app.packageManager.setComponentEnabledSetting(
            cn,
            if (visible) android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            android.content.pm.PackageManager.DONT_KILL_APP,
        )
    }

    fun launcherIconVisible(): Boolean {
        val app = getApplication<Application>()
        val cn = android.content.ComponentName(app, "com.hsr.isertoolkit.LauncherAlias")
        return app.packageManager.getComponentEnabledSetting(cn) != android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED
    }

    private var adaptiveCooldownAt = 0L

    /** Mode thermal "adaptive": bila suhu CPU melewati batas, turunkan ke profil Cool Down. */
    private fun adaptiveThermalCheck(cpuTemp: Float?) {
        if (cpuTemp == null) return
        val t = ThermalTuner(getApplication<Application>())
        if (t.mode != "adaptive" || cpuTemp < t.adaptiveC) return
        val now = System.currentTimeMillis()
        if (now - adaptiveCooldownAt < 5 * 60_000L || _state.value.activeProfile == "cooldown") return
        adaptiveCooldownAt = now
        toast("CPU ${cpuTemp.roundToInt()} °C: cooling down")
        setProfile("cooldown")
    }

    fun setPerAppPreset(pkg: String, preset: String) {
        prefs.setStr("pa_preset|$pkg", preset)
        _state.update { it.copy(perApp = prefs.perApp(), perAppPresets = loadPresets()) }
        viewModelScope.launch(Dispatchers.IO) { PerAppExport.publish(ctl.secure, prefs) }
    }

    fun perAppPreset(pkg: String): String = prefs.str("pa_preset|$pkg")

    fun exportPerApp() {
        copyToClipboard("IserToolkit per-app", PerAppExport.toJson(prefs))
    }

    fun importPerApp() {
        val cm = getApplication<Application>().getSystemService(ClipboardManager::class.java)
        val text = cm.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
        val n = PerAppExport.fromJson(prefs, text)
        if (n < 0) { toast("Clipboard does not contain a valid per-app profile"); return }
        _state.update { it.copy(perApp = prefs.perApp(), perAppPresets = loadPresets()) }
        viewModelScope.launch(Dispatchers.IO) { PerAppExport.publish(ctl.secure, prefs) }
        toast("Imported $n apps")
    }

    fun toast(msg: String) = UiBus.toast(msg)

    private fun launchBusy(id: String, block: suspend () -> Unit) {
        if (id in _state.value.busy) return
        _state.update { it.copy(busy = it.busy + id) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: Exception) {
                toast(e.message ?: "Terjadi kesalahan")
            } finally {
                _state.update { it.copy(busy = it.busy - id) }
            }
        }
    }

    // ================================================================== settings

    fun setTheme(id: String) {
        prefs.themeId = id
        _state.update { it.copy(themeId = id) }
    }

    fun setDisplayName(name: String) {
        val clean = name.take(24)
        prefs.displayName = clean
        _state.update { it.copy(displayName = clean) }
    }

    fun setRomOverride(value: String) {
        prefs.romOverride = value
        _state.update { it.copy(romOverride = value) }
        viewModelScope.launch {
            val rom = withContext(Dispatchers.IO) { RomDetector.detect(value) }
            _state.update { it.copy(rom = rom) }
            refreshStates()
        }
    }

    fun recheckEnvironment() {
        launchBusy("env") {
            val root = RootShell.isRootAvailable(force = true)
            val daemon = DaemonClient.ping().ok
            val initReady = withContext(Dispatchers.IO) { InitBridge.ready() }
            _state.update {
                it.copy(env = envPerms(EnvStatus(root = root, daemon = daemon, initReady = initReady)))
            }
            toast("Root: ${if (root) "tersedia" else "tidak ada"} · Daemon: ${if (daemon) "terhubung" else "offline"}")
        }
    }

    fun copyToClipboard(label: String, text: String) {
        val cm = getApplication<Application>().getSystemService(ClipboardManager::class.java)
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        toast("Disalin ke clipboard")
    }

    // ================================================================== tweak

    private val riskyTweaks = mapOf(
        "thermal" to "Turning thermal control off lets the chip run hot. Sustained heat can shorten battery life and may cause the phone to shut down.",
        "selinux" to "Permissive SELinux removes a major security layer. Use it only while developing.",
    )

    fun setToggle(id: String, value: Boolean) {
        val def = Tweaks.byId[id] ?: return
        val warn = riskyTweaks[id]
        if (value && warn != null && _state.value.safety) {
            UiBus.confirm(Confirm("${def.label}?", warn, "Turn on") { applyToggle(id, true) })
        } else applyToggle(id, value)
    }

    private fun applyToggle(id: String, value: Boolean) {
        val def = Tweaks.byId[id] ?: return
        launchBusy("tw_$id") {
            val r = withContext(Dispatchers.IO) {
                try {
                    def.execute(ctl, value)
                } catch (e: Exception) {
                    ActionResult.fail(e.message ?: "error")
                }
            }
            if (r.ok) {
                prefs.setToggle(id, value)
                _state.update {
                    it.copy(
                        toggles = it.toggles + (id to value),
                        restartPrompt = if (def.restart) def.label else it.restartPrompt,
                    )
                }
                toast("${def.label}: ${if (value) "ON" else "OFF"}")
            } else if (id == "adblock" && value) {
                openPrivateDnsFallback()
            } else {
                toast(r.message)
            }
        }
    }

    /** Tanpa izin/root: salin hostname DNS dan buka pengaturan jaringan agar pengguna mengaturnya manual. */
    private fun openPrivateDnsFallback() {
        val app = getApplication<Application>()
        app.getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText("Private DNS", SystemController.AD_DNS))
        try {
            app.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) { /* abaikan */ }
        toast("Izin belum ada. Hostname ${SystemController.AD_DNS} disalin → atur di Private DNS")
    }

    fun setLevel(id: String, value: Int) {
        prefs.setLevel(id, value)
        _state.update { it.copy(levels = it.levels + (id to value)) }
        if (id == Levels.OPLUS) {
            launchBusy("lv_$id") {
                val r = withContext(Dispatchers.IO) {
                    val viaInit = if (InitBridge.ready()) InitBridge.request("oplus_anim", value.toString()) else null
                    if (viaInit != null && viaInit.ok) viaInit else SystemProps.set(Levels.OPLUS_PROP, value.toString())
                }
                toast(if (r.ok) "Animation level $value" else r.message)
            }
        }
    }

    fun applyHyperAnimation() {
        val lv = _state.value.levels
        val v = lv[Levels.HYPER_V] ?: 2
        val c = lv[Levels.HYPER_C] ?: 2
        val g = lv[Levels.HYPER_G] ?: 2
        launchBusy("hyper_anim") {
            val r = withContext(Dispatchers.IO) { ctl.setHyperAnimation(v, c, g) }
            toast(r.message)
        }
    }

    // ================================================================== profil

    fun setProfile(id: String) {
        if (id == _state.value.activeProfile && _state.value.cooldownRemaining == null) return
        cooldownJob?.cancel()
        _state.update { it.copy(cooldownRemaining = null) }
        launchBusy("profile") {
            val out = withContext(Dispatchers.IO) { ctl.applyProfile(id) }
            if (!out.result.ok) {
                toast(out.result.message)
                return@launchBusy
            }
            prefs.activeProfile = id

            var toggles = _state.value.toggles
            out.thermalOff?.let { toggles = toggles + ("thermal" to it); prefs.setToggle("thermal", it) }
            out.blurOff?.let { toggles = toggles + ("blur" to !it); prefs.setToggle("blur", !it) }

            if (id == "battery" && out.blurOff == true) {
                blurForcedByBattery = true
            } else if (id != "battery" && blurForcedByBattery) {
                blurForcedByBattery = false
                val r = withContext(Dispatchers.IO) { ctl.setBlur(true) }
                if (r.ok) { toggles = toggles + ("blur" to true); prefs.setToggle("blur", true) }
            }
            _state.update { it.copy(activeProfile = id, toggles = toggles) }
            toast(out.result.message)
            if (id == "cooldown") startCooldown()
        }
    }

    private fun startCooldown() {
        cooldownJob?.cancel()
        cooldownJob = viewModelScope.launch {
            for (left in COOLDOWN_SECONDS downTo 1) {
                _state.update { it.copy(cooldownRemaining = left) }
                delay(1000)
            }
            _state.update { it.copy(cooldownRemaining = null) }
            toast("Cool Down selesai → kembali ke Balanced")
            setProfile("balanced")
        }
    }

    // ================================================================== RAM

    fun cleanRam() {
        launchBusy("clean") {
            val r = ctl.killBackground()
            toast(r.message)
        }
    }

    // ================================================================== senter

    fun toggleFlash(mode: String) {
        val newMode = if (_state.value.flashMode == mode) "" else mode
        flashJob?.cancel()
        flashJob = viewModelScope.launch {
            if (newMode.isEmpty()) {
                withContext(Dispatchers.Default) { flash.apply("") }
                if (flashUsesDaemon) DaemonClient.send("SET_FRONTFLASH", "0")
                flashUsesHardware = false
                flashUsesDaemon = false
                _state.update { it.copy(flashMode = "", flashNote = null, screenLight = false) }
                return@launch
            }
            val out = withContext(Dispatchers.Default) { flash.apply(newMode) }
            flashUsesHardware = out.frontHw || out.backHw
            var screen = false
            var note: String? = null
            if (!out.frontHw) {
                val d = DaemonClient.send("SET_FRONTFLASH", "1")
                if (d.ok) {
                    flashUsesDaemon = true
                    note = "Flash depan via daemon"
                } else {
                    screen = true
                    note = "Tanpa flash depan fisik: layar dipakai sebagai lampu (ketuk layar untuk mati)"
                }
            }
            if (newMode == "both" && !out.backHw) {
                note = (note.orEmpty() + " · Flash belakang tidak tersedia/gagal").trim(' ', '·')
            }
            _state.update { it.copy(flashMode = newMode, flashNote = note, screenLight = screen) }
            note?.let { toast(it) }
        }
    }

    /** Dipanggil dari tap layar saat mode lampu-layar aktif. */
    fun stopFlash() {
        if (_state.value.flashMode.isNotEmpty()) toggleFlash(_state.value.flashMode)
    }

    private fun onTorchAllOff() {
        // Torch bisa mati sebentar saat peralihan mode; konfirmasi setelah jeda.
        viewModelScope.launch {
            delay(600)
            val s = _state.value
            if (flash.activeCount == 0 && s.flashMode.isNotEmpty() && flashUsesHardware) {
                flashUsesHardware = false
                _state.update { it.copy(flashMode = "", flashNote = null, screenLight = false) }
            }
        }
    }

    // ================================================================== spoof

    private fun effectivePreset(targetId: String) = presetByName(
        _state.value.spoofDevice[targetId] ?: SpoofTargets.first { it.id == targetId }.defaultPreset
    ) ?: DevicePresets.first()

    fun selectSpoofPreset(targetId: String, presetName: String) {
        prefs.setSpoofDevice(targetId, presetName)
        _state.update { it.copy(spoofDevice = it.spoofDevice + (targetId to presetName)) }
        setSpoofEnabled(targetId, true)
    }

    fun setCustomProp(key: String, value: String) {
        prefs.setCustomProp(key, value)
        _state.update { it.copy(customProps = it.customProps + (key to value)) }
    }

    fun setSpoofEnabled(targetId: String, enabled: Boolean) {
        launchBusy("spoof_$targetId") {
            val r = withContext(Dispatchers.IO) { doSpoof(targetId, enabled) }
            if (r.ok) {
                prefs.setSpoofEnabled(targetId, enabled)
                _state.update { it.copy(spoofEnabled = it.spoofEnabled + (targetId to enabled)) }
                refreshStates()
            }
            toast(r.message)
        }
    }

    private suspend fun doSpoof(targetId: String, enabled: Boolean): ActionResult {
        val target = SpoofTargets.first { it.id == targetId }
        if (target.pkg != null) {
            return if (enabled) ctl.spoofApp(target.pkg, effectivePreset(targetId).props()) else ctl.clearSpoofApp(target.pkg)
        }
        if (!enabled) return restoreProps(targetId)

        val props: Map<String, String> = if (targetId == "custom") {
            _state.value.customProps.filterValues { it.isNotBlank() }
        } else {
            effectivePreset(targetId).props()
        }
        if (props.isEmpty()) return ActionResult.fail("Isi minimal satu property terlebih dulu")

        // Simpan nilai asli (sekali) agar bisa dipulihkan.
        for (k in props.keys) {
            if (prefs.original(k) == null) prefs.setOriginal(k, SystemProps.get(k, ""))
        }
        val r = ctl.applyProps(props)
        if (r.ok) prefs.setSpoofKeys(targetId, props.keys)
        return if (r.ok) ActionResult.ok("Spoof aktif · ${r.message}") else r
    }

    private suspend fun restoreProps(targetId: String): ActionResult {
        val keys = prefs.spoofKeys(targetId)
        if (keys.isEmpty()) return ActionResult.ok("Tidak ada property yang perlu dipulihkan")
        val r = ctl.applyProps(keys.associateWith { prefs.original(it) ?: "" })
        if (r.ok) prefs.setSpoofKeys(targetId, emptySet())
        return if (r.ok) ActionResult.ok("Property dipulihkan ke nilai asli") else r
    }

    // ================================================================== per-app

    fun setAppQuery(q: String) = _state.update { it.copy(appQuery = q) }

    private fun spoofPropsForApps(): Map<String, String> =
        effectivePreset("global").props()

    fun setPerApp(pkg: String, option: String, value: Boolean) {
        launchBusy("pa_${pkg}_$option") {
            val r = withContext(Dispatchers.IO) { ctl.setPerAppOption(pkg, option, value, spoofPropsForApps()) }
            // Konfigurasi disimpan sebagai "keadaan yang diinginkan"; tombol Sync menerapkannya ulang.
            prefs.setPerApp(pkg, option, value)
            _state.update {
                val cur = it.perApp[pkg].orEmpty() + (option to value)
                it.copy(perApp = it.perApp + (pkg to cur))
            }
            toast(if (r.ok) r.message else "Disimpan, belum diterapkan: ${r.message}")
        }
    }

    fun syncPerApp() {
        launchBusy("pa_sync") {
            var ok = 0
            var total = 0
            withContext(Dispatchers.IO) {
                for ((pkg, opts) in prefs.perApp()) {
                    for ((opt, on) in opts) {
                        if (!on) continue
                        total++
                        if (ctl.setPerAppOption(pkg, opt, true, spoofPropsForApps()).ok) ok++
                    }
                }
            }
            toast(if (total == 0) "Belum ada opsi per-app yang aktif" else "Sinkron: $ok/$total opsi diterapkan")
        }
    }

    // ================================================================== reboot

    fun dismissRestart() = _state.update { it.copy(restartPrompt = null) }

    fun confirmRestart() {
        _state.update { it.copy(restartPrompt = null) }
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { ctl.reboot() }
            if (!r.ok) toast(r.message)
        }
    }

    override fun onCleared() {
        flash.onAllOff = null
        super.onCleared()
    }
}
