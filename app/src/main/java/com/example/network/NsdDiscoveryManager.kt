package com.example.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.ArrayDeque

data class DiscoveredReceiver(
    val serviceName: String,
    val hostAddress: String,
    val port: Int,
    val serviceType: String = NsdDiscoveryManager.SERVICE_AIRMOUSE,
    val protocolLabel: String = "AirMouse Receiver",
    val supportsDirectAirMouse: Boolean = true
)

/**
 * Discovers local AirMouse receivers (_airmouse._tcp.) as well as standard Smart TV
 * and media casting endpoints (_googlecast._tcp., _airplay._tcp., _androidtvremote2._tcp.)
 * using serialized NsdManager resolution and a guarded MulticastLock.
 */
class NsdDiscoveryManager(context: Context) {
    private val appContext = context.applicationContext
    private val nsdManager: NsdManager? =
        appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val wifiManager: WifiManager? =
        appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    private val _receivers = MutableStateFlow<List<DiscoveredReceiver>>(emptyList())
    val receivers: StateFlow<List<DiscoveredReceiver>> = _receivers.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _discoveryError = MutableStateFlow<String?>(null)
    val discoveryError: StateFlow<String?> = _discoveryError.asStateFlow()

    private val activeListeners = mutableListOf<NsdManager.DiscoveryListener>()
    private var multicastLock: WifiManager.MulticastLock? = null
    private val resolveQueue = ArrayDeque<NsdServiceInfo>()
    private var isResolving = false

    fun startDiscovery() {
        val manager = nsdManager
        if (manager == null) {
            _discoveryError.value = "Network service discovery unavailable"
            return
        }
        if (_isScanning.value) return
        _receivers.value = emptyList()
        _discoveryError.value = null
        synchronized(resolveQueue) {
            resolveQueue.clear()
            isResolving = false
        }
        acquireMulticastLock()

        val typesToScan = listOf(
            SERVICE_AIRMOUSE,
            SERVICE_GOOGLE_CAST,
            SERVICE_ANDROID_TV,
            SERVICE_AIRPLAY
        )

        var startedCount = 0
        typesToScan.forEach { targetType ->
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {
                    _isScanning.value = true
                }

                override fun onServiceFound(service: NsdServiceInfo) {
                    enqueueResolve(manager, service)
                }

                override fun onServiceLost(service: NsdServiceInfo) {
                    _receivers.update { list ->
                        list.filterNot { it.serviceName == service.serviceName }
                    }
                }

                override fun onDiscoveryStopped(serviceType: String) {
                    synchronized(activeListeners) {
                        activeListeners.remove(this)
                        if (activeListeners.isEmpty()) {
                            _isScanning.value = false
                            releaseMulticastLock()
                        }
                    }
                }

                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    synchronized(activeListeners) {
                        activeListeners.remove(this)
                        if (activeListeners.isEmpty()) {
                            _isScanning.value = false
                            releaseMulticastLock()
                            _discoveryError.value = mapErrorCode(errorCode)
                        }
                    }
                    runCatching { manager.stopServiceDiscovery(this) }
                }

                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                    synchronized(activeListeners) {
                        activeListeners.remove(this)
                        if (activeListeners.isEmpty()) {
                            _isScanning.value = false
                            releaseMulticastLock()
                        }
                    }
                }
            }
            val started = runCatching {
                manager.discoverServices(targetType, NsdManager.PROTOCOL_DNS_SD, listener)
                true
            }.getOrDefault(false)
            if (started) {
                startedCount++
                synchronized(activeListeners) { activeListeners.add(listener) }
            }
        }

        if (startedCount == 0) {
            _isScanning.value = false
            releaseMulticastLock()
            _discoveryError.value = "Unable to start local mDNS discovery"
        }
    }

    fun stopDiscovery() {
        val manager = nsdManager
        val listenersCopy = synchronized(activeListeners) {
            val copy = activeListeners.toList()
            activeListeners.clear()
            copy
        }
        _isScanning.value = false
        synchronized(resolveQueue) {
            resolveQueue.clear()
            isResolving = false
        }
        releaseMulticastLock()
        if (manager != null) {
            listenersCopy.forEach { listener ->
                runCatching { manager.stopServiceDiscovery(listener) }
            }
        }
    }

    private fun enqueueResolve(manager: NsdManager, serviceInfo: NsdServiceInfo) {
        val shouldStartNow = synchronized(resolveQueue) {
            resolveQueue.addLast(serviceInfo)
            if (!isResolving) {
                isResolving = true
                true
            } else {
                false
            }
        }
        if (shouldStartNow) {
            resolveNext(manager)
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveNext(manager: NsdManager) {
        val next = synchronized(resolveQueue) {
            if (resolveQueue.isEmpty()) {
                isResolving = false
                return
            }
            resolveQueue.removeFirst()
        }
        runCatching {
            manager.resolveService(
                next,
                object : NsdManager.ResolveListener {
                    override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                        resolveNext(manager)
                    }

                    override fun onServiceResolved(info: NsdServiceInfo) {
                        val host = info.host?.hostAddress
                        val port = info.port.takeIf { it in 1024..65535 }
                        if (host != null && port != null) {
                            val type = info.serviceType.orEmpty()
                            val (label, direct) = classifyServiceType(type)
                            val entry = DiscoveredReceiver(
                                serviceName = info.serviceName,
                                hostAddress = host,
                                port = port,
                                serviceType = type,
                                protocolLabel = label,
                                supportsDirectAirMouse = direct
                            )
                            _receivers.update { list ->
                                (list.filterNot { it.hostAddress == host && it.port == port } + entry)
                                    .sortedBy { it.serviceName }
                            }
                        }
                        resolveNext(manager)
                    }
                }
            )
        }.onFailure {
            resolveNext(manager)
        }
    }

    private fun classifyServiceType(type: String): Pair<String, Boolean> = when {
        type.contains("_airmouse") -> "AirMouse Receiver" to true
        type.contains("_googlecast") -> "Google Cast TV" to false
        type.contains("_androidtvremote2") -> "Android TV" to false
        type.contains("_airplay") -> "AirPlay Display" to false
        else -> "Local Receiver" to false
    }

    private fun acquireMulticastLock() {
        val wifi = wifiManager ?: return
        runCatching {
            val lock = multicastLock ?: wifi.createMulticastLock("airmouse_nsd_lock").apply {
                setReferenceCounted(false)
            }
            multicastLock = lock
            if (!lock.isHeld) {
                lock.acquire()
            }
        }
    }

    private fun releaseMulticastLock() {
        runCatching {
            val lock = multicastLock
            if (lock != null && lock.isHeld) {
                lock.release()
            }
        }
    }

    private fun mapErrorCode(errorCode: Int): String = when (errorCode) {
        NsdManager.FAILURE_ALREADY_ACTIVE -> "Discovery already active"
        NsdManager.FAILURE_MAX_LIMIT -> "System discovery limit reached"
        else -> "Discovery failed (code $errorCode)"
    }

    companion object {
        const val SERVICE_TYPE = "_airmouse._tcp."
        const val SERVICE_AIRMOUSE = "_airmouse._tcp."
        const val SERVICE_GOOGLE_CAST = "_googlecast._tcp."
        const val SERVICE_ANDROID_TV = "_androidtvremote2._tcp."
        const val SERVICE_AIRPLAY = "_airplay._tcp."
    }
}
