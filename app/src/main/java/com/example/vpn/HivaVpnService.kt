package com.example.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.TrafficStats
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.Process
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.model.ProxyConfig
import com.example.network.AppError
import com.example.network.IpGeoResolver
import com.example.network.PingTester
import io.nekohasekai.libbox.CommandClient
import io.nekohasekai.libbox.CommandClientHandler
import io.nekohasekai.libbox.CommandClientOptions
import io.nekohasekai.libbox.CommandServer
import io.nekohasekai.libbox.CommandServerHandler
import io.nekohasekai.libbox.ConnectionEvents
import io.nekohasekai.libbox.ConnectionOwner
import io.nekohasekai.libbox.ExchangeContext
import io.nekohasekai.libbox.Func
import io.nekohasekai.libbox.InterfaceUpdateListener
import io.nekohasekai.libbox.Libbox
import io.nekohasekai.libbox.LocalDNSTransport
import io.nekohasekai.libbox.LogIterator
import io.nekohasekai.libbox.NetworkInterface as LibboxNetworkInterface
import io.nekohasekai.libbox.NetworkInterfaceIterator
import io.nekohasekai.libbox.Notification as LibboxNotification
import io.nekohasekai.libbox.OutboundGroupIterator
import io.nekohasekai.libbox.OverrideOptions
import io.nekohasekai.libbox.PlatformInterface
import io.nekohasekai.libbox.RoutePrefixIterator
import io.nekohasekai.libbox.ServiceStatusMessage
import io.nekohasekai.libbox.SetupOptions
import io.nekohasekai.libbox.StatusMessage
import io.nekohasekai.libbox.StringIterator
import io.nekohasekai.libbox.SystemProxyStatus
import io.nekohasekai.libbox.TunOptions
import io.nekohasekai.libbox.WIFIState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface as JavaNetworkInterface
import java.net.UnknownHostException
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Real system-wide Android VpnService powered by sing-box (io.nekohasekai.libbox).
 *
 * Supports:
 * - Single-node & Auto-Failover `urltest` groups (up to 16 fastest nodes)
 * - Mixed / System / gVisor TUN stacks (auto-omits deprecated `stack` on core >= 1.15)
 * - FakeIP DNS (with persistent cache.db) OR DoH / DoT / DoQ
 * - Permanent loopback mixed inbound (127.0.0.1:10811) for genuine in-tunnel self-checks
 * - Smart .ir Bypass routing, per-app split tunneling & optional Kill Switch (setBlocking)
 * - Safe reconnect when the OS restarts the service after process death
 */
class HivaVpnService : VpnService(), PlatformInterface, CommandServerHandler {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val isStopping = AtomicBoolean(false)

    @Volatile
    private var commandServer: CommandServer? = null

    @Volatile
    private var statusClient: CommandClient? = null

    @Volatile
    private var groupClient: CommandClient? = null

    @Volatile
    private var tunPfd: ParcelFileDescriptor? = null

    @Volatile
    private var currentConfigJson: String? = null

    @Volatile
    private var currentDisplayName: String = "Hiva Config"

    @Volatile
    private var currentIsAutoMode: Boolean = false

    @Volatile
    private var currentEngineLabel: String = ""

    @Volatile
    private var lastObservedGroupDelayMs: Long = -1L

    @Volatile
    private var defaultInterfaceListener: InterfaceUpdateListener? = null

    @Volatile
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    @Volatile
    private var activeUnderlyingNetwork: Network? = null

    @Volatile
    private var lastCommandStatusMs: Long = 0L

    @Volatile
    private var lastResolvedOutboundTag: String = ""

    private var trafficSamplerJob: Job? = null
    private var exitGeoJob: Job? = null
    private var healthProbeJob: Job? = null

    private var lastNotificationUpdateMs: Long = 0L
    private var lastWidgetUpdateMs: Long = 0L

    private val connectivityManager by lazy {
        getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    }

    private val notificationManager by lazy {
        getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    override fun onCreate() {
        super.onCreate()
        VpnSettingsStore.load(applicationContext)
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            val saved = loadLastSession(applicationContext)
            if (saved != null && wasSessionActive(applicationContext)) {
                CoreLogBuffer.info("RECONNECT", "System restarted service; restoring active tunnel")
                startFromParams(
                    configJson = saved.configJson,
                    fallbackJson = saved.fallbackJson,
                    configId = saved.configId,
                    configName = saved.configName,
                    server = saved.server,
                    port = saved.port,
                    flag = saved.flag,
                    protocol = saved.protocol,
                    isAutoMode = saved.isAutoMode,
                    groupSize = saved.groupSize,
                    engineLabel = saved.engineLabel
                )
                return START_STICKY
            }
            stopSelf()
            return START_NOT_STICKY
        }
        when (intent.action) {
            ACTION_STOP -> {
                markSessionStopped(applicationContext, userStopped = true)
                stopVpnInternal()
                return START_NOT_STICKY
            }
            ACTION_URL_TEST -> {
                if (VpnStateHolder.telemetry.value.state == VpnConnectionState.CONNECTED) {
                    runInTunnelUrlTestAsync()
                } else {
                    VpnStateHolder.setTunnelLatency(-1L)
                }
                return START_STICKY
            }
            ACTION_TOGGLE_LAST -> {
                val state = VpnStateHolder.telemetry.value.state
                if (state == VpnConnectionState.CONNECTED || state == VpnConnectionState.CONNECTING) {
                    markSessionStopped(applicationContext, userStopped = true)
                    stopVpnInternal()
                    return START_NOT_STICKY
                }
                val saved = loadLastSession(applicationContext)
                if (saved == null) {
                    VpnStateHolder.setError("ابتدا یک بار از داخل برنامه متصل شوید.")
                    stopSelf()
                    return START_NOT_STICKY
                }
                markSessionActive(applicationContext)
                startFromParams(
                    configJson = saved.configJson,
                    fallbackJson = saved.fallbackJson,
                    configId = saved.configId,
                    configName = saved.configName,
                    server = saved.server,
                    port = saved.port,
                    flag = saved.flag,
                    protocol = saved.protocol,
                    isAutoMode = saved.isAutoMode,
                    groupSize = saved.groupSize,
                    engineLabel = saved.engineLabel
                )
                return START_STICKY
            }
            ACTION_START -> {
                val configJson = intent.getStringExtra(EXTRA_CONFIG_JSON)
                val fallbackJson = intent.getStringExtra(EXTRA_FALLBACK_JSON)
                val configId = intent.getStringExtra(EXTRA_CONFIG_ID)
                val configName = intent.getStringExtra(EXTRA_CONFIG_NAME).orEmpty().ifBlank { "Hiva Config" }
                val server = intent.getStringExtra(EXTRA_CONFIG_SERVER).orEmpty()
                val port = intent.getIntExtra(EXTRA_CONFIG_PORT, 0)
                val flag = intent.getStringExtra(EXTRA_CONFIG_FLAG).orEmpty().ifBlank { "🌐" }
                val protocol = intent.getStringExtra(EXTRA_CONFIG_PROTOCOL).orEmpty()
                val isAutoMode = intent.getBooleanExtra(EXTRA_IS_AUTO_MODE, false)
                val groupSize = intent.getIntExtra(EXTRA_GROUP_SIZE, 1).coerceAtLeast(1)
                val engineLabel = intent.getStringExtra(EXTRA_ENGINE_LABEL).orEmpty()

                if (configJson.isNullOrBlank()) {
                    VpnStateHolder.setError("پیکربندی VPN دریافت نشد.")
                    stopSelf()
                    return START_NOT_STICKY
                }

                saveLastSession(
                    context = applicationContext,
                    session = LastVpnSession(
                        configJson = configJson,
                        fallbackJson = fallbackJson,
                        configId = configId,
                        configName = configName,
                        server = server,
                        port = port,
                        flag = flag,
                        protocol = protocol,
                        isAutoMode = isAutoMode,
                        groupSize = groupSize,
                        engineLabel = engineLabel
                    )
                )
                markSessionActive(applicationContext)

                startFromParams(
                    configJson = configJson,
                    fallbackJson = fallbackJson,
                    configId = configId,
                    configName = configName,
                    server = server,
                    port = port,
                    flag = flag,
                    protocol = protocol,
                    isAutoMode = isAutoMode,
                    groupSize = groupSize,
                    engineLabel = engineLabel
                )
                return START_STICKY
            }
            else -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }
    }

