package com.example.vpn

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.example.MainActivity
import com.example.R

/**
 * Android Quick Settings tile for one-tap VPN toggle from the notification shade.
 * Complies with Android 14+ foreground/activity launch restrictions.
 */
@RequiresApi(Build.VERSION_CODES.N)
class HivaQuickTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val state = VpnStateHolder.telemetry.value.state
        if (state == VpnConnectionState.CONNECTED || state == VpnConnectionState.CONNECTING) {
            HivaVpnService.stop(this)
            refreshTile(overrideState = Tile.STATE_INACTIVE, subtitle = getString(R.string.qs_tile_disconnected))
            return
        }

        // If VPN permission hasn't been granted yet or no saved session exists, open the app cleanly
        val needsPrepare = VpnService.prepare(this) != null
        if (needsPrepare || !HivaVpnService.hasSavedSession(this)) {
            openMainApp()
            return
        }

        val started = HivaVpnService.toggleLast(this)
        if (started) {
            refreshTile(overrideState = Tile.STATE_ACTIVE, subtitle = getString(R.string.qs_tile_connecting))
        } else {
            openMainApp()
        }
    }

    private fun refreshTile(overrideState: Int? = null, subtitle: String? = null) {
        val tile = qsTile ?: return
        val telemetry = VpnStateHolder.telemetry.value
        val active = overrideState == Tile.STATE_ACTIVE ||
            telemetry.state == VpnConnectionState.CONNECTED ||
            telemetry.state == VpnConnectionState.CONNECTING

        tile.label = getString(R.string.qs_tile_label)
        tile.state = overrideState ?: if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = subtitle ?: when (telemetry.state) {
                VpnConnectionState.CONNECTED -> telemetry.activeName.ifBlank { getString(R.string.qs_tile_connected) }
                VpnConnectionState.CONNECTING -> getString(R.string.qs_tile_connecting)
                VpnConnectionState.DISCONNECTING -> getString(R.string.qs_tile_disconnecting)
                VpnConnectionState.ERROR -> getString(R.string.qs_tile_error)
                VpnConnectionState.DISCONNECTED -> getString(R.string.qs_tile_disconnected)
            }
        }
        tile.updateTile()
    }

    private fun openMainApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pi = android.app.PendingIntent.getActivity(
                    this,
                    1001,
                    intent,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                )
                startActivityAndCollapse(pi)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        }
    }

    companion object {
        fun requestUpdate(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                runCatching {
                    requestListeningState(
                        context.applicationContext,
                        ComponentName(context.applicationContext, HivaQuickTileService::class.java)
                    )
                }
            }
        }
    }
}
