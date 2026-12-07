package com.example.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import com.example.core.ConnectionStatus
import com.example.core.InputEngine
import com.example.core.InputTransport
import com.example.data.local.TransportKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.net.InetSocketAddress
import java.security.MessageDigest
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

data class DesktopTelemetry(
    val osName: String = "",
    val cpuLoadPercent: Int? = null,
    val batteryPercent: Int? = null,
    val monitorCount: Int? = null,
    val resolution: String = "",
    val lastUpdatedAt: Long = 0L
)

enum class LanConnectivityState {
    ONLINE,
    LOCAL_ONLY,
    WIFI_DISABLED,
    OFFLINE
}

data class NetworkHealthSnapshot(
    val wifiRadioEnabled: Boolean = false,
    val wifiLanConnected: Boolean = false,
    val internetAvailable: Boolean = false,
    val localDiscoveryAvailable: Boolean = false,
    val overallState: LanConnectivityState = LanConnectivityState.OFFLINE
)

data class DiscoveredTvApp(
    val appId: String,
    val title: String
)

/**
 * Encrypted TLS 1.3 LAN transport client for desktop/TV receivers.
 * Enforces pinned SHA-256 certificate verification when paired, replay-protected sequence
 * numbers, strict command allowlisting, live network-health tracking, and non-blocking IO writes.
 */