    private fun startFromParams(
        configJson: String,
        fallbackJson: String?,
        configId: String?,
        configName: String,
        server: String,
        port: Int,
        flag: String,
        protocol: String,
        isAutoMode: Boolean,
        groupSize: Int,
        engineLabel: String
    ) {
        isStopping.set(false)
        currentDisplayName = configName
        currentConfigJson = configJson
        currentIsAutoMode = isAutoMode
        currentEngineLabel = engineLabel
        lastObservedGroupDelayMs = -1L

        // Mandatory immediate foreground promotion for Android 8–16
        startForegroundCompat(
            buildNotification(
                title = getString(R.string.vpn_notif_title_connecting),
                text = "$flag $configName"
            )
        )

        VpnStateHolder.setConnectingMeta(
            id = configId,
            name = configName,
            server = server,
            port = port,
            flag = flag,
            protocol = protocol,
            isAutoMode = isAutoMode,
            groupSize = groupSize,
            engineLabel = engineLabel
        )
        HivaQuickTileService.requestUpdate(this)
        HivaVpnWidgetProvider.updateAll(applicationContext)
        CoreLogBuffer.info("CONNECT", "Starting $configName [$engineLabel]")

        serviceScope.launch {
            startTunnel(primaryJson = configJson, fallbackJson = fallbackJson)
        }
    }

    private fun startTunnel(primaryJson: String, fallbackJson: String?) {
        try {
            initializeLibboxOnce(applicationContext)

            // Tear down any previous session cleanly before switching servers
            disconnectCommandClients()
            closeTunDescriptor()

            var server = commandServer
            if (server == null) {
                server = Libbox.newCommandServer(this, this)
                server.start()
                commandServer = server
            }

            // Validate generated sing-box JSON; auto-fallback to safe mode if an optional field fails
            var effectiveJson = primaryJson
            var effectiveEngineLabel = currentEngineLabel

            try {
                server.checkConfig(primaryJson)
                CoreLogBuffer.ok("CHECK", "Config validated successfully ($effectiveEngineLabel)")
            } catch (primaryErr: Throwable) {
                Log.w(TAG, "Primary checkConfig failed, attempting safe fallback: ${primaryErr.message}")
                CoreLogBuffer.warn("FALLBACK", "Primary config rejected: ${primaryErr.message?.take(90) ?: "unknown"}")
                if (!fallbackJson.isNullOrBlank()) {
                    try {
                        server.checkConfig(fallbackJson)
                        effectiveJson = fallbackJson
                        effectiveEngineLabel = "GVISOR · DoH (ایمن)"
                        currentEngineLabel = effectiveEngineLabel
                        currentConfigJson = fallbackJson
                        CoreLogBuffer.ok("FALLBACK", "Switched cleanly to safe mode")
                    } catch (fallbackErr: Throwable) {
                        val reason = humanizeError(fallbackErr)
                        Log.e(TAG, "Fallback checkConfig also failed: $reason", fallbackErr)
                        CoreLogBuffer.error("ERROR", "Fallback failed: $reason")
                        VpnStateHolder.setError(reason)
                        stopVpnInternal(preserveError = true)
                        return
                    }
                } else {
                    val reason = humanizeError(primaryErr)
                    Log.e(TAG, "sing-box checkConfig failed: $reason", primaryErr)
                    CoreLogBuffer.error("ERROR", reason)
                    VpnStateHolder.setError(reason)
                    stopVpnInternal(preserveError = true)
                    return
                }
            }

            val curSettings = VpnSettingsStore.settings.value
            if (curSettings.enableEch) CoreLogBuffer.info("ECH", "TLS 1.3 ECH enabled (${curSettings.echQueryDomain.ifBlank { "auto" }})")
            if (curSettings.enableAdBlock) CoreLogBuffer.info("ADBLOCK", "Domain rejection shield active")
            if (curSettings.enableKillSwitch) CoreLogBuffer.info("KILLSWITCH", "TUN blocking mode enabled")
            if (curSettings.enableLanShare) CoreLogBuffer.info("LAN", "Authenticated mixed proxy on 0.0.0.0:${curSettings.effectiveLanPort}")
            if (curSettings.multiHopEnabled && curSettings.chainRelayConfigId.isNotBlank()) CoreLogBuffer.info("CHAIN", "Multi-Hop relay detour active")

            val overrideOptions = OverrideOptions().apply {
                autoRedirect = false
            }
            try {
                server.startOrReloadService(effectiveJson, overrideOptions)
            } catch (startErr: Throwable) {
                Log.w(TAG, "Primary startOrReloadService failed, retrying safe fallback: ${startErr.message}")
                if (!fallbackJson.isNullOrBlank() && effectiveJson != fallbackJson) {
                    CoreLogBuffer.warn("FALLBACK", "Runtime start failed, retrying gVisor+DoH safe mode")
                    server.checkConfig(fallbackJson)
                    effectiveJson = fallbackJson
                    effectiveEngineLabel = "GVISOR · DoH (ایمن)"
                    currentEngineLabel = effectiveEngineLabel
                    currentConfigJson = fallbackJson
                    server.startOrReloadService(fallbackJson, overrideOptions)
                } else {
                    throw startErr
                }
            }

            if (isStopping.get()) {
                stopVpnInternal()
                return
            }

            VpnStateHolder.setConnected(engineLabel = effectiveEngineLabel.ifBlank { null })
            CoreLogBuffer.ok("TUNNEL", "Connected → $currentDisplayName")
            lastCommandStatusMs = 0L
            lastResolvedOutboundTag = ""
            HivaQuickTileService.requestUpdate(this)
            HivaVpnWidgetProvider.updateAll(applicationContext)
            updateNotification(
                title = getString(R.string.vpn_notif_title_connected),
                text = currentDisplayName,
                force = true
            )

            // Attach live traffic & group delay telemetry clients + UID-scoped kernel speed sampler + delayed exit geo
            attachCommandClientsAsync()
            startTrafficStatsSampler()
            startHealthProbeLoop()
            resolveExitGeoAsync(preferredTag = null, initialDelayMs = 2400L)
        } catch (e: Throwable) {
            val reason = humanizeError(e)
            Log.e(TAG, "Failed to start sing-box VPN service: $reason", e)
            CoreLogBuffer.error("FATAL", reason)
            VpnStateHolder.setError(reason)
            stopVpnInternal(preserveError = true)
        }
    }

    private fun attachCommandClientsAsync() {
        serviceScope.launch {
            delay(350)
            if (isStopping.get()) return@launch
            attachStatusClient()
            attachGroupClient()
        }
    }

