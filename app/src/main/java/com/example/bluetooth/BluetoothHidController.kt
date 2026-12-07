package com.example.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppQosSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.airmouse.bluetooth.HidDescriptors
import com.example.core.ConnectionStatus
import com.example.core.InputEngine
import com.example.core.InputTransport
import com.example.data.local.TransportKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors

data class BluetoothCapability(
    val isApiSupported: Boolean,
    val hasBluetoothAdapter: Boolean,
    val isBluetoothEnabled: Boolean,
    val hasPermissions: Boolean,
    val isHidProfileRegistered: Boolean,
    val statusDetail: String
)

data class BondedBluetoothHost(
    val name: String,
    val address: String,
    val bondState: Int
)

/**
 * Official Android BluetoothHidDevice controller for Android 9 (API 28)+.
 * Checks permissions, firmware HID profile proxy availability, automatically connects
 * deferred requests after registration, and monitors Bluetooth adapter/bond broadcasts.
 */
class BluetoothHidController(
    private val context: Context,
    private val inputEngine: InputEngine,
    private val onSecurityLog: (eventType: String, deviceName: String, detail: String) -> Unit
) : InputTransport {

    override val kind: TransportKind = TransportKind.BLUETOOTH_HID

    private val appContext = context.applicationContext
    private val bluetoothManager: BluetoothManager? =
        appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    private val executor = Executors.newSingleThreadExecutor()

    @Volatile
    private var hidDevice: BluetoothHidDevice? = null

    @Volatile
    private var connectedHost: BluetoothDevice? = null

    @Volatile
    private var pendingHostAddress: String? = null

    @Volatile
    private var receiverRegistered = false

    private val _capability = MutableStateFlow(evaluateCapability(isRegistered = false))
    val capability: StateFlow<BluetoothCapability> = _capability.asStateFlow()

    private val _bondedHosts = MutableStateFlow<List<BondedBluetoothHost>>(emptyList())
    val bondedHosts: StateFlow<List<BondedBluetoothHost>> = _bondedHosts.asStateFlow()

    override val isConnected: Boolean
        get() = connectedHost != null && hidDevice != null

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED,
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    refreshState()
                }
            }
        }
    }

    fun registerSystemReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                systemReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
        }
    }

    fun unregisterSystemReceiver() {
        if (!receiverRegistered) return
        receiverRegistered = false
        runCatching { appContext.unregisterReceiver(systemReceiver) }
    }

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            arrayOf(
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN
            )
        }
    }

    fun hasRequiredPermissions(): Boolean {
        return requiredPermissions().all { perm ->
            ContextCompat.checkSelfPermission(appContext, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun refreshState() {
        _capability.value = evaluateCapability(isRegistered = hidDevice != null)
        refreshBondedHosts()
    }

    @SuppressLint("MissingPermission")
    fun refreshBondedHosts() {
        val adapter = bluetoothAdapter
        if (adapter == null || !hasRequiredPermissions()) {
            _bondedHosts.value = emptyList()
            return
        }
        val list = runCatching {
            adapter.bondedDevices.orEmpty().map { device ->
                BondedBluetoothHost(
                    name = device.name?.takeIf { it.isNotBlank() } ?: "Bluetooth host",
                    address = device.address,
                    bondState = device.bondState
                )
            }.sortedBy { it.name }
        }.getOrDefault(emptyList())
        _bondedHosts.value = list
    }

    fun registerProfile() {
        refreshState()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            _capability.value = evaluateCapability(false).copy(
                statusDetail = "Bluetooth HID Device requires Android 9 or newer"
            )
            return
        }
        val adapter = bluetoothAdapter
        if (adapter == null) {
            _capability.value = evaluateCapability(false).copy(
                statusDetail = "Bluetooth hardware unavailable on this device"
            )
            return
        }
        if (!hasRequiredPermissions()) {
            _capability.value = evaluateCapability(false).copy(
                statusDetail = "Bluetooth permission required"
            )
            return
        }
        if (!adapter.isEnabled) {
            _capability.value = evaluateCapability(false).copy(
                statusDetail = "Bluetooth is turned off"
            )
            return
        }

        val currentProxy = hidDevice
        if (currentProxy != null) {
            registerHidAppOnProxy(currentProxy)
            return
        }

        val proxyAccepted = runCatching {
            adapter.getProfileProxy(
                appContext,
                profileListener,
                BluetoothProfile.HID_DEVICE
            )
        }.getOrDefault(false)
        if (!proxyAccepted) {
            _capability.value = evaluateCapability(false).copy(
                statusDetail = "Firmware declined HID profile proxy"
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun connectToHost(address: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            inputEngine.updateConnectionStatus(
                ConnectionStatus.Error("Requires Android 9 or newer", TransportKind.BLUETOOTH_HID)
            )
            return
        }
        val adapter = bluetoothAdapter ?: run {
            inputEngine.updateConnectionStatus(
                ConnectionStatus.Error("Bluetooth hardware unavailable", TransportKind.BLUETOOTH_HID)
            )
            return
        }
        if (!hasRequiredPermissions()) {
            inputEngine.updateConnectionStatus(
                ConnectionStatus.Error("Bluetooth permission required", TransportKind.BLUETOOTH_HID)
            )
            return
        }
        if (!adapter.isEnabled) {
            inputEngine.updateConnectionStatus(
                ConnectionStatus.Error("Turn on Bluetooth first", TransportKind.BLUETOOTH_HID)
            )
            return
        }
        val deviceProxy = hidDevice
        if (deviceProxy == null) {
            pendingHostAddress = address
            inputEngine.updateConnectionStatus(
                ConnectionStatus.Connecting("Registering HID", TransportKind.BLUETOOTH_HID)
            )
            registerProfile()
            return
        }

        val target = runCatching { adapter.getRemoteDevice(address) }.getOrNull()
        if (target == null) {
            inputEngine.updateConnectionStatus(
                ConnectionStatus.Error("Invalid Bluetooth address", TransportKind.BLUETOOTH_HID)
            )
            return
        }
        pendingHostAddress = null
        val hostName = runCatching { target.name?.takeIf { it.isNotBlank() } }.getOrNull() ?: address
        inputEngine.attachTransport(
            this,
            ConnectionStatus.Connecting(hostName, TransportKind.BLUETOOTH_HID)
        )
        val started = runCatching { deviceProxy.connect(target) }.getOrDefault(false)
        if (!started) {
            inputEngine.updateConnectionStatus(
                ConnectionStatus.Error(
                    "Host did not accept HID connect request. Pair in Android Bluetooth settings first",
                    TransportKind.BLUETOOTH_HID
                )
            )
        }
    }

    @SuppressLint("MissingPermission")
    override fun disconnect() {
        pendingHostAddress = null
        val deviceProxy = hidDevice
        val host = connectedHost
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && deviceProxy != null && host != null) {
            if (hasRequiredPermissions()) {
                runCatching {
                    // Release all held inputs before disconnecting
                    sendMouseReport(0, 0, 0, 0, 0)
                    sendKeyboardReport(0, emptyList())
                    sendConsumerReport(0)
                    deviceProxy.disconnect(host)
                }
            }
        }
        connectedHost = null
    }

    @SuppressLint("MissingPermission")
    fun unregister() {
        unregisterSystemReceiver()
        disconnect()
        val adapter = bluetoothAdapter
        val proxy = hidDevice
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && adapter != null && proxy != null) {
            runCatching {
                if (hasRequiredPermissions()) {
                    proxy.unregisterApp()
                }
                adapter.closeProfileProxy(BluetoothProfile.HID_DEVICE, proxy)
            }
        }
        hidDevice = null
        _capability.value = evaluateCapability(false)
        runCatching { executor.shutdownNow() }
    }

    @SuppressLint("MissingPermission")
    override fun sendMouseReport(
        buttonsMask: Int,
        dx: Int,
        dy: Int,
        wheelV: Int,
        wheelH: Int
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        val proxy = hidDevice ?: return false
        val host = connectedHost ?: return false
        if (!hasRequiredPermissions()) return false
        return runCatching {
            proxy.sendReport(
                host,
                HidDescriptors.REPORT_ID_MOUSE,
                HidDescriptors.buildMouseReport(buttonsMask, dx, dy, wheelV, wheelH)
            )
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    override fun sendKeyboardReport(modifierMask: Int, pressedKeys: List<Int>): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        val proxy = hidDevice ?: return false
        val host = connectedHost ?: return false
        if (!hasRequiredPermissions()) return false
        return runCatching {
            proxy.sendReport(
                host,
                HidDescriptors.REPORT_ID_KEYBOARD,
                HidDescriptors.buildKeyboardReport(modifierMask, pressedKeys)
            )
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    override fun sendConsumerReport(usageId: Int): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        val proxy = hidDevice ?: return false
        val host = connectedHost ?: return false
        if (!hasRequiredPermissions()) return false
        return runCatching {
            proxy.sendReport(
                host,
                HidDescriptors.REPORT_ID_CONSUMER,
                HidDescriptors.buildConsumerReport(usageId)
            )
        }.getOrDefault(false)
    }

    override fun sendUnicodeText(text: String): Boolean = false

    private fun evaluateCapability(isRegistered: Boolean): BluetoothCapability {
        val apiOk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
        val adapter = bluetoothAdapter
        val enabled = runCatching { adapter?.isEnabled == true }.getOrDefault(false)
        val perms = hasRequiredPermissions()
        val detail = when {
            !apiOk -> "Requires Android 9 or newer"
            adapter == null -> "No Bluetooth adapter found"
            !perms -> "Bluetooth permission required"
            !enabled -> "Bluetooth is off"
            isRegistered -> "HID device profile registered"
            else -> "Ready to register HID profile"
        }
        return BluetoothCapability(
            isApiSupported = apiOk,
            hasBluetoothAdapter = adapter != null,
            isBluetoothEnabled = enabled,
            hasPermissions = perms,
            isHidProfileRegistered = isRegistered,
            statusDetail = detail
        )
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile?) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                profile == BluetoothProfile.HID_DEVICE &&
                proxy is BluetoothHidDevice
            ) {
                hidDevice = proxy
                registerHidAppOnProxy(proxy)
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                hidDevice = null
                connectedHost = null
                pendingHostAddress = null
                _capability.value = evaluateCapability(false).copy(
                    statusDetail = "HID profile service disconnected"
                )
                inputEngine.updateConnectionStatus(ConnectionStatus.Offline)
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    @SuppressLint("MissingPermission")
    private fun registerHidAppOnProxy(proxy: BluetoothHidDevice) {
        if (!hasRequiredPermissions()) return
        val sdp = HidDescriptors.createSdpSettings()
        val qos = BluetoothHidDeviceAppQosSettings(
            BluetoothHidDeviceAppQosSettings.SERVICE_BEST_EFFORT,
            800,
            9,
            0,
            11250,
            BluetoothHidDeviceAppQosSettings.MAX
        )
        runCatching {
            proxy.registerApp(sdp, null, qos, executor, hidCallback)
        }.onFailure { err ->
            pendingHostAddress = null
            _capability.value = evaluateCapability(false).copy(
                statusDetail = "HID registration failed: ${err.message ?: "unknown"}"
            )
        }
    }

    private val hidCallback = @RequiresApi(Build.VERSION_CODES.P)
    object : BluetoothHidDevice.Callback() {
        @SuppressLint("MissingPermission")
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            _capability.value = evaluateCapability(registered).copy(
                statusDetail = if (registered) {
                    "HID profile active and discoverable to paired hosts"
                } else {
                    "HID profile unregistered by system"
                }
            )
            if (registered && pluggedDevice != null) {
                connectedHost = pluggedDevice
                val name = if (hasRequiredPermissions()) {
                    pluggedDevice.name ?: pluggedDevice.address
                } else {
                    pluggedDevice.address
                }
                inputEngine.attachTransport(
                    this@BluetoothHidController,
                    ConnectionStatus.Connected(
                        hostName = name,
                        address = pluggedDevice.address,
                        transport = TransportKind.BLUETOOTH_HID,
                        supportsUnicodeText = false,
                        supportsDesktopFeatures = false
                    )
                )
                pendingHostAddress = null
            } else if (registered) {
                val queuedAddress = pendingHostAddress
                if (queuedAddress != null) {
                    pendingHostAddress = null
                    connectToHost(queuedAddress)
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
            val hostName = if (device != null && hasRequiredPermissions()) {
                runCatching { device.name?.takeIf { it.isNotBlank() } }.getOrNull() ?: device.address
            } else {
                device?.address ?: "Host"
            }

            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    connectedHost = device
                    inputEngine.attachTransport(
                        this@BluetoothHidController,
                        ConnectionStatus.Connected(
                            hostName = hostName,
                            address = device?.address.orEmpty(),
                            transport = TransportKind.BLUETOOTH_HID,
                            supportsUnicodeText = false,
                            supportsDesktopFeatures = false
                        )
                    )
                    onSecurityLog("BT_CONNECTED", hostName, "Bluetooth HID session active")
                }
                BluetoothProfile.STATE_CONNECTING -> {
                    inputEngine.updateConnectionStatus(
                        ConnectionStatus.Connecting(hostName, TransportKind.BLUETOOTH_HID)
                    )
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (connectedHost?.address == device?.address) {
                        connectedHost = null
                        inputEngine.releaseAllInputs()
                        inputEngine.updateConnectionStatus(ConnectionStatus.Offline)
                        onSecurityLog("BT_DISCONNECTED", hostName, "Bluetooth HID session closed")
                    }
                }
            }
        }

        override fun onGetReport(device: BluetoothDevice?, type: Byte, id: Byte, bufferSize: Int) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                device != null &&
                hasRequiredPermissions()
            ) {
                val empty = HidDescriptors.emptyReportFor(id.toInt())
                runCatching { hidDevice?.replyReport(device, type, id, empty) }
            }
        }
    }
}
