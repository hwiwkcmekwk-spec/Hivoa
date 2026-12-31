package com.example.vpn

import com.example.model.ProxyConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

enum class VpnConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    DISCONNECTING,
    ERROR
}

enum class TunnelHealthStatus {
    IDLE,
    VERIFYING,
    VERIFIED,
    DEGRADED,
    NO_INTERNET
}

private const val MAX_WAVE_SAMPLES = 30
private const val MAX_RTT_SAMPLES = 12

data class VpnTelemetry(
    val state: VpnConnectionState = VpnConnectionState.DISCONNECTED,
    val activeConfig: ProxyConfig? = null,
    val activeConfigId: String? = null,
    val activeName: String = "",
    val activeServer: String = "",
    val activePort: Int = 0,
    val activeFlag: String = "🌐",
    val activeProtocol: String = "",
    val isAutoMode: Boolean = false,
    val activeGroupSize: Int = 1,
    val activeEngineLabel: String = "",
    val connectedSinceMs: Long = 0L,
    val uplinkBytesPerSec: Long = 0L,
    val downlinkBytesPerSec: Long = 0L,
    val peakDownlinkBps: Long = 0L,
    val peakUplinkBps: Long = 0L,
    val uplinkTotalBytes: Long = 0L,
    val downlinkTotalBytes: Long = 0L,
    val connectionsCount: Int = 0,
    val tunnelLatencyMs: Long = -1L,
    val isTestingTunnel: Boolean = false,
    val speedSource: String = "",
    val exitIp: String = "",
    val exitCountryCode: String = "",
    val exitCountryName: String = "",
    val exitCity: String = "",
    val exitIsp: String = "",
    val exitFlagVerified: Boolean = false,
    val healthStatus: TunnelHealthStatus = TunnelHealthStatus.IDLE,
    val probesSent: Int = 0,
    val probesFailed: Int = 0,
    val packetLossPercent: Int = 0,
    val jitterMs: Long = 0L,
    val stabilityScore: Int = 0,
    val rttSamples: List<Long> = emptyList(),
    val downlinkHistory: List<Long> = emptyList(),
    val uplinkHistory: List<Long> = emptyList(),
    val errorMessage: String? = null
) {
    val isActive: Boolean
        get() = state == VpnConnectionState.CONNECTED || state == VpnConnectionState.CONNECTING
}

object VpnStateHolder {
    private val _telemetry = MutableStateFlow(VpnTelemetry())
    val telemetry: StateFlow<VpnTelemetry> = _telemetry.asStateFlow()

    fun setConnecting(
        config: ProxyConfig,
        isAutoMode: Boolean = false,
        groupSize: Int = 1,
        engineLabel: String = ""
    ) {
        _telemetry.value = VpnTelemetry(
            state = VpnConnectionState.CONNECTING,
            activeConfig = config,
            activeConfigId = config.id,
            activeName = if (isAutoMode) "اتصال هوشمند ($groupSize سرور)" else config.displayTitle,
            activeServer = config.server,
            activePort = config.port,
            activeFlag = if (isAutoMode) "⚡" else config.flagEmoji.ifBlank { "🌐" },
            activeProtocol = if (isAutoMode) "AUTO · URLTEST" else config.protocol.label,
            isAutoMode = isAutoMode,
            activeGroupSize = groupSize.coerceAtLeast(1),
            activeEngineLabel = engineLabel,
            connectedSinceMs = 0L,
            errorMessage = null
        )
    }

    fun setConnectingMeta(
        id: String?,
        name: String,
        server: String,
        port: Int,
        flag: String,
        protocol: String,
        isAutoMode: Boolean = false,
        groupSize: Int = 1,
        engineLabel: String = ""
    ) {
        _telemetry.update { current ->
            current.copy(
                state = VpnConnectionState.CONNECTING,
                activeConfigId = id ?: current.activeConfigId,
                activeName = name.ifBlank { current.activeName },
                activeServer = server.ifBlank { current.activeServer },
                activePort = if (port > 0) port else current.activePort,
                activeFlag = flag.ifBlank { current.activeFlag },
                activeProtocol = protocol.ifBlank { current.activeProtocol },
                isAutoMode = isAutoMode,
                activeGroupSize = groupSize.coerceAtLeast(1),
                activeEngineLabel = engineLabel.ifBlank { current.activeEngineLabel },
                errorMessage = null
            )
        }
    }

