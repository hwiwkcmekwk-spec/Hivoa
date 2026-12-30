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

data class VpnTelemetry(
    val state: VpnConnectionState = VpnConnectionState.DISCONNECTED,
    val activeConfig: ProxyConfig? = null,
    val activeConfigId: String? = null,
    val activeName: String = "",
    val activeServer: String = "",
    val activePort: Int = 0,
    val activeFlag: String = "🌐",
    val activeProtocol: String = "",
    val connectedSinceMs: Long = 0L,
    val uplinkBytesPerSec: Long = 0L,
    val downlinkBytesPerSec: Long = 0L,
    val uplinkTotalBytes: Long = 0L,
    val downlinkTotalBytes: Long = 0L,
    val errorMessage: String? = null
) {
    val isActive: Boolean
        get() = state == VpnConnectionState.CONNECTED || state == VpnConnectionState.CONNECTING
}

object VpnStateHolder {
    private val _telemetry = MutableStateFlow(VpnTelemetry())
    val telemetry: StateFlow<VpnTelemetry> = _telemetry.asStateFlow()

    fun setConnecting(config: ProxyConfig) {
        _telemetry.value = VpnTelemetry(
            state = VpnConnectionState.CONNECTING,
            activeConfig = config,
            activeConfigId = config.id,
            activeName = config.displayTitle,
            activeServer = config.server,
            activePort = config.port,
            activeFlag = config.flagEmoji.ifBlank { "🌐" },
            activeProtocol = config.protocol.label,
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
        protocol: String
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
                errorMessage = null
            )
        }
    }

    fun setConnected() {
        _telemetry.update { current ->
            current.copy(
                state = VpnConnectionState.CONNECTED,
                connectedSinceMs = if (current.connectedSinceMs > 0L) current.connectedSinceMs else System.currentTimeMillis(),
                errorMessage = null
            )
        }
    }

    fun updateTraffic(
        uplinkBps: Long,
        downlinkBps: Long,
        uplinkTotal: Long,
        downlinkTotal: Long
    ) {
        _telemetry.update { current ->
            if (current.state != VpnConnectionState.CONNECTED) return@update current
            current.copy(
                uplinkBytesPerSec = uplinkBps.coerceAtLeast(0L),
                downlinkBytesPerSec = downlinkBps.coerceAtLeast(0L),
                uplinkTotalBytes = uplinkTotal.coerceAtLeast(0L),
                downlinkTotalBytes = downlinkTotal.coerceAtLeast(0L)
            )
        }
    }

    fun setDisconnecting() {
        _telemetry.update { current ->
            current.copy(
                state = VpnConnectionState.DISCONNECTING,
                uplinkBytesPerSec = 0L,
                downlinkBytesPerSec = 0L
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