    private fun startHealthProbeLoop() {
        healthProbeJob?.cancel()
        healthProbeJob = serviceScope.launch {
            VpnStateHolder.setHealthVerifying()
            // Give initial TLS/REALITY handshakes breathing room before active probing
            delay(2800L)
            if (isStopping.get() || VpnStateHolder.telemetry.value.state != VpnConnectionState.CONNECTED) return@launch
            val firstOk = runInTunnelUrlTestInternal()
            if (!firstOk && !isStopping.get() && VpnStateHolder.telemetry.value.state == VpnConnectionState.CONNECTED) {
                delay(2400L)
                runInTunnelUrlTestInternal()
            }
            // Periodic real tunnel stability & packet-loss probe every 25s
            while (isActive && !isStopping.get()) {
                delay(25_000L)
                if (isStopping.get() || VpnStateHolder.telemetry.value.state != VpnConnectionState.CONNECTED) break
                runInTunnelUrlTestInternal()
            }
        }
    }

    private fun attachStatusClient() {
        try {
            val options = CommandClientOptions().apply {
                addCommand(Libbox.CommandStatus)
                statusInterval = 1_000_000_000L // 1 second in nanoseconds
            }
            val handler = object : CommandClientHandler {
                override fun clearLogs() {}
                override fun connected() {}
                override fun disconnected(message: String?) {}
                override fun initializeClashMode(modeList: StringIterator?, currentMode: String?) {}
                override fun setDefaultLogLevel(level: Int) {}
                override fun updateClashMode(newMode: String?) {}
                override fun writeConnectionEvents(events: ConnectionEvents?) {}
                override fun writeGroups(groups: OutboundGroupIterator?) {}
                override fun writeLogs(messageList: LogIterator?) {}
                override fun writeServiceStatus(message: ServiceStatusMessage?) {}
                override fun writeStatus(message: StatusMessage?) {
                    if (message == null || isStopping.get()) return
                    lastCommandStatusMs = System.currentTimeMillis()
                    VpnStateHolder.updateTraffic(
                        uplinkBps = message.uplink,
                        downlinkBps = message.downlink,
                        uplinkTotal = message.uplinkTotal,
                        downlinkTotal = message.downlinkTotal,
                        connectionsOut = message.connectionsOut,
                        source = "SING-BOX"
                    )
                    updateLiveNotificationAndWidget(message.downlink, message.uplink)
                }
            }
            val client = Libbox.newCommandClient(handler, options)
            client.connect()
            statusClient = client
        } catch (e: Throwable) {
            Log.w(TAG, "CommandClient status telemetry unavailable: ${e.message}")
        }
    }

    private fun updateLiveNotificationAndWidget(downBps: Long, upBps: Long) {
        val tel = VpnStateHolder.telemetry.value
        val titlePrefix = if (tel.exitFlagVerified && tel.exitCountryName.isNotBlank()) {
            "${tel.activeFlag} ${tel.exitCountryName}"
        } else {
            currentDisplayName
        }
        val rateText = "↓ ${VpnStateHolder.formatRate(downBps)}  •  ↑ ${VpnStateHolder.formatRate(upBps)}"
        updateNotification(
            title = "$titlePrefix • متصل",
            text = rateText,
            force = false
        )
        val now = System.currentTimeMillis()
        if (now - lastWidgetUpdateMs >= 3000L) {
            lastWidgetUpdateMs = now
            HivaVpnWidgetProvider.updateAll(applicationContext)
        }
    }

    /**
     * Real Android OS kernel TrafficStats fallback sampler scoped to THIS app's UID (which hosts the sing-box
     * Go core sockets — so it reflects genuine tunnel traffic rather than unrelated background apps).
     */
    private fun startTrafficStatsSampler() {
        trafficSamplerJob?.cancel()
        trafficSamplerJob = serviceScope.launch {
            val myUid = Process.myUid()
            val uidSupported = TrafficStats.getUidRxBytes(myUid) != TrafficStats.UNSUPPORTED.toLong() &&
                TrafficStats.getUidTxBytes(myUid) != TrafficStats.UNSUPPORTED.toLong()

            fun readRx(): Long = if (uidSupported) TrafficStats.getUidRxBytes(myUid) else TrafficStats.getTotalRxBytes()
            fun readTx(): Long = if (uidSupported) TrafficStats.getUidTxBytes(myUid) else TrafficStats.getTotalTxBytes()

            val baseRxRaw = readRx()
            val baseTxRaw = readTx()
            if (baseRxRaw == TrafficStats.UNSUPPORTED.toLong() || baseTxRaw == TrafficStats.UNSUPPORTED.toLong()) {
                return@launch
            }
            var prevRx = baseRxRaw
            var prevTx = baseTxRaw
            var prevTs = System.currentTimeMillis()
            val startRx = baseRxRaw
            val startTx = baseTxRaw
            val srcLabel = if (uidSupported) "TUNNEL-UID" else "TRAFFIC"

            while (isActive && !isStopping.get()) {
                delay(1000L)
                if (isStopping.get()) break
                if (VpnStateHolder.telemetry.value.state != VpnConnectionState.CONNECTED) continue

                val now = System.currentTimeMillis()
                val curRx = readRx()
                val curTx = readTx()
                if (curRx < 0L || curTx < 0L) continue

                val dtMs = (now - prevTs).coerceAtLeast(250L)
                val deltaRx = (curRx - prevRx).coerceAtLeast(0L)
                val deltaTx = (curTx - prevTx).coerceAtLeast(0L)
                prevRx = curRx
                prevTx = curTx
                prevTs = now

                // Only feed UI from TrafficStats if CommandClient hasn't pushed a fresh sample in >= 2000ms
                if (now - lastCommandStatusMs >= 2000L) {
                    val downBps = ((deltaRx * 1000.0) / dtMs.toDouble()).toLong().coerceAtLeast(0L)
                    val upBps = ((deltaTx * 1000.0) / dtMs.toDouble()).toLong().coerceAtLeast(0L)
                    val totalDown = (curRx - startRx).coerceAtLeast(0L)
                    val totalUp = (curTx - startTx).coerceAtLeast(0L)

                    VpnStateHolder.updateTraffic(
                        uplinkBps = upBps,
                        downlinkBps = downBps,
                        uplinkTotal = totalUp,
                        downlinkTotal = totalDown,
                        connectionsOut = VpnStateHolder.telemetry.value.connectionsCount,
                        source = srcLabel
                    )
                    updateLiveNotificationAndWidget(downBps, upBps)
                }
            }
        }
    }

    /**
     * Resolves the real exit IP, country, city, and ISP strictly through the active sing-box
     * loopback mixed inbound (127.0.0.1:10811). Never falls back to direct device network.
     */
    private fun resolveExitGeoAsync(preferredTag: String?, initialDelayMs: Long = 350L) {
        val tagToResolve = preferredTag?.takeIf { it.isNotBlank() } ?: ""
        if (tagToResolve.isNotBlank() && tagToResolve == lastResolvedOutboundTag) return
        if (tagToResolve.isNotBlank()) lastResolvedOutboundTag = tagToResolve

        exitGeoJob?.cancel()
        exitGeoJob = serviceScope.launch {
            if (initialDelayMs > 0L) {
                delay(initialDelayMs)
            }
            if (isStopping.get() || VpnStateHolder.telemetry.value.state != VpnConnectionState.CONNECTED) return@launch
            val tunnelGeo = runCatching { IpGeoResolver.getExitIpThroughTunnel() }.getOrNull()
            if (tunnelGeo != null && tunnelGeo.ip.isNotBlank() && !isStopping.get()) {
                VpnStateHolder.setExitGeo(tunnelGeo)
                CoreLogBuffer.ok(
                    "EXIT",
                    "${tunnelGeo.flagEmoji} ${tunnelGeo.countryName} (${tunnelGeo.countryCode.ifBlank { "?" }}) • ${tunnelGeo.ip}"
                )
                val tel = VpnStateHolder.telemetry.value
                updateNotification(
                    title = "${tunnelGeo.flagEmoji} ${tunnelGeo.countryName} • متصل",
                    text = "↓ ${VpnStateHolder.formatRate(tel.downlinkBytesPerSec)}  •  ↑ ${VpnStateHolder.formatRate(tel.uplinkBytesPerSec)}",
                    force = true
                )
                HivaVpnWidgetProvider.updateAll(applicationContext)
                return@launch
            }
            // One delayed retry once the tunnel handshake fully settles
            delay(3200L)
            if (isStopping.get() || VpnStateHolder.telemetry.value.state != VpnConnectionState.CONNECTED) return@launch
            val retryGeo = runCatching { IpGeoResolver.getExitIpThroughTunnel() }.getOrNull()
            if (retryGeo != null && retryGeo.ip.isNotBlank() && !isStopping.get()) {
                VpnStateHolder.setExitGeo(retryGeo)
                CoreLogBuffer.ok(
                    "EXIT",
                    "${retryGeo.flagEmoji} ${retryGeo.countryName} (${retryGeo.countryCode.ifBlank { "?" }}) • ${retryGeo.ip}"
                )
                HivaVpnWidgetProvider.updateAll(applicationContext)
            } else {
                CoreLogBuffer.warn("EXIT", "Exit IP check through tunnel loopback timed out")
            }
        }
    }

