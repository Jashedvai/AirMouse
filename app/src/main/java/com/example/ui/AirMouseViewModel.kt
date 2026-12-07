package com.example.ui

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.bluetooth.BluetoothCapability
import com.example.bluetooth.BluetoothHidController
import com.example.bluetooth.BondedBluetoothHost
import com.example.core.ConnectionStatus
import com.example.core.HidKeyCodes
import com.example.core.InputEngine
import com.example.core.TransportDiagnostics
import com.example.data.AirMouseRepository
import com.example.data.local.AirMouseDatabase
import com.example.data.local.CustomShortcutEntity
import com.example.data.local.DeviceCategory
import com.example.data.local.PairedDeviceEntity
import com.example.data.local.SecurityEventEntity
import com.example.data.local.TransportKind
import com.example.data.local.TvAppEntity
import com.example.data.prefs.AirMousePreferences
import com.example.data.prefs.AirMouseSettings
import com.example.data.prefs.AppLanguage
import com.example.gyroscope.GyroAirMouseController
import com.example.gyroscope.GyroState
import com.example.network.DesktopTelemetry
import com.example.network.DiscoveredReceiver
import com.example.network.DiscoveredTvApp
import com.example.network.NetworkHealthSnapshot
import com.example.network.NsdDiscoveryManager
import com.example.network.PowerAction
import com.example.network.ProtocolCodec
import com.example.network.WifiRemoteClient
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PresentationTimerState(
    val elapsedSeconds: Int = 0,
    val isRunning: Boolean = false,
    val lockedAgainstAccidentalTouch: Boolean = false,
    val notes: String = ""
)

data class CastSessionState(
    val activeType: String? = null, // "photo", "video", "browser"
    val selectedPhotos: List<String> = emptyList(),
    val currentPhotoIndex: Int = 0,
    val slideshowRunning: Boolean = false,
    val selectedVideoName: String? = null,
    val isMediaPlaying: Boolean = false,
    val isMuted: Boolean = false,
    val browserUrl: String = "https://"
)

data class MirrorSessionState(
    val selectedHost: String? = null,
    val quality: String = "1080p",
    val audioEnabled: Boolean = true,
    val projectionConsentGranted: Boolean = false,
    val isMirroring: Boolean = false,
    val isPaused: Boolean = false
)

class AirMouseViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AirMouseDatabase.getInstance(application)
    private val repository = AirMouseRepository(
        db.pairedDeviceDao(),
        db.customShortcutDao(),
        db.securityEventDao(),
        db.tvAppDao()
    )
    private val prefs = AirMousePreferences(application)

    val inputEngine = InputEngine(viewModelScope)

    private val logSecurity: (String, String, String) -> Unit = { type, name, detail ->
        viewModelScope.launch {
            repository.logSecurityEvent(type, name, detail)
        }
    }

    val bluetoothController = BluetoothHidController(application, inputEngine, logSecurity)
    val wifiClient = WifiRemoteClient(application, viewModelScope, inputEngine, logSecurity)
    val nsdDiscovery = NsdDiscoveryManager(application)
    val gyroController = GyroAirMouseController(application, inputEngine)

    val settings: StateFlow<AirMouseSettings> = prefs.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        AirMouseSettings()
    )

    val pairedDevices: StateFlow<List<PairedDeviceEntity>> = repository.pairedDevices.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        emptyList()
    )

    val shortcuts: StateFlow<List<CustomShortcutEntity>> = repository.shortcuts.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        emptyList()
    )

    val securityEvents: StateFlow<List<SecurityEventEntity>> = repository.securityEvents.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        emptyList()
    )

    val tvApps: StateFlow<List<TvAppEntity>> = repository.tvApps.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        emptyList()
    )

    val connectionStatus: StateFlow<ConnectionStatus> = inputEngine.status
    val diagnostics: StateFlow<TransportDiagnostics> = inputEngine.diagnostics
    val activeModifiers: StateFlow<Int> = inputEngine.activeModifiers
    val isMacroRunning: StateFlow<Boolean> = inputEngine.isMacroRunning

    val btCapability: StateFlow<BluetoothCapability> = bluetoothController.capability
    val bondedBtHosts: StateFlow<List<BondedBluetoothHost>> = bluetoothController.bondedHosts
    val discoveredWifiReceivers: StateFlow<List<DiscoveredReceiver>> = nsdDiscovery.receivers
    val isWifiScanning: StateFlow<Boolean> = nsdDiscovery.isScanning
    val wifiDiscoveryError: StateFlow<String?> = nsdDiscovery.discoveryError
    val desktopTelemetry: StateFlow<DesktopTelemetry> = wifiClient.desktopTelemetry
    val discoveredTvApps: StateFlow<List<DiscoveredTvApp>> = wifiClient.discoveredTvApps
    val networkHealth: StateFlow<NetworkHealthSnapshot> = wifiClient.networkHealth
    val wifiNetworkAvailable: StateFlow<Boolean> = wifiClient.networkAvailable
    val gyroState: StateFlow<GyroState> = gyroController.state

    private val _selectedTransport = MutableStateFlow(TransportKind.BLUETOOTH_HID)
    val selectedTransport: StateFlow<TransportKind> = _selectedTransport.asStateFlow()

    private val _presentationState = MutableStateFlow(PresentationTimerState())
    val presentationState: StateFlow<PresentationTimerState> = _presentationState.asStateFlow()

    private val _castState = MutableStateFlow(CastSessionState())
    val castState: StateFlow<CastSessionState> = _castState.asStateFlow()

    private val _mirrorState = MutableStateFlow(MirrorSessionState())
    val mirrorState: StateFlow<MirrorSessionState> = _mirrorState.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private var timerJob: Job? = null
    private var alertedFiveMin = false
    private var alertedTwoMin = false
    private var alertedOneMin = false

    init {
        viewModelScope.launch {
            repository.ensureDefaultShortcuts()
        }
        viewModelScope.launch {
            settings.collect { s ->
                gyroController.updateConfig(
                    sensitivity = s.gyroSensitivity,
                    deadZone = s.gyroDeadZone,
                    invertX = s.gyroInvertX,
                    invertY = s.gyroInvertY,
                    accelerationEnabled = s.pointerAcceleration,
                    smoothingAlpha = s.gyroSmoothing,
                    lowLatencyMode = s.lowLatencyMode,
                    batterySaverMode = s.batterySaverMode
                )
            }
        }
        bluetoothController.refreshState()
    }

    fun selectTransportMode(kind: TransportKind) {
        _selectedTransport.value = kind
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun showFeedback(message: String) {
        _feedbackMessage.value = message
    }

    fun onPermissionsUpdated() {
        bluetoothController.refreshState()
        if (bluetoothController.hasRequiredPermissions()) {
            bluetoothController.registerProfile()
        }
    }

    fun registerBluetoothHid() {
        bluetoothController.registerProfile()
    }

    fun connectBluetoothHost(host: BondedBluetoothHost) {
        _selectedTransport.value = TransportKind.BLUETOOTH_HID
        bluetoothController.connectToHost(host.address)
        viewModelScope.launch {
            repository.saveDevice(
                PairedDeviceEntity(
                    name = host.name,
                    addressOrHost = host.address,
                    transport = TransportKind.BLUETOOTH_HID,
                    category = DeviceCategory.WINDOWS_PC,
                    lastConnectedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun connectWifiReceiver(
        host: String,
        port: Int,
        name: String,
        fingerprintSha256: String,
        pinCode: String
    ) {
        _selectedTransport.value = TransportKind.WIFI_SECURE
        wifiClient.connect(host, port, name, fingerprintSha256, pinCode)
        viewModelScope.launch {
            repository.saveDevice(
                PairedDeviceEntity(
                    name = name.ifBlank { host },
                    addressOrHost = host.trim(),
                    port = port,
                    transport = TransportKind.WIFI_SECURE,
                    category = DeviceCategory.WINDOWS_PC,
                    fingerprint = fingerprintSha256.trim(),
                    lastConnectedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun pairWithQrString(rawUri: String) {
        val parsed = ProtocolCodec.parsePairingUri(rawUri)
        if (parsed == null) {
            _feedbackMessage.value = "Invalid pairing link format"
            return
        }
        connectWifiReceiver(
            host = parsed.host,
            port = parsed.port,
            name = parsed.hostName,
            fingerprintSha256 = parsed.fingerprintSha256,
            pinCode = parsed.pinCode
        )
    }

    fun connectSavedDevice(device: PairedDeviceEntity) {
        if (device.transport == TransportKind.BLUETOOTH_HID) {
            connectBluetoothHost(
                BondedBluetoothHost(
                    name = device.name,
                    address = device.addressOrHost,
                    bondState = 12
                )
            )
        } else {
            connectWifiReceiver(
                host = device.addressOrHost,
                port = device.port,
                name = device.name,
                fingerprintSha256 = device.fingerprint,
                pinCode = ""
            )
        }
    }

    fun removeSavedDevice(device: PairedDeviceEntity) {
        viewModelScope.launch {
            val statusSnap = connectionStatus.value
            if (statusSnap is ConnectionStatus.Connected &&
                statusSnap.address.startsWith(device.addressOrHost)
            ) {
                emergencyDisconnect()
            }
            repository.deleteDevice(device.id)
            repository.logSecurityEvent("DEVICE_REVOKED", device.name, "Removed paired profile")
        }
    }

    fun renameSavedDevice(device: PairedDeviceEntity, newName: String) {
        val cleaned = newName.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            repository.renameDevice(device.id, cleaned)
            _feedbackMessage.value = "Renamed host to $cleaned"
        }
    }

    fun clearAllSavedDevices() {
        viewModelScope.launch {
            if (connectionStatus.value !is ConnectionStatus.Offline) {
                emergencyDisconnect()
            }
            repository.clearAllDevices()
            repository.logSecurityEvent("DEVICES_CLEARED", "All", "Cleared all paired profiles")
            _feedbackMessage.value = "Cleared saved devices"
        }
    }

    fun runConnectionCheck() {
        wifiClient.refreshNetworkHealth()
        bluetoothController.refreshState()
        _feedbackMessage.value = "Connection check updated"
    }

    fun buildDiagnosticsReport(): String {
        val health = wifiClient.refreshNetworkHealth()
        bluetoothController.refreshState()
        return repository.buildDiagnosticsReport(
            connectionStatus = connectionStatus.value,
            diagnostics = diagnostics.value,
            networkHealth = health,
            btCapability = btCapability.value,
            recentEvents = securityEvents.value,
            discoveredCount = discoveredWifiReceivers.value.size,
            savedCount = pairedDevices.value.size
        )
    }

    fun startWifiDiscovery() {
        nsdDiscovery.startDiscovery()
    }

    fun stopWifiDiscovery() {
        nsdDiscovery.stopDiscovery()
    }

    fun emergencyDisconnect() {
        gyroController.stop()
        inputEngine.emergencyDisconnect()
        vibratePulse(35L)
        viewModelScope.launch {
            repository.logSecurityEvent("EMERGENCY_STOP", "Session", "All inputs released and transport closed")
        }
    }

    fun releaseAllOnBackground() {
        inputEngine.releaseAllInputs()
        if (settings.value.batterySaverMode) {
            gyroController.stop()
        }
    }

    // Trackpad & Mouse actions
    fun movePointer(dx: Float, dy: Float) {
        val s = settings.value
        inputEngine.movePointer(dx, dy, s.pointerSpeed, s.pointerAcceleration)
    }

    fun scroll(dx: Float, dy: Float) {
        val s = settings.value
        inputEngine.scroll(dx, dy, s.naturalScrolling, s.scrollSensitivity)
    }

    fun clickMouse(buttonMask: Int) {
        inputEngine.clickMouseButton(buttonMask)
        vibrateClick()
    }

    fun doubleClickLeft() {
        inputEngine.doubleClickLeft()
        vibrateClick()
    }

    fun setMouseButton(buttonMask: Int, pressed: Boolean) {
        inputEngine.setMouseButton(buttonMask, pressed)
    }

    // Keyboard & Media actions
    fun toggleModifier(modifierMask: Int) {
        inputEngine.toggleModifier(modifierMask)
        vibrateClick()
    }

    fun tapKey(usageId: Int, extraModifier: Int = 0) {
        inputEngine.tapKeyCombo(
            modifierMask = extraModifier,
            usageId = usageId,
            autoReleaseStickyModifiers = settings.value.autoReleaseModifiers
        )
        vibrateClick()
    }

    fun sendConsumer(usageId: Int) {
        inputEngine.sendConsumerAction(usageId)
        vibrateClick()
    }

    fun sendText(text: String) {
        if (text.isBlank()) {
            _feedbackMessage.value = "Enter text to send"
            return
        }
        inputEngine.sendText(text) { sent, skipped ->
            if (skipped > 0 && sent == 0) {
                _feedbackMessage.value = "Connect a host before sending text"
            } else if (skipped > 0) {
                _feedbackMessage.value = "Sent $sent keys. $skipped non-ASCII chars require Wi-Fi receiver"
            } else if (sent > 0) {
                _feedbackMessage.value = "Sent $sent characters"
            } else {
                _feedbackMessage.value = "Connect a host before sending text"
            }
        }
    }

    // Presentation timer & controls
    fun togglePresentationTimer() {
        val running = !_presentationState.value.isRunning
        _presentationState.value = _presentationState.value.copy(isRunning = running)
        if (running) {
            timerJob?.cancel()
            timerJob = viewModelScope.launch {
                while (_presentationState.value.isRunning) {
                    delay(1000L)
                    val nextElapsed = _presentationState.value.elapsedSeconds + 1
                    _presentationState.value = _presentationState.value.copy(elapsedSeconds = nextElapsed)
                    checkPresentationAlerts(nextElapsed)
                }
            }
        } else {
            timerJob?.cancel()
        }
    }

    fun resetPresentationTimer() {
        timerJob?.cancel()
        alertedFiveMin = false
        alertedTwoMin = false
        alertedOneMin = false
        _presentationState.value = _presentationState.value.copy(
            elapsedSeconds = 0,
            isRunning = false
        )
    }

    fun togglePresentationLock() {
        _presentationState.value = _presentationState.value.copy(
            lockedAgainstAccidentalTouch = !_presentationState.value.lockedAgainstAccidentalTouch
        )
    }

    fun updatePresenterNotes(notes: String) {
        _presentationState.value = _presentationState.value.copy(notes = notes)
    }

    private fun checkPresentationAlerts(elapsedSeconds: Int) {
        val targetSec = settings.value.presentationMinutes * 60
        val remaining = targetSec - elapsedSeconds
        if (remaining in 295..300 && !alertedFiveMin) {
            alertedFiveMin = true
            vibratePulse(60L)
        } else if (remaining in 115..120 && !alertedTwoMin) {
            alertedTwoMin = true
            vibratePulse(80L)
        } else if (remaining in 55..60 && !alertedOneMin) {
            alertedOneMin = true
            vibratePulse(120L)
        }
    }

    // Shortcuts & Macros
    fun triggerShortcut(shortcut: CustomShortcutEntity) {
        val codes = shortcut.keyCodesCsv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
        if (codes.isEmpty()) return
        if (codes.size == 1) {
            inputEngine.tapKeyCombo(shortcut.modifierMask, codes.first())
        } else {
            inputEngine.runMacro(shortcut.modifierMask, codes, shortcut.stepDelayMs)
        }
        vibrateClick()
    }

    fun cancelMacro() {
        inputEngine.cancelMacro()
    }

    fun addCustomShortcut(
        title: String,
        category: String,
        keycapsLabel: String,
        modifierMask: Int,
        keyCodesCsv: String,
        stepDelayMs: Int
    ) {
        viewModelScope.launch {
            repository.saveShortcut(
                CustomShortcutEntity(
                    title = title.trim(),
                    category = category,
                    iconName = "bolt",
                    keycapsLabel = keycapsLabel.ifBlank { title.trim() },
                    modifierMask = modifierMask,
                    keyCodesCsv = keyCodesCsv,
                    stepDelayMs = stepDelayMs.coerceIn(20, 1000),
                    sortOrder = 50,
                    isBuiltIn = false
                )
            )
            _feedbackMessage.value = "Saved shortcut $title"
        }
    }

    fun deleteShortcut(shortcut: CustomShortcutEntity) {
        viewModelScope.launch {
            repository.deleteShortcut(shortcut.id)
        }
    }

    fun exportShortcutsJson(): String = repository.exportShortcutsJson(shortcuts.value)

    fun importShortcutsJson(json: String) {
        viewModelScope.launch {
            runCatching {
                val count = repository.importShortcutsJson(json)
                _feedbackMessage.value = "Imported $count shortcuts"
            }.onFailure {
                _feedbackMessage.value = "Failed to parse shortcut file"
            }
        }
    }

    // PC Remote actions (Wi-Fi Receiver only)
    fun sendPowerAction(action: PowerAction) {
        val ok = wifiClient.sendPowerAction(action)
        if (!ok) {
            _feedbackMessage.value = "Connect to Wi-Fi desktop receiver first"
        } else {
            viewModelScope.launch {
                repository.logSecurityEvent("POWER_ACTION", "PC Receiver", "Sent ${action.wireName}")
            }
        }
    }

    fun syncClipboardToPc(text: String) {
        if (text.isBlank()) return
        val ok = wifiClient.sendClipboardSync(text)
        _feedbackMessage.value = if (ok) "Clipboard synced to receiver" else "Connect Wi-Fi receiver first"
    }

    fun launchAllowedApp(appId: String) {
        val ok = wifiClient.sendLaunchAllowedApp(appId)
        _feedbackMessage.value = if (ok) "Launch request sent for $appId" else "Connect Wi-Fi receiver first"
    }

    fun sendFileMetadata(fileName: String, sizeBytes: Long, mimeType: String) {
        val ok = wifiClient.sendFileTransferMetadata(fileName, sizeBytes, mimeType)
        _feedbackMessage.value = if (ok) {
            "Prepared transfer for $fileName"
        } else {
            "Connect Wi-Fi receiver and choose a file under 50 MB"
        }
    }

    // TV Apps shortcuts & launcher
    fun addTvAppShortcut(appId: String, title: String, category: String) {
        val cleanTitle = title.trim().take(40)
        val cleanId = appId.trim().take(64)
        if (cleanTitle.isEmpty() || cleanId.isEmpty()) return
        viewModelScope.launch {
            repository.saveTvApp(
                TvAppEntity(
                    appId = cleanId,
                    title = cleanTitle,
                    category = category.trim().ifEmpty { "Media" }
                )
            )
            _feedbackMessage.value = "Added TV shortcut $cleanTitle"
        }
    }

    fun toggleTvAppFavorite(app: TvAppEntity) {
        viewModelScope.launch {
            repository.toggleTvAppFavorite(app.id, !app.isFavorite)
        }
    }

    fun deleteTvAppShortcut(app: TvAppEntity) {
        viewModelScope.launch {
            repository.deleteTvApp(app.id)
        }
    }

    fun launchTvApp(appId: String, title: String) {
        val sentWifi = wifiClient.sendLaunchTvApp(appId)
        if (sentWifi) {
            _feedbackMessage.value = "Sent launch request for $title"
        } else if (connectionStatus.value is ConnectionStatus.Connected) {
            _feedbackMessage.value = "Bluetooth HID cannot launch TV apps directly; connect Wi-Fi receiver or use TV Search"
        } else {
            _feedbackMessage.value = "Connect a Wi-Fi receiver first to launch $title"
        }
    }

    // Media Cast & Browser Casting
    fun castPhotos(fileNames: List<String>, mimeType: String, totalBytes: Long) {
        if (fileNames.isEmpty()) return
        val first = fileNames.first()
        _castState.value = _castState.value.copy(
            activeType = "photo",
            selectedPhotos = fileNames,
            currentPhotoIndex = 0,
            slideshowRunning = false
        )
        val ok = wifiClient.sendCastMedia("photo", first, totalBytes, mimeType)
        _feedbackMessage.value = if (ok) {
            "Casting $first"
        } else {
            "Selected $first (${fileNames.size}). Connect Wi-Fi receiver or open System Cast to display on TV"
        }
    }

    fun stepCastPhoto(delta: Int) {
        val current = _castState.value
        val list = current.selectedPhotos
        if (list.isEmpty()) return
        val nextIndex = ((current.currentPhotoIndex + delta) % list.size + list.size) % list.size
        val name = list[nextIndex]
        _castState.value = current.copy(currentPhotoIndex = nextIndex)
        wifiClient.sendCastMedia("photo", name, 0L, "image/*")
    }

    fun togglePhotoSlideshow() {
        val current = _castState.value
        if (current.selectedPhotos.isEmpty()) return
        val nextRunning = !current.slideshowRunning
        _castState.value = current.copy(slideshowRunning = nextRunning)
        sendConsumer(HidKeyCodes.CONSUMER_PLAY_PAUSE)
    }

    fun castVideo(fileName: String, sizeBytes: Long, mimeType: String) {
        _castState.value = _castState.value.copy(
            activeType = "video",
            selectedVideoName = fileName,
            isMediaPlaying = true
        )
        val ok = wifiClient.sendCastMedia("video", fileName, sizeBytes, mimeType)
        _feedbackMessage.value = if (ok) {
            "Casting video $fileName"
        } else {
            "Selected $fileName. Connect Wi-Fi receiver or open System Cast to play on TV"
        }
    }

    fun toggleCastMediaPlayPause() {
        val nextPlaying = !_castState.value.isMediaPlaying
        _castState.value = _castState.value.copy(isMediaPlaying = nextPlaying)
        sendConsumer(HidKeyCodes.CONSUMER_PLAY_PAUSE)
    }

    fun toggleCastMute() {
        val nextMuted = !_castState.value.isMuted
        _castState.value = _castState.value.copy(isMuted = nextMuted)
        sendConsumer(HidKeyCodes.CONSUMER_MUTE)
    }

    fun updateBrowserCastUrl(url: String) {
        _castState.value = _castState.value.copy(browserUrl = url)
    }

    fun castBrowserAction(url: String, action: String) {
        val normalized = if (url.startsWith("http://") || url.startsWith("https://")) {
            url.trim()
        } else {
            "https://${url.trim()}"
        }
        if (action == "open") {
            _castState.value = _castState.value.copy(activeType = "browser", browserUrl = normalized)
        }
        val ok = wifiClient.sendCastBrowser(normalized, action)
        if (!ok) {
            _feedbackMessage.value = if (action == "open" && !normalized.startsWith("http")) {
                "Enter a valid web address"
            } else {
                "Connect Wi-Fi receiver to cast browser tabs"
            }
        } else if (action == "open") {
            _feedbackMessage.value = "Sent URL to TV browser"
        }
    }

    fun stopCasting() {
        wifiClient.sendCastStop()
        _castState.value = _castState.value.copy(
            activeType = null,
            slideshowRunning = false,
            isMediaPlaying = false
        )
        _feedbackMessage.value = "Stopped casting"
    }

    // Screen Mirroring session & consent
    fun selectMirrorReceiver(host: String) {
        _mirrorState.value = _mirrorState.value.copy(selectedHost = host)
    }

    fun setMirrorQuality(quality: String) {
        _mirrorState.value = _mirrorState.value.copy(quality = quality)
    }

    fun setMirrorAudio(enabled: Boolean) {
        _mirrorState.value = _mirrorState.value.copy(audioEnabled = enabled)
    }

    fun onMirrorProjectionApproved() {
        _mirrorState.value = _mirrorState.value.copy(
            projectionConsentGranted = true,
            isMirroring = true,
            isPaused = false
        )
        viewModelScope.launch {
            repository.logSecurityEvent(
                "MIRROR_CONSENT_GRANTED",
                _mirrorState.value.selectedHost ?: "Display",
                "User approved Android MediaProjection consent"
            )
        }
        _feedbackMessage.value = "Screen capture permission granted; use System Cast Settings for Miracast displays"
    }

    fun onMirrorProjectionDenied() {
        _mirrorState.value = _mirrorState.value.copy(
            projectionConsentGranted = false,
            isMirroring = false,
            isPaused = false
        )
        _feedbackMessage.value = "Screen capture permission cancelled"
    }

    fun toggleMirrorPause() {
        if (!_mirrorState.value.isMirroring) return
        val next = !_mirrorState.value.isPaused
        _mirrorState.value = _mirrorState.value.copy(isPaused = next)
    }

    fun stopMirroring() {
        _mirrorState.value = _mirrorState.value.copy(
            isMirroring = false,
            isPaused = false
        )
        _feedbackMessage.value = "Mirroring stopped"
    }

    // Settings updates
    fun updateTheme(mode: ThemeMode) = updatePref { it.copy(themeMode = mode) }
    fun updateLanguage(lang: AppLanguage) = updatePref { it.copy(language = lang) }
    fun updatePointerSpeed(value: Float) = updatePref { it.copy(pointerSpeed = value) }
    fun updatePointerAcceleration(enabled: Boolean) = updatePref { it.copy(pointerAcceleration = enabled) }
    fun updateScrollSensitivity(value: Float) = updatePref { it.copy(scrollSensitivity = value) }
    fun updateNaturalScrolling(enabled: Boolean) = updatePref { it.copy(naturalScrolling = enabled) }
    fun updateTapToClick(enabled: Boolean) = updatePref { it.copy(tapToClick = enabled) }
    fun updateTwoFingerRightClick(enabled: Boolean) = updatePref { it.copy(twoFingerRightClick = enabled) }
    fun updateLeftHanded(enabled: Boolean) = updatePref { it.copy(leftHandedMode = enabled) }
    fun updateHaptic(enabled: Boolean) = updatePref { it.copy(hapticFeedback = enabled) }
    fun updateTrackpadHeight(heightDp: Int) = updatePref { it.copy(trackpadHeightDp = heightDp.coerceIn(200, 420)) }
    fun updateAutoReleaseModifiers(enabled: Boolean) = updatePref { it.copy(autoReleaseModifiers = enabled) }
    fun updateGyroSensitivity(value: Float) = updatePref { it.copy(gyroSensitivity = value) }
    fun updateGyroDeadZone(value: Float) = updatePref { it.copy(gyroDeadZone = value) }
    fun updateGyroSmoothing(value: Float) = updatePref { it.copy(gyroSmoothing = value) }
    fun updateGyroInvertX(enabled: Boolean) = updatePref { it.copy(gyroInvertX = enabled) }
    fun updateGyroInvertY(enabled: Boolean) = updatePref { it.copy(gyroInvertY = enabled) }
    fun updateGyroHoldToMove(hold: Boolean) = updatePref { it.copy(gyroHoldToMove = hold) }
    fun updatePresentationMinutes(mins: Int) = updatePref { it.copy(presentationMinutes = mins.coerceIn(1, 180)) }
    fun updateKeepScreenAwake(awake: Boolean) = updatePref { it.copy(keepScreenAwakePresentation = awake) }
    fun updatePresentationProfile(profile: String) = updatePref { it.copy(presentationProfile = profile) }
    fun updateBatterySaver(enabled: Boolean) = updatePref { it.copy(batterySaverMode = enabled) }
    fun updateLowLatency(enabled: Boolean) = updatePref { it.copy(lowLatencyMode = enabled) }
    fun updateReducedMotion(enabled: Boolean) = updatePref { it.copy(reducedMotion = enabled) }

    fun resetSettingsToDefaults() {
        viewModelScope.launch {
            prefs.resetToDefaults()
            _feedbackMessage.value = "Settings restored to defaults"
        }
    }

    fun clearSecurityLogs() {
        viewModelScope.launch { repository.clearSecurityEvents() }
    }

    private fun updatePref(transform: (AirMouseSettings) -> AirMouseSettings) {
        viewModelScope.launch { prefs.updateSettings(transform) }
    }

    private fun vibrateClick() {
        if (!settings.value.hapticFeedback) return
        vibratePulse(14L)
    }

    @Suppress("DEPRECATION")
    private fun vibratePulse(durationMs: Long) {
        val ctx = getApplication<Application>()
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(
                    VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                vibrator.vibrate(durationMs)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        nsdDiscovery.stopDiscovery()
        gyroController.stop()
        bluetoothController.unregister()
        wifiClient.shutdown()
    }
}