    fun setConnected(engineLabel: String? = null) {
        _telemetry.update { current ->
            current.copy(
                state = VpnConnectionState.CONNECTED,
                activeEngineLabel = engineLabel ?: current.activeEngineLabel,
                connectedSinceMs = if (current.connectedSinceMs > 0L) current.connectedSinceMs else System.currentTimeMillis(),
                healthStatus = if (current.healthStatus == TunnelHealthStatus.IDLE) TunnelHealthStatus.VERIFYING else current.healthStatus,
                errorMessage = null
            )
        }
    }

    fun setHealthVerifying() {
        _telemetry.update { current ->
            if (current.state != VpnConnectionState.CONNECTED) return@update current
            current.copy(healthStatus = TunnelHealthStatus.VERIFYING, isTestingTunnel = true)
        }
    }

    fun recordProbeResult(latencyMs: Long, succeeded: Boolean) {
        _telemetry.update { current ->
            if (current.state != VpnConnectionState.CONNECTED) return@update current
            val sent = current.probesSent + 1
            val failed = current.probesFailed + if (succeeded) 0 else 1
            val lossPct = ((failed * 100f) / sent.coerceAtLeast(1)).toInt().coerceIn(0, 100)
            val nextRtts = if (succeeded && latencyMs > 0L) {
                (current.rttSamples + latencyMs).takeLast(MAX_RTT_SAMPLES)
            } else {
                current.rttSamples
            }
            val jitter = if (nextRtts.size >= 2) {
                var sumDelta = 0L
                for (i in 1 until nextRtts.size) {
                    sumDelta += kotlin.math.abs(nextRtts[i] - nextRtts[i - 1])
                }
                sumDelta / (nextRtts.size - 1)
            } else 0L
            val avgRtt = if (nextRtts.isNotEmpty()) nextRtts.average().toLong() else latencyMs
            val stability = if (!succeeded && nextRtts.isEmpty()) {
                0
            } else {
                val rttPenalty = ((avgRtt - 120L).coerceAtLeast(0L) / 25L).toInt().coerceAtMost(35)
                val jitterPenalty = (jitter / 15L).toInt().coerceAtMost(20)
                val lossPenalty = (lossPct * 0.7f).toInt().coerceAtMost(60)
                (100 - rttPenalty - jitterPenalty - lossPenalty).coerceIn(5, 100)
            }
            val status = when {
                succeeded && latencyMs in 1..1500 -> TunnelHealthStatus.VERIFIED
                succeeded -> TunnelHealthStatus.DEGRADED
                nextRtts.isNotEmpty() -> TunnelHealthStatus.DEGRADED
                else -> TunnelHealthStatus.NO_INTERNET
            }
            current.copy(
                tunnelLatencyMs = if (succeeded && latencyMs > 0L) latencyMs else current.tunnelLatencyMs,
                isTestingTunnel = false,
                healthStatus = status,
                probesSent = sent,
                probesFailed = failed,
                packetLossPercent = lossPct,
                jitterMs = jitter,
                stabilityScore = stability,
                rttSamples = nextRtts
            )
        }
    }