    private fun extractOutboundServerHost(configJson: String?, targetTag: String?): String? {
        if (configJson.isNullOrBlank()) return null
        return runCatching {
            val root = JSONObject(configJson)
            val outbounds = root.optJSONArray("outbounds")
            if (outbounds != null) {
                // First try exact targetTag match (e.g., node_2 from urltest group.selected)
                if (!targetTag.isNullOrBlank()) {
                    for (i in 0 until outbounds.length()) {
                        val obj = outbounds.optJSONObject(i) ?: continue
                        if (obj.optString("tag") == targetTag) {
                            val srv = obj.optString("server").trim()
                            if (srv.isNotBlank()) return srv
                        }
                    }
                }
                // Next try single proxy outbound or first node_* outbound
                for (i in 0 until outbounds.length()) {
                    val obj = outbounds.optJSONObject(i) ?: continue
                    val tag = obj.optString("tag")
                    val type = obj.optString("type")
                    if (type in setOf("selector", "urltest", "direct", "block", "dns")) continue
                    if (tag == SingBoxConfigBuilder.OUTBOUND_PROXY_TAG || tag.startsWith("node_")) {
                        val srv = obj.optString("server").trim()
                        if (srv.isNotBlank()) return srv
                    }
                }
            }
            // Fallback: check WireGuard endpoints array
            val endpoints = root.optJSONArray("endpoints")
            if (endpoints != null) {
                for (i in 0 until endpoints.length()) {
                    val ep = endpoints.optJSONObject(i) ?: continue
                    val peers = ep.optJSONArray("peers") ?: continue
                    val peerAddr = peers.optJSONObject(0)?.optString("address")?.trim().orEmpty()
                    if (peerAddr.isNotBlank()) return peerAddr
                }
            }
            null
        }.getOrNull()
    }

    private fun attachGroupClient() {
        try {
            val options = CommandClientOptions().apply {
                addCommand(Libbox.CommandGroup)
            }
            val handler = object : CommandClientHandler {
                override fun clearLogs() {}
                override fun connected() {}
                override fun disconnected(message: String?) {}
                override fun initializeClashMode(modeList: StringIterator?, currentMode: String?) {}
                override fun setDefaultLogLevel(level: Int) {}
                override fun updateClashMode(newMode: String?) {}
                override fun writeConnectionEvents(events: ConnectionEvents?) {}
                override fun writeLogs(messageList: LogIterator?) {}
                override fun writeServiceStatus(message: ServiceStatusMessage?) {}
                override fun writeStatus(message: StatusMessage?) {}
                override fun writeGroups(groups: OutboundGroupIterator?) {
                    if (groups == null || isStopping.get()) return
                    var bestDelay = Int.MAX_VALUE
                    var selectedNodeTag = ""
                    while (groups.hasNext()) {
                        val group = groups.next() ?: continue
                        val sel = runCatching { group.selected.orEmpty() }.getOrDefault("")
                        if (sel.startsWith("node_") && selectedNodeTag.isBlank()) {
                            selectedNodeTag = sel
                        }
                        val items = group.items
                        while (items != null && items.hasNext()) {
                            val item = items.next() ?: continue
                            val delayMs = item.urlTestDelay
                            if (delayMs in 1..15000 && delayMs < bestDelay) {
                                bestDelay = delayMs
                            }
                        }
                    }
                    if (bestDelay != Int.MAX_VALUE) {
                        lastObservedGroupDelayMs = bestDelay.toLong()
                        VpnStateHolder.setTunnelLatency(bestDelay.toLong())
                    }
                    if (selectedNodeTag.isNotBlank() && selectedNodeTag != lastResolvedOutboundTag) {
                        resolveExitGeoAsync(preferredTag = selectedNodeTag)
                    }
                }
            }
            val client = Libbox.newCommandClient(handler, options)
            client.connect()
            groupClient = client
        } catch (e: Throwable) {
            Log.w(TAG, "CommandClient group telemetry unavailable: ${e.message}")
        }
    }

    private fun runInTunnelUrlTestAsync() {
        serviceScope.launch {
            runInTunnelUrlTestInternal()
        }
    }

    private fun runInTunnelUrlTestInternal(): Boolean {
        VpnStateHolder.setTestingTunnel(true)
        val beforeDelay = lastObservedGroupDelayMs
        val targetTag = if (currentIsAutoMode) SingBoxConfigBuilder.OUTBOUND_AUTO_TAG else SingBoxConfigBuilder.OUTBOUND_PROXY_TAG
        return try {
            val client = groupClient ?: statusClient ?: Libbox.newStandaloneCommandClient()
            val startNs = System.nanoTime()
            client.urlTest(targetTag)
            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            val reported = if (lastObservedGroupDelayMs > 0L && lastObservedGroupDelayMs != beforeDelay) {
                lastObservedGroupDelayMs
            } else if (lastObservedGroupDelayMs > 0L && currentIsAutoMode) {
                lastObservedGroupDelayMs
            } else {
                elapsedMs
            }
            val succeeded = reported in 1L..15_000L
            VpnStateHolder.recordProbeResult(latencyMs = reported, succeeded = succeeded)
            CoreLogBuffer.ok("URLTEST", "Tunnel RTT: ${reported}ms ($targetTag)")
            succeeded
        } catch (e: Throwable) {
            Log.w(TAG, "In-tunnel urlTest failed: ${e.message}")
            CoreLogBuffer.warn("URLTEST", "Probe failed: ${e.message?.take(60) ?: "timeout"}")
            VpnStateHolder.recordProbeResult(latencyMs = -1L, succeeded = false)
            false
        }
    }

    private fun disconnectCommandClients() {
        val sc = statusClient
        statusClient = null
        try { sc?.disconnect() } catch (_: Throwable) {}

        val gc = groupClient
        groupClient = null
        try { gc?.disconnect() } catch (_: Throwable) {}
    }

    private fun closeTunDescriptor() {
        val pfd = tunPfd
        tunPfd = null
        try {
            pfd?.close()
        } catch (_: Throwable) {}
    }