class WifiRemoteClient(
    private val context: Context,
    private val scope: CoroutineScope,
    private val inputEngine: InputEngine,
    private val onSecurityLog: (eventType: String, deviceName: String, detail: String) -> Unit
) : InputTransport {

    override val kind: TransportKind = TransportKind.WIFI_SECURE

    private val appContext = context.applicationContext
    private val codec = ProtocolCodec()
    private val connectivityManager: ConnectivityManager? =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val wifiManager: WifiManager? =
        appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    @Volatile
    private var socket: SSLSocket? = null

    @Volatile
    private var outStream: BufferedOutputStream? = null

    private var readerJob: Job? = null
    private var pingJob: Job? = null
    private var writerJob: Job? = null
    private var outboundChannel: Channel<ByteArray>? = null
    private val writeLock = Any()

    private var registeredNetworkCallback: ConnectivityManager.NetworkCallback? = null

    private val _desktopTelemetry = MutableStateFlow(DesktopTelemetry())
    val desktopTelemetry: StateFlow<DesktopTelemetry> = _desktopTelemetry.asStateFlow()

    private val _discoveredTvApps = MutableStateFlow<List<DiscoveredTvApp>>(emptyList())
    val discoveredTvApps: StateFlow<List<DiscoveredTvApp>> = _discoveredTvApps.asStateFlow()

    private val _networkHealth = MutableStateFlow(evaluateNetworkHealth())
    val networkHealth: StateFlow<NetworkHealthSnapshot> = _networkHealth.asStateFlow()

    private val _networkAvailable = MutableStateFlow(_networkHealth.value.wifiLanConnected)
    val networkAvailable: StateFlow<Boolean> = _networkAvailable.asStateFlow()

    @Volatile
    private var lastPingSentAt = 0L

    @Volatile
    private var lastIncomingSeq = 0L

    override val isConnected: Boolean
        get() = socket?.isConnected == true && socket?.isClosed == false

    init {
        registerNetworkCallback()
    }

    fun refreshNetworkHealth(): NetworkHealthSnapshot {
        val snap = evaluateNetworkHealth()
        _networkHealth.value = snap
        _networkAvailable.value = snap.wifiLanConnected
        return snap
    }

    fun connect(
        host: String,
        port: Int,
        displayName: String,
        expectedFingerprintSha256: String,
        pairingPin: String
    ) {
        if (!ProtocolCodec.isValidHostOrIp(host) || port !in 1024..65535) {
            inputEngine.updateConnectionStatus(
                ConnectionStatus.Error("Invalid host or port", TransportKind.WIFI_SECURE)
            )
            return
        }

        disconnect()
        val label = displayName.ifBlank { host }
        inputEngine.attachTransport(
            this,
            ConnectionStatus.Connecting(label, TransportKind.WIFI_SECURE)
        )

        scope.launch(Dispatchers.IO) {
            try {
                val trustManager = createPinnedTrustManager(expectedFingerprintSha256)
                val sslContext = SSLContext.getInstance("TLSv1.3")
                sslContext.init(null, arrayOf<TrustManager>(trustManager), null)

                val rawSocket = sslContext.socketFactory.createSocket() as SSLSocket
                rawSocket.enabledProtocols = arrayOf("TLSv1.3")
                rawSocket.tcpNoDelay = true
                rawSocket.connect(InetSocketAddress(host.trim(), port), 4500)
                rawSocket.startHandshake()

                val bufferedOut = BufferedOutputStream(rawSocket.outputStream)
                socket = rawSocket
                outStream = bufferedOut
                codec.resetSequence()
                lastIncomingSeq = 0L

                startWriterLoop(rawSocket, bufferedOut)

                if (pairingPin.isNotBlank()) {
                    sendFrame(ProtocolAllowlist.TYPE_AUTH_PAIR) {
                        put("pin", pairingPin.trim())
                    }
                }

                inputEngine.attachTransport(
                    this@WifiRemoteClient,
                    ConnectionStatus.Connected(
                        hostName = label,
                        address = "${host.trim()}:$port",
                        transport = TransportKind.WIFI_SECURE,
                        supportsUnicodeText = true,
                        supportsDesktopFeatures = true
                    )
                )
                onSecurityLog("WIFI_CONNECTED", label, "TLS 1.3 LAN session established")
                startReaderLoop(rawSocket, label)
                startPingLoop()
            } catch (e: Exception) {
                disconnect()
                val msg = e.message?.take(80) ?: "Connection refused"
                inputEngine.updateConnectionStatus(
                    ConnectionStatus.Error(
                        "Receiver unreachable ($msg)",
                        TransportKind.WIFI_SECURE
                    )
                )
                onSecurityLog("WIFI_FAILED", label, msg)
            }
        }
    }

    override fun sendMouseReport(
        buttonsMask: Int,
        dx: Int,
        dy: Int,
        wheelV: Int,
        wheelH: Int
    ): Boolean {
        var sent = true
        if (dx != 0 || dy != 0) {
            sent = sendFrame(ProtocolAllowlist.TYPE_MOUSE_MOVE) {
                put("dx", dx)
                put("dy", dy)
                put("buttons", buttonsMask)
            }
        } else {
            sent = sendFrame(ProtocolAllowlist.TYPE_MOUSE_BTN) {
                put("buttons", buttonsMask)
            }
        }
        if (wheelV != 0 || wheelH != 0) {
            sent = sent && sendFrame(ProtocolAllowlist.TYPE_SCROLL) {
                put("v", wheelV)
                put("h", wheelH)
            }
        }
        return sent
    }

    override fun sendKeyboardReport(modifierMask: Int, pressedKeys: List<Int>): Boolean {
        return sendFrame(ProtocolAllowlist.TYPE_KEY) {
            put("mod", modifierMask)
            put("keys", pressedKeys.joinToString(","))
        }
    }

    override fun sendConsumerReport(usageId: Int): Boolean {
        return sendFrame(ProtocolAllowlist.TYPE_CONSUMER) {
            put("usage", usageId)
        }
    }

    override fun sendUnicodeText(text: String): Boolean {
        return sendFrame(ProtocolAllowlist.TYPE_TEXT_UNICODE) {
            put("text", text.take(2048))
        }
    }

    fun sendClipboardSync(text: String): Boolean {
        return sendFrame(ProtocolAllowlist.TYPE_CLIPBOARD_SET) {
            put("text", text.take(4096))
        }
    }

    fun sendPowerAction(action: PowerAction): Boolean {
        return sendFrame(ProtocolAllowlist.TYPE_POWER_ACTION) {
            put("action", action.wireName)
        }
    }

    fun sendLaunchAllowedApp(appId: String): Boolean {
        val safeId = appId.trim().take(48)
        if (safeId.isEmpty()) return false
        return sendFrame(ProtocolAllowlist.TYPE_LAUNCH_APP) {
            put("appId", safeId)
        }
    }

    fun sendLaunchTvApp(appId: String): Boolean {
        val safeId = appId.trim().take(64)
        if (safeId.isEmpty()) return false
        return sendFrame(ProtocolAllowlist.TYPE_LAUNCH_TV_APP) {
            put("appId", safeId)
        }
    }

    fun sendCastMedia(mediaType: String, fileName: String, sizeBytes: Long, mimeType: String): Boolean {
        val cleanName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_").take(120)
        if (cleanName.isEmpty() || sizeBytes < 0L) return false
        return sendFrame(ProtocolAllowlist.TYPE_CAST_MEDIA) {
            put("mediaType", mediaType)
            put("name", cleanName)
            put("bytes", sizeBytes)
            put("mime", mimeType.take(64))
        }
    }

    fun sendCastBrowser(url: String, action: String = "open"): Boolean {
        val trimmed = url.trim().take(1024)
        if (action == "open" && !trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            return false
        }
        return sendFrame(ProtocolAllowlist.TYPE_CAST_BROWSER) {
            put("action", action)
            put("url", trimmed)
        }
    }

    fun sendCastStop(): Boolean {
        return sendFrame(ProtocolAllowlist.TYPE_CAST_STOP)
    }

    fun sendFileTransferMetadata(fileName: String, sizeBytes: Long, mimeType: String): Boolean {
        val cleanName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_").take(120)
        if (sizeBytes <= 0L || sizeBytes > 50L * 1024L * 1024L) return false
        return sendFrame(ProtocolAllowlist.TYPE_FILE_META) {
            put("name", cleanName)
            put("bytes", sizeBytes)
            put("mime", mimeType.take(64))
        }
    }

    override fun disconnect() {
        pingJob?.cancel()
        readerJob?.cancel()
        writerJob?.cancel()
        pingJob = null
        readerJob = null
        writerJob = null
        outboundChannel?.close()
        outboundChannel = null
        synchronized(writeLock) {
            runCatching { outStream?.close() }
            runCatching { socket?.close() }
            outStream = null
            socket = null
        }
        _desktopTelemetry.value = DesktopTelemetry()
        _discoveredTvApps.value = emptyList()
    }

    fun shutdown() {
        disconnect()
        val cb = registeredNetworkCallback
        if (cb != null) {
            registeredNetworkCallback = null
            runCatching { connectivityManager?.unregisterNetworkCallback(cb) }
        }
    }

    private fun startWriterLoop(activeSocket: SSLSocket, stream: BufferedOutputStream) {
        val channel = Channel<ByteArray>(
            capacity = 96,
            onBufferOverflow = BufferOverflow.DROP_OLDEST
        )
        outboundChannel = channel
        writerJob = scope.launch(Dispatchers.IO) {
            try {
                for (frame in channel) {
                    if (socket !== activeSocket || !isConnected) break
                    synchronized(writeLock) {
                        stream.write(frame)
                        if (channel.isEmpty) {
                            stream.flush()
                        }
                    }
                }
            } catch (_: Exception) {
                if (socket === activeSocket) {
                    disconnect()
                    inputEngine.updateConnectionStatus(ConnectionStatus.Offline)
                }
            }
        }
    }

    private fun sendFrame(type: String, payloadBuilder: JSONObject.() -> Unit = {}): Boolean {
        val channel = outboundChannel ?: return false
        if (!isConnected) return false
        val frame = codec.buildFrame(type, payloadBuilder)
        return channel.trySend(frame).isSuccess
    }

    private fun startReaderLoop(activeSocket: SSLSocket, label: String) {
        readerJob = scope.launch(Dispatchers.IO) {
            val dis = DataInputStream(BufferedInputStream(activeSocket.inputStream))
            try {
                while (isConnected) {
                    val length = dis.readInt()
                    if (length <= 0 || length > ProtocolAllowlist.MAX_FRAME_BYTES) {
                        onSecurityLog("WIFI_INVALID_PACKET", label, "Invalid frame size: $length")
                        break
                    }
                    val buffer = ByteArray(length)
                    dis.readFully(buffer)
                    val parsed = codec.parseAndValidateIncoming(buffer, lastIncomingSeq)
                    parsed.onSuccess { (seq, obj) ->
                        lastIncomingSeq = seq
                        handleIncoming(obj)
                    }.onFailure { err ->
                        onSecurityLog(
                            "WIFI_REPLAY_OR_INVALID",
                            label,
                            err.message ?: "Rejected frame"
                        )
                    }
                }
            } catch (_: Exception) {
                // Socket closed or disconnected
            } finally {
                if (socket === activeSocket) {
                    disconnect()
                    inputEngine.updateConnectionStatus(ConnectionStatus.Offline)
                }
            }
        }
    }

    private fun handleIncoming(obj: JSONObject) {
        when (obj.optString("type")) {
            ProtocolAllowlist.TYPE_PONG -> {
                if (lastPingSentAt > 0L) {
                    val rtt = (System.currentTimeMillis() - lastPingSentAt).toInt().coerceAtLeast(1)
                    inputEngine.updateLatency(rtt)
                }
            }
            ProtocolAllowlist.TYPE_SYSTEM_INFO -> {
                val p = obj.optJSONObject("payload") ?: return
                _desktopTelemetry.value = DesktopTelemetry(
                    osName = p.optString("os", ""),
                    cpuLoadPercent = if (p.has("cpu")) p.optInt("cpu") else null,
                    batteryPercent = if (p.has("battery")) p.optInt("battery") else null,
                    monitorCount = if (p.has("monitors")) p.optInt("monitors") else null,
                    resolution = p.optString("resolution", ""),
                    lastUpdatedAt = System.currentTimeMillis()
                )
            }
            ProtocolAllowlist.TYPE_TV_APPS_LIST -> {
                val arr = obj.optJSONObject("payload")?.optJSONArray("apps") ?: return
                val list = buildList {
                    for (i in 0 until minOf(arr.length(), 100)) {
                        val item = arr.optJSONObject(i) ?: continue
                        val id = item.optString("id").trim()
                        val title = item.optString("title").trim()
                        if (id.isNotEmpty() && title.isNotEmpty()) {
                            add(DiscoveredTvApp(id, title))
                        }
                    }
                }
                _discoveredTvApps.value = list
            }
        }
    }

    private fun startPingLoop() {
        pingJob = scope.launch(Dispatchers.IO) {
            while (isConnected) {
                lastPingSentAt = System.currentTimeMillis()
                sendFrame(ProtocolAllowlist.TYPE_PING)
                delay(3000L)
            }
        }
    }

    private fun evaluateNetworkHealth(): NetworkHealthSnapshot {
        val wifiEnabled = runCatching { wifiManager?.isWifiEnabled == true }.getOrDefault(false)
        val cm = connectivityManager
        if (cm == null) {
            return NetworkHealthSnapshot(wifiRadioEnabled = wifiEnabled)
        }
        return runCatching {
            val active = cm.activeNetwork
            val caps = active?.let { cm.getNetworkCapabilities(it) }
            val lan = caps?.let {
                it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    it.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
            } ?: false
            val internet = caps?.let {
                it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            } ?: false
            val overall = when {
                !wifiEnabled && !lan -> LanConnectivityState.WIFI_DISABLED
                lan && internet -> LanConnectivityState.ONLINE
                lan -> LanConnectivityState.LOCAL_ONLY
                internet -> LanConnectivityState.ONLINE
                else -> LanConnectivityState.OFFLINE
            }
            NetworkHealthSnapshot(
                wifiRadioEnabled = wifiEnabled,
                wifiLanConnected = lan,
                internetAvailable = internet,
                localDiscoveryAvailable = lan,
                overallState = overall
            )
        }.getOrDefault(NetworkHealthSnapshot(wifiRadioEnabled = wifiEnabled))
    }

    private fun registerNetworkCallback() {
        val cm = connectivityManager ?: return
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
            .build()
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                refreshNetworkHealth()
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                refreshNetworkHealth()
            }

            override fun onLost(network: Network) {
                val snap = refreshNetworkHealth()
                if (!snap.wifiLanConnected && isConnected) {
                    disconnect()
                    inputEngine.updateConnectionStatus(
                        ConnectionStatus.Error(
                            "Wi-Fi network changed or disconnected",
                            TransportKind.WIFI_SECURE
                        )
                    )
                }
            }
        }
        registeredNetworkCallback = cb
        runCatching {
            cm.registerNetworkCallback(request, cb)
        }.onFailure {
            registeredNetworkCallback = null
        }
    }

    private fun createPinnedTrustManager(expectedFingerprintSha256: String): X509TrustManager {
        val normalizedExpected = expectedFingerprintSha256.replace(":", "").lowercase().trim()
        return object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit

            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                if (chain.isNullOrEmpty()) throw SecurityException("Missing server certificate")
                if (normalizedExpected.isNotEmpty()) {
                    val digest = MessageDigest.getInstance("SHA-256")
                        .digest(chain[0].encoded)
                        .joinToString("") { "%02x".format(it) }
                    if (digest != normalizedExpected) {
                        throw SecurityException("Certificate fingerprint mismatch")
                    }
                }
            }

            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
    }
}