    fun setExitGeo(info: com.example.model.IpLocationInfo) {
        if (info.ip.isBlank() && info.countryCode.isBlank()) return
        _telemetry.update { current ->
            if (current.state != VpnConnectionState.CONNECTED) return@update current
            val cleanFlag = info.flagEmoji.ifBlank { current.activeFlag }
            current.copy(
                activeFlag = cleanFlag,
                exitIp = info.ip.ifBlank { current.exitIp },
                exitCountryCode = info.countryCode.ifBlank { current.exitCountryCode },
                exitCountryName = info.countryName.ifBlank { current.exitCountryName },
                exitCity = info.city.ifBlank { current.exitCity },
                exitIsp = info.isp.ifBlank { current.exitIsp },
                exitFlagVerified = info.countryCode.isNotBlank() && info.flagEmoji.isNotBlank()
            )
        }
    }

    fun updateTraffic(
        uplinkBps: Long,
        downlinkBps: Long,
        uplinkTotal: Long,
        downlinkTotal: Long,
        connectionsOut: Int = 0,
        source: String = ""
    ) {
        _telemetry.update { current ->
            if (current.state != VpnConnectionState.CONNECTED) return@update current
            val up = uplinkBps.coerceAtLeast(0L)
            val down = downlinkBps.coerceAtLeast(0L)
            val nextDownHist = (current.downlinkHistory + down).takeLast(MAX_WAVE_SAMPLES)
            val nextUpHist = (current.uplinkHistory + up).takeLast(MAX_WAVE_SAMPLES)
            current.copy(
                uplinkBytesPerSec = up,
                downlinkBytesPerSec = down,
                peakDownlinkBps = maxOf(current.peakDownlinkBps, down),
                peakUplinkBps = maxOf(current.peakUplinkBps, up),
                uplinkTotalBytes = maxOf(current.uplinkTotalBytes, uplinkTotal.coerceAtLeast(0L)),
                downlinkTotalBytes = maxOf(current.downlinkTotalBytes, downlinkTotal.coerceAtLeast(0L)),
                connectionsCount = if (connectionsOut > 0) connectionsOut else current.connectionsCount,
                speedSource = source.ifBlank { current.speedSource },
                downlinkHistory = nextDownHist,
                uplinkHistory = nextUpHist
            )
        }
    }

    fun setTestingTunnel(testing: Boolean) {
        _telemetry.update { it.copy(isTestingTunnel = testing) }
    }

    fun setTunnelLatency(ms: Long) {
        _telemetry.update { it.copy(tunnelLatencyMs = ms, isTestingTunnel = false) }
    }

    fun setDisconnecting() {
        _telemetry.update { current ->
            current.copy(
                state = VpnConnectionState.DISCONNECTING,
                uplinkBytesPerSec = 0L,
                downlinkBytesPerSec = 0L,
                isTestingTunnel = false
            )
        }
    }

    fun setDisconnected() {
        _telemetry.value = VpnTelemetry(state = VpnConnectionState.DISCONNECTED)
    }

    fun setError(message: String) {
        _telemetry.update { current ->
            current.copy(
                state = VpnConnectionState.ERROR,
                connectedSinceMs = 0L,
                uplinkBytesPerSec = 0L,
                downlinkBytesPerSec = 0L,
                isTestingTunnel = false,
                errorMessage = message
            )
        }
    }

    fun formatRate(bytesPerSec: Long): String {
        val b = bytesPerSec.coerceAtLeast(0L)
        return when {
            b >= 1_048_576L -> String.format(Locale.US, "%.1f MB/s", b / 1_048_576.0)
            b >= 1024L -> String.format(Locale.US, "%.1f KB/s", b / 1024.0)
            else -> "$b B/s"
        }
    }

    fun formatBytes(bytes: Long): String {
        val b = bytes.coerceAtLeast(0L)
        return when {
            b >= 1_073_741_824L -> String.format(Locale.US, "%.2f GB", b / 1_073_741_824.0)
            b >= 1_048_576L -> String.format(Locale.US, "%.1f MB", b / 1_048_576.0)
            b >= 1024L -> String.format(Locale.US, "%.0f KB", b / 1024.0)
            else -> "$b B"
        }
    }

    fun formatDuration(elapsedMs: Long): String {
        val totalSec = (elapsedMs / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hours, mins, secs)
    }
}