    private fun stopVpnInternal(preserveError: Boolean = false) {
        if (!isStopping.compareAndSet(false, true)) return
        trafficSamplerJob?.cancel()
        trafficSamplerJob = null
        exitGeoJob?.cancel()
        exitGeoJob = null
        healthProbeJob?.cancel()
        healthProbeJob = null
        if (!preserveError) {
            VpnStateHolder.setDisconnecting()
        }

        serviceScope.launch {
            try {
                disconnectCommandClients()
                closeDefaultInterfaceMonitor(defaultInterfaceListener)
                try {
                    commandServer?.closeService()
                } catch (_: Throwable) {}
                try {
                    commandServer?.close()
                } catch (_: Throwable) {}
                commandServer = null
                closeTunDescriptor()
            } finally {
                if (!preserveError) {
                    VpnStateHolder.setDisconnected()
                    CoreLogBuffer.info("STOP", "Tunnel closed cleanly")
                }
                HivaQuickTileService.requestUpdate(this@HivaVpnService)
                HivaVpnWidgetProvider.updateAll(applicationContext)
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                    } else {
                        @Suppress("DEPRECATION")
                        stopForeground(true)
                    }
                } catch (_: Throwable) {}
                stopSelf()
            }
        }
    }

    override fun onRevoke() {
        stopVpnInternal()
        super.onRevoke()
    }

    override fun onDestroy() {
        trafficSamplerJob?.cancel()
        trafficSamplerJob = null
        exitGeoJob?.cancel()
        exitGeoJob = null
        healthProbeJob?.cancel()
        healthProbeJob = null
        if (!isStopping.get()) {
            disconnectCommandClients()
            closeDefaultInterfaceMonitor(defaultInterfaceListener)
            try {
                commandServer?.closeService()
            } catch (_: Throwable) {}
            try {
                commandServer?.close()
            } catch (_: Throwable) {}
            commandServer = null
            closeTunDescriptor()
            if (VpnStateHolder.telemetry.value.state != VpnConnectionState.ERROR) {
                VpnStateHolder.setDisconnected()
            }
            HivaQuickTileService.requestUpdate(this)
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    // -------------------------------------------------------------------------
    // PlatformInterface implementation (bridge between sing-box Go core & Android)
    // -------------------------------------------------------------------------

    override fun autoDetectInterfaceControl(fd: Int) {
        if (!protect(fd)) {
            throw IllegalStateException("عدم موفقیت در محافظت از سوکت (VpnService.protect).")
        }
    }

    override fun openTun(options: TunOptions): Int {
        val settings = VpnSettingsStore.settings.value
        val mtu = options.mtu.takeIf { it in 1280..9000 } ?: settings.effectiveMtu

        val builder = Builder()
            .setSession("Hiva Config")
            .setMtu(mtu)

        if (settings.enableKillSwitch) {
            builder.setBlocking(true)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setMetered(false)
        }

        val inet4Addr = options.inet4Address
        while (inet4Addr != null && inet4Addr.hasNext()) {
            val prefix = inet4Addr.next()
            builder.addAddress(prefix.address(), prefix.prefix())
        }

        val inet6Addr = options.inet6Address
        while (inet6Addr != null && inet6Addr.hasNext()) {
            val prefix = inet6Addr.next()
            try {
                builder.addAddress(prefix.address(), prefix.prefix())
            } catch (_: Throwable) {}
        }

        if (options.autoRoute) {
            try {
                val dnsServer = options.dnsServerAddress?.value
                if (!dnsServer.isNullOrBlank()) {
                    builder.addDnsServer(dnsServer)
                } else {
                    builder.addDnsServer("172.19.0.2")
                }
            } catch (_: Throwable) {
                builder.addDnsServer("1.1.1.1")
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                addRoutesModern(builder, options.inet4RouteAddress, options.inet4RouteExcludeAddress, isIpv6 = false)
                addRoutesModern(builder, options.inet6RouteAddress, options.inet6RouteExcludeAddress, isIpv6 = true)
            } else {
                addRoutesLegacy(builder, options.inet4RouteRange, isIpv6 = false)
                addRoutesLegacy(builder, options.inet6RouteRange, isIpv6 = true)
            }
        }

        // Prevent our own app sockets from ever looping back through the TUN
        try {
            builder.addDisallowedApplication(packageName)
        } catch (_: Throwable) {}

        // Apply user-configured split-tunneling excluded apps (curated presets, Play-compliant)
        for (pkg in settings.excludedPackages) {
            if (pkg.isNotBlank() && pkg != packageName) {
                try {
                    builder.addDisallowedApplication(pkg)
                } catch (_: Throwable) {
                    // App not installed — ignore safely
                }
            }
        }

        val excludePackages = options.excludePackage
        while (excludePackages != null && excludePackages.hasNext()) {
            val pkg = excludePackages.next()
            if (pkg.isNotBlank() && pkg != packageName) {
                try {
                    builder.addDisallowedApplication(pkg)
                } catch (_: Throwable) {}
            }
        }

        val includePackages = options.includePackage
        while (includePackages != null && includePackages.hasNext()) {
            val pkg = includePackages.next()
            if (pkg.isNotBlank() && pkg != packageName) {
                try {
                    builder.addAllowedApplication(pkg)
                } catch (_: Throwable) {}
            }
        }

        activeUnderlyingNetwork?.let { net ->
            try {
                builder.setUnderlyingNetworks(arrayOf(net))
            } catch (_: Throwable) {}
        }

        val pfd = builder.establish()
            ?: throw IllegalStateException("دسترسی VPN توسط سیستم تایید نشد یا با VPN دیگری تداخل دارد.")

        closeTunDescriptor()
        tunPfd = pfd
        return pfd.fd
    }

    private fun addRoutesModern(
        builder: Builder,
        includeRoutes: RoutePrefixIterator?,
        excludeRoutes: RoutePrefixIterator?,
        isIpv6: Boolean
    ) {
        var addedAny = false
        while (includeRoutes != null && includeRoutes.hasNext()) {
            val prefix = includeRoutes.next()
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    builder.addRoute(prefix.address(), prefix.prefix())
                }
                addedAny = true
            } catch (_: Throwable) {}
        }
        if (!addedAny && !isIpv6) {
            builder.addRoute("0.0.0.0", 0)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            while (excludeRoutes != null && excludeRoutes.hasNext()) {
                val prefix = excludeRoutes.next()
                try {
                    val ip = java.net.InetAddress.getByName(prefix.address())
                    builder.excludeRoute(android.net.IpPrefix(ip, prefix.prefix()))
                } catch (_: Throwable) {}
            }
        }
    }

    private fun addRoutesLegacy(
        builder: Builder,
        ranges: RoutePrefixIterator?,
        isIpv6: Boolean
    ) {
        var addedAny = false
        while (ranges != null && ranges.hasNext()) {
            val prefix = ranges.next()
            try {
                builder.addRoute(prefix.address(), prefix.prefix())
                addedAny = true
            } catch (_: Throwable) {}
        }
        if (!addedAny && !isIpv6) {
            builder.addRoute("0.0.0.0", 0)
        }
    }

    override fun startDefaultInterfaceMonitor(listener: InterfaceUpdateListener) {
        defaultInterfaceListener = listener
        val currentNet = connectivityManager.activeNetwork
        if (currentNet != null) {
            notifyInterfaceChanged(currentNet, listener)
        }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                notifyInterfaceChanged(network, listener)
            }

            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                notifyInterfaceChanged(network, listener)
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                notifyInterfaceChanged(network, listener)
            }

            override fun onLost(network: Network) {
                if (activeUnderlyingNetwork == network) {
                    activeUnderlyingNetwork = null
                }
            }
        }
        networkCallback = callback

        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                .build()
            connectivityManager.registerNetworkCallback(request, callback)
        } catch (e: Throwable) {
            Log.w(TAG, "Failed to register network callback: ${e.message}")
        }
    }

    private fun notifyInterfaceChanged(network: Network, listener: InterfaceUpdateListener) {
        try {
            val caps = connectivityManager.getNetworkCapabilities(network) ?: return
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return
            if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return

            val linkProps = connectivityManager.getLinkProperties(network) ?: return
            val ifaceName = linkProps.interfaceName ?: return
            val iface = JavaNetworkInterface.getByName(ifaceName)
            val index = iface?.index ?: return

            activeUnderlyingNetwork = network
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
                try {
                    setUnderlyingNetworks(arrayOf(network))
                } catch (_: Throwable) {}
            }

            val isExpensive = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
            listener.updateDefaultInterface(ifaceName, index, isExpensive, false)
        } catch (_: Throwable) {}
    }

    override fun closeDefaultInterfaceMonitor(listener: InterfaceUpdateListener?) {
        val cb = networkCallback
        networkCallback = null
        defaultInterfaceListener = null
        if (cb != null) {
            try {
                connectivityManager.unregisterNetworkCallback(cb)
            } catch (_: Throwable) {}
        }
    }

    override fun getInterfaces(): NetworkInterfaceIterator {
        val list = mutableListOf<LibboxNetworkInterface>()
        try {
            val activeNet = activeUnderlyingNetwork ?: connectivityManager.activeNetwork
            val activeCaps = activeNet?.let { connectivityManager.getNetworkCapabilities(it) }
            val activeLp = activeNet?.let { connectivityManager.getLinkProperties(it) }

            val ifaces = Collections.list(JavaNetworkInterface.getNetworkInterfaces() ?: Collections.emptyEnumeration())
            for (ni in ifaces) {
                if (ni.isLoopback || !ni.isUp) continue
                val addrs = ni.interfaceAddresses.mapNotNull { ia ->
                    val host = ia.address?.hostAddress?.substringBefore("%") ?: return@mapNotNull null
                    "$host/${ia.networkPrefixLength}"
                }
                if (addrs.isEmpty()) continue

                val libNi = LibboxNetworkInterface().apply {
                    index = ni.index
                    mtu = runCatching { ni.mtu }.getOrDefault(1500)
                    name = ni.name
                    addresses = listToStringIterator(addrs)
                    flags = buildInterfaceFlags(ni)
                    type = when {
                        activeLp?.interfaceName == ni.name && activeCaps != null -> {
                            when {
                                activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> Libbox.InterfaceTypeWIFI
                                activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> Libbox.InterfaceTypeCellular
                                activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> Libbox.InterfaceTypeEthernet
                                else -> Libbox.InterfaceTypeOther
                            }
                        }
                        ni.name.startsWith("wlan") -> Libbox.InterfaceTypeWIFI
                        ni.name.startsWith("rmnet") || ni.name.startsWith("ccmni") -> Libbox.InterfaceTypeCellular
                        else -> Libbox.InterfaceTypeOther
                    }
                    dnsServer = if (activeLp?.interfaceName == ni.name) {
                        listToStringIterator(activeLp.dnsServers.mapNotNull { it.hostAddress })
                    } else {
                        listToStringIterator(emptyList())
                    }
                    metered = if (activeLp?.interfaceName == ni.name && activeCaps != null) {
                        !activeCaps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
                    } else {
                        false
                    }
                }
                list.add(libNi)
            }
        } catch (e: Throwable) {
            Log.w(TAG, "getInterfaces error: ${e.message}")
        }

        return object : NetworkInterfaceIterator {
            private val iter = list.iterator()
            override fun hasNext(): Boolean = iter.hasNext()
            override fun next(): LibboxNetworkInterface = iter.next()
        }
    }

    private fun buildInterfaceFlags(ni: JavaNetworkInterface): Int {
        var flags = 0
        runCatching {
            if (ni.isUp) flags = flags or 1
            if (ni.isLoopback) flags = flags or 4
            if (ni.isPointToPoint) flags = flags or 8
            if (ni.supportsMulticast()) flags = flags or 16
        }
        return flags
    }

    override fun findConnectionOwner(
        ipProtocol: Int,
        sourceAddress: String?,
        sourcePort: Int,
        destinationAddress: String?,
        destinationPort: Int
    ): ConnectionOwner {
        val owner = ConnectionOwner()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !sourceAddress.isNullOrBlank() && !destinationAddress.isNullOrBlank()) {
            try {
                val src = InetSocketAddress(sourceAddress, sourcePort)
                val dst = InetSocketAddress(destinationAddress, destinationPort)
                val uid = connectivityManager.getConnectionOwnerUid(ipProtocol, src, dst)
                if (uid > 0) {
                    owner.userId = uid
                    val pkgs = packageManager.getPackagesForUid(uid)
                    if (!pkgs.isNullOrEmpty()) {
                        owner.androidPackageName = pkgs[0]
                    }
                }
            } catch (_: Throwable) {}
        }
        return owner
    }

    override fun clearDNSCache() {}

    override fun includeAllNetworks(): Boolean = false

    private val androidLocalDns = object : LocalDNSTransport {
        override fun raw(): Boolean = false

        override fun exchange(ctx: ExchangeContext?, message: ByteArray?) {
            ctx?.errorCode(2)
        }

        override fun lookup(ctx: ExchangeContext?, network: String?, domain: String?) {
            if (ctx == null || domain.isNullOrBlank()) {
                ctx?.errorCode(3)
                return
            }
            val cancelled = AtomicBoolean(false)
            val replied = AtomicBoolean(false)
            fun replySuccess(value: String) {
                if (!cancelled.get() && replied.compareAndSet(false, true)) {
                    runCatching { ctx.success(value) }
                }
            }
            fun replyError(code: Int) {
                if (!cancelled.get() && replied.compareAndSet(false, true)) {
                    runCatching { ctx.errorCode(code) }
                }
            }
            runCatching {
                ctx.onCancel(object : Func {
                    override fun invoke() {
                        cancelled.set(true)
                    }
                })
            }
            serviceScope.launch {
                if (cancelled.get()) return@launch
                try {
                    val underlying = activeUnderlyingNetwork ?: connectivityManager.activeNetwork
                    val caps = underlying?.let { connectivityManager.getNetworkCapabilities(it) }
                    val addrs: Array<InetAddress> = if (underlying != null && caps != null && !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                        runCatching { underlying.getAllByName(domain) }
                            .getOrElse { InetAddress.getAllByName(domain) }
                    } else {
                        InetAddress.getAllByName(domain)
                    }
                    if (cancelled.get()) return@launch
                    val net = network.orEmpty().lowercase()
                    val filtered = when {
                        net.contains("ip4") && !net.contains("ip6") -> addrs.filterIsInstance<Inet4Address>()
                        net.contains("ip6") && !net.contains("ip4") -> addrs.filterIsInstance<Inet6Address>()
                        else -> addrs.toList()
                    }
                    val list = (if (filtered.isNotEmpty()) filtered else addrs.toList())
                        .mapNotNull { it.hostAddress?.substringBefore("%") }
                        .filterNot { ip -> PingTester.isDnsSpoofed(ip) }
                    val joined = list.joinToString("\n")
                    if (joined.isBlank()) {
                        replyError(3)
                    } else {
                        replySuccess(joined)
                    }
                } catch (_: UnknownHostException) {
                    replyError(3)
                } catch (_: Throwable) {
                    replyError(2)
                }
            }
        }
    }

    override fun localDNSTransport(): LocalDNSTransport = androidLocalDns

    override fun readWIFIState(): WIFIState? = null

    override fun sendNotification(notification: LibboxNotification) {
        val title = notification.title.orEmpty().ifBlank { getString(R.string.app_name) }
        val body = notification.body.orEmpty()
        if (body.isNotBlank()) {
            updateNotification(title, body, force = true)
        }
    }

    override fun systemCertificates(): StringIterator = listToStringIterator(emptyList())

    override fun underNetworkExtension(): Boolean = false

    override fun usePlatformAutoDetectInterfaceControl(): Boolean = true

    override fun useProcFS(): Boolean = false

    // -------------------------------------------------------------------------
    // CommandServerHandler implementation
    // -------------------------------------------------------------------------

    override fun getSystemProxyStatus(): SystemProxyStatus {
        return SystemProxyStatus().apply {
            available = false
            enabled = false
        }
    }

    override fun serviceReload() {
        val json = currentConfigJson ?: return
        val server = commandServer ?: return
        server.startOrReloadService(json, OverrideOptions())
    }

    override fun serviceStop() {
        stopVpnInternal()
    }

    override fun setSystemProxyEnabled(isEnabled: Boolean) {}

    override fun writeDebugMessage(message: String?) {
        if (!message.isNullOrBlank()) {
            Log.d(TAG, message)
            CoreLogBuffer.info("CORE", message)
        }
    }

    // -------------------------------------------------------------------------
    // Notification helpers
    // -------------------------------------------------------------------------

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                getString(R.string.vpn_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.vpn_channel_description)
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(title: String, text: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, HivaVpnService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentPending)
            .addAction(0, getString(R.string.vpn_action_disconnect), stopPending)
            .build()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(title: String, text: String, force: Boolean) {
        val now = System.currentTimeMillis()
        if (!force && now - lastNotificationUpdateMs < 1500L) return
        lastNotificationUpdateMs = now
        try {
            notificationManager.notify(NOTIFICATION_ID, buildNotification(title, text))
        } catch (_: Throwable) {}
    }

    private fun listToStringIterator(values: List<String>): StringIterator {
        return object : StringIterator {
            private var idx = 0
            override fun hasNext(): Boolean = idx < values.size
            override fun len(): Int = values.size
            override fun next(): String = values[idx++]
        }
    }

    private fun humanizeError(e: Throwable, stage: String = "START"): String {
        val raw = e.message.orEmpty().trim()
        val typed = AppError.CoreStartError(
            stage = stage,
            rawReason = raw,
            recoverable = raw.contains("address already in use", ignoreCase = true) ||
                raw.contains("timeout", ignoreCase = true)
        )
        return typed.userMessage
    }

    private data class LastVpnSession(
        val configJson: String,
        val fallbackJson: String?,
        val configId: String?,
        val configName: String,
        val server: String,
        val port: Int,
        val flag: String,
        val protocol: String,
        val isAutoMode: Boolean,
        val groupSize: Int,
        val engineLabel: String
    )

    companion object {
        private const val TAG = "HivaVpnService"
        private const val NOTIFICATION_CHANNEL_ID = "hiva_vpn_channel"
        private const val NOTIFICATION_ID = 2027
        private const val PREFS_LAST_SESSION = "hiva_vpn_last_session"

        const val ACTION_START = "com.example.vpn.ACTION_START"
        const val ACTION_STOP = "com.example.vpn.ACTION_STOP"
        const val ACTION_URL_TEST = "com.example.vpn.ACTION_URL_TEST"
        const val ACTION_TOGGLE_LAST = "com.example.vpn.ACTION_TOGGLE_LAST"

        private const val EXTRA_CONFIG_JSON = "extra_config_json"
        private const val EXTRA_FALLBACK_JSON = "extra_fallback_json"
        private const val EXTRA_CONFIG_ID = "extra_config_id"
        private const val EXTRA_CONFIG_NAME = "extra_config_name"
        private const val EXTRA_CONFIG_SERVER = "extra_config_server"
        private const val EXTRA_CONFIG_PORT = "extra_config_port"
        private const val EXTRA_CONFIG_FLAG = "extra_config_flag"
        private const val EXTRA_CONFIG_PROTOCOL = "extra_config_protocol"
        private const val EXTRA_IS_AUTO_MODE = "extra_is_auto_mode"
        private const val EXTRA_GROUP_SIZE = "extra_group_size"
        private const val EXTRA_ENGINE_LABEL = "extra_engine_label"
        private const val KEY_WAS_CONNECTED = "was_connected"
        private const val KEY_USER_STOPPED = "user_stopped"

        private val libboxInitialized = AtomicBoolean(false)

        fun initializeLibboxOnce(context: Context) {
            if (!libboxInitialized.compareAndSet(false, true)) return
            val appCtx = context.applicationContext
            val baseDir = appCtx.filesDir
            val workingDir = File(baseDir, "singbox").apply { mkdirs() }
            val tempDir = File(appCtx.cacheDir, "singbox").apply { mkdirs() }

            val setupOptions = SetupOptions().apply {
                basePath = baseDir.absolutePath
                workingPath = workingDir.absolutePath
                tempPath = tempDir.absolutePath
                fixAndroidStack = true
                logMaxLines = 200L
                debug = false
            }
            try {
                Libbox.setup(setupOptions)
            } catch (e: Throwable) {
                libboxInitialized.set(false)
                throw e
            }
        }

        private fun saveLastSession(context: Context, session: LastVpnSession) {
            runCatching {
                context.getSharedPreferences(PREFS_LAST_SESSION, Context.MODE_PRIVATE)
                    .edit()
                    .putString(EXTRA_CONFIG_JSON, session.configJson)
                    .putString(EXTRA_FALLBACK_JSON, session.fallbackJson)
                    .putString(EXTRA_CONFIG_ID, session.configId)
                    .putString(EXTRA_CONFIG_NAME, session.configName)
                    .putString(EXTRA_CONFIG_SERVER, session.server)
                    .putInt(EXTRA_CONFIG_PORT, session.port)
                    .putString(EXTRA_CONFIG_FLAG, session.flag)
                    .putString(EXTRA_CONFIG_PROTOCOL, session.protocol)
                    .putBoolean(EXTRA_IS_AUTO_MODE, session.isAutoMode)
                    .putInt(EXTRA_GROUP_SIZE, session.groupSize)
                    .putString(EXTRA_ENGINE_LABEL, session.engineLabel)
                    .apply()
            }
        }

        private fun loadLastSession(context: Context): LastVpnSession? {
            return runCatching {
                val prefs = context.getSharedPreferences(PREFS_LAST_SESSION, Context.MODE_PRIVATE)
                val json = prefs.getString(EXTRA_CONFIG_JSON, null) ?: return null
                LastVpnSession(
                    configJson = json,
                    fallbackJson = prefs.getString(EXTRA_FALLBACK_JSON, null),
                    configId = prefs.getString(EXTRA_CONFIG_ID, null),
                    configName = prefs.getString(EXTRA_CONFIG_NAME, "Hiva Config") ?: "Hiva Config",
                    server = prefs.getString(EXTRA_CONFIG_SERVER, "") ?: "",
                    port = prefs.getInt(EXTRA_CONFIG_PORT, 0),
                    flag = prefs.getString(EXTRA_CONFIG_FLAG, "🌐") ?: "🌐",
                    protocol = prefs.getString(EXTRA_CONFIG_PROTOCOL, "") ?: "",
                    isAutoMode = prefs.getBoolean(EXTRA_IS_AUTO_MODE, false),
                    groupSize = prefs.getInt(EXTRA_GROUP_SIZE, 1).coerceAtLeast(1),
                    engineLabel = prefs.getString(EXTRA_ENGINE_LABEL, "") ?: ""
                )
            }.getOrNull()
        }

        fun hasSavedSession(context: Context): Boolean {
            return runCatching {
                !context.getSharedPreferences(PREFS_LAST_SESSION, Context.MODE_PRIVATE)
                    .getString(EXTRA_CONFIG_JSON, null)
                    .isNullOrBlank()
            }.getOrDefault(false)
        }

        private fun markSessionActive(context: Context) {
            runCatching {
                context.getSharedPreferences(PREFS_LAST_SESSION, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(KEY_WAS_CONNECTED, true)
                    .putBoolean(KEY_USER_STOPPED, false)
                    .apply()
            }
        }

        private fun markSessionStopped(context: Context, userStopped: Boolean) {
            runCatching {
                context.getSharedPreferences(PREFS_LAST_SESSION, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(KEY_WAS_CONNECTED, false)
                    .putBoolean(KEY_USER_STOPPED, userStopped)
                    .apply()
            }
        }

        private fun wasSessionActive(context: Context): Boolean {
            return runCatching {
                val prefs = context.getSharedPreferences(PREFS_LAST_SESSION, Context.MODE_PRIVATE)
                prefs.getBoolean(KEY_WAS_CONNECTED, false) && !prefs.getBoolean(KEY_USER_STOPPED, true)
            }.getOrDefault(false)
        }

        /**
         * Launches single-node VPN connection with current [VpnSettings] and automatic safe fallback.
         */
        fun start(
            context: Context,
            config: ProxyConfig,
            settings: VpnSettings = VpnSettingsStore.settings.value,
            chainRelayConfig: ProxyConfig? = null
        ): String? {
            val configJson = try {
                SingBoxConfigBuilder.buildConfigJson(
                    config = config,
                    includeTun = true,
                    settings = settings,
                    chainRelayConfig = chainRelayConfig
                )
            } catch (e: IllegalArgumentException) {
                val msg = e.message ?: "کانفیگ نامعتبر است."
                CoreLogBuffer.error("BUILD", msg)
                VpnStateHolder.setError(msg)
                return msg
            } catch (e: Throwable) {
                val msg = "خطا در آماده‌سازی کانفیگ: ${e.message?.take(80) ?: "unknown"}"
                CoreLogBuffer.error("BUILD", msg)
                VpnStateHolder.setError(msg)
                return msg
            }

            val fallbackJson = runCatching {
                SingBoxConfigBuilder.buildConfigJson(
                    config = config,
                    includeTun = true,
                    settings = SingBoxConfigBuilder.safeFallbackSettings(settings),
                    chainRelayConfig = null
                )
            }.getOrNull()

            val engineLabel = settings.engineSummary
            VpnStateHolder.setConnecting(
                config = config,
                isAutoMode = false,
                groupSize = 1,
                engineLabel = engineLabel
            )

            return dispatchStartIntent(
                context = context,
                configJson = configJson,
                fallbackJson = fallbackJson,
                configId = config.id,
                configName = config.displayTitle,
                server = config.server,
                port = config.port,
                flag = config.flagEmoji.ifBlank { "🌐" },
                protocol = config.protocol.label,
                isAutoMode = false,
                groupSize = 1,
                engineLabel = engineLabel
            )
        }

        /**
         * Launches an intelligent `urltest` auto-failover group across up to 12 fastest valid nodes.
         */
        fun startAuto(
            context: Context,
            candidates: List<ProxyConfig>,
            settings: VpnSettings = VpnSettingsStore.settings.value,
            chainRelayConfig: ProxyConfig? = null
        ): String? {
            val (configJson, groupSize) = try {
                SingBoxConfigBuilder.buildAutoGroupConfigJson(
                    candidates = candidates,
                    includeTun = true,
                    settings = settings,
                    chainRelayConfig = chainRelayConfig
                )
            } catch (e: IllegalArgumentException) {
                val msg = e.message ?: "سرور مناسبی برای اتصال هوشمند یافت نشد."
                CoreLogBuffer.error("BUILD", msg)
                VpnStateHolder.setError(msg)
                return msg
            } catch (e: Throwable) {
                val msg = "خطا در ساخت گروه هوشمند: ${e.message?.take(80) ?: "unknown"}"
                CoreLogBuffer.error("BUILD", msg)
                VpnStateHolder.setError(msg)
                return msg
            }

            val fallbackJson = runCatching {
                SingBoxConfigBuilder.buildAutoGroupConfigJson(
                    candidates = candidates,
                    includeTun = true,
                    settings = SingBoxConfigBuilder.safeFallbackSettings(settings),
                    chainRelayConfig = null
                ).first
            }.getOrNull()

            val lead = candidates.firstOrNull() ?: return "لیست سرورها خالی است."
            val isRealGroup = groupSize > 1
            val engineLabel = settings.engineSummary
            val displayName = if (isRealGroup) "اتصال هوشمند ($groupSize سرور)" else lead.displayTitle

            VpnStateHolder.setConnecting(
                config = lead,
                isAutoMode = isRealGroup,
                groupSize = groupSize,
                engineLabel = engineLabel
            )

            return dispatchStartIntent(
                context = context,
                configJson = configJson,
                fallbackJson = fallbackJson,
                configId = lead.id,
                configName = displayName,
                server = lead.server,
                port = lead.port,
                flag = if (isRealGroup) "⚡" else lead.flagEmoji.ifBlank { "🌐" },
                protocol = if (isRealGroup) "AUTO · URLTEST" else lead.protocol.label,
                isAutoMode = isRealGroup,
                groupSize = groupSize,
                engineLabel = engineLabel
            )
        }

        private fun dispatchStartIntent(
            context: Context,
            configJson: String,
            fallbackJson: String?,
            configId: String?,
            configName: String,
            server: String,
            port: Int,
            flag: String,
            protocol: String,
            isAutoMode: Boolean,
            groupSize: Int,
            engineLabel: String
        ): String? {
            val intent = Intent(context, HivaVpnService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_CONFIG_JSON, configJson)
                if (!fallbackJson.isNullOrBlank()) putExtra(EXTRA_FALLBACK_JSON, fallbackJson)
                putExtra(EXTRA_CONFIG_ID, configId)
                putExtra(EXTRA_CONFIG_NAME, configName)
                putExtra(EXTRA_CONFIG_SERVER, server)
                putExtra(EXTRA_CONFIG_PORT, port)
                putExtra(EXTRA_CONFIG_FLAG, flag)
                putExtra(EXTRA_CONFIG_PROTOCOL, protocol)
                putExtra(EXTRA_IS_AUTO_MODE, isAutoMode)
                putExtra(EXTRA_GROUP_SIZE, groupSize)
                putExtra(EXTRA_ENGINE_LABEL, engineLabel)
            }

            return try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                null
            } catch (e: Throwable) {
                val msg = "امکان شروع سرویس VPN وجود ندارد: ${e.message?.take(80) ?: ""}"
                VpnStateHolder.setError(msg)
                msg
            }
        }

        fun requestUrlTest(context: Context) {
            val intent = Intent(context, HivaVpnService::class.java).apply {
                action = ACTION_URL_TEST
            }
            try {
                context.startService(intent)
            } catch (_: Throwable) {
                VpnStateHolder.setTestingTunnel(false)
            }
        }

        fun toggleLast(context: Context): Boolean {
            val state = VpnStateHolder.telemetry.value.state
            if (state == VpnConnectionState.CONNECTED || state == VpnConnectionState.CONNECTING) {
                stop(context)
                return true
            }
            if (!hasSavedSession(context)) return false
            val intent = Intent(context, HivaVpnService::class.java).apply {
                action = ACTION_TOGGLE_LAST
            }
            return try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                true
            } catch (_: Throwable) {
                false
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, HivaVpnService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (_: Throwable) {
                VpnStateHolder.setDisconnected()
            }
        }
    }
}
