package com.example.vpn

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R

/**
 * Native dark-OLED Android Home Screen Widget for Hiva Config.
 * Displays live VPN state, active server, real-time rates, and a one-tap toggle button.
 */
class HivaVpnWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, buildRemoteViews(context))
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            updateAll(context)
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.example.vpn.WIDGET_REFRESH"

        fun updateAll(context: Context) {
            runCatching {
                val appCtx = context.applicationContext
                val mgr = AppWidgetManager.getInstance(appCtx)
                val component = ComponentName(appCtx, HivaVpnWidgetProvider::class.java)
                val ids = mgr.getAppWidgetIds(component)
                if (ids.isNotEmpty()) {
                    val views = buildRemoteViews(appCtx)
                    ids.forEach { id -> mgr.updateAppWidget(id, views) }
                }
            }
        }

        private fun buildRemoteViews(context: Context): RemoteViews {
            val telemetry = VpnStateHolder.telemetry.value
            val views = RemoteViews(context.packageName, R.layout.widget_hiva_vpn)

            val (dotColor, statusText, btnText) = when (telemetry.state) {
                VpnConnectionState.CONNECTED -> {
                    val countryLabel = telemetry.exitCountryName.ifBlank { telemetry.activeName }.ifBlank { context.getString(R.string.qs_tile_connected) }
                    val flagPrefix = if (telemetry.activeFlag.isNotBlank()) "${telemetry.activeFlag} " else ""
                    Triple(
                        Color.parseColor("#34D399"),
                        "$flagPrefix$countryLabel",
                        context.getString(R.string.widget_action_stop)
                    )
                }
                VpnConnectionState.CONNECTING -> Triple(
                    Color.parseColor("#FBBF24"),
                    context.getString(R.string.qs_tile_connecting),
                    context.getString(R.string.widget_action_stop)
                )
                VpnConnectionState.DISCONNECTING -> Triple(
                    Color.parseColor("#FBBF24"),
                    context.getString(R.string.qs_tile_disconnecting),
                    context.getString(R.string.widget_action_connect)
                )
                VpnConnectionState.ERROR -> Triple(
                    Color.parseColor("#FB7185"),
                    context.getString(R.string.qs_tile_error),
                    context.getString(R.string.widget_action_connect)
                )
                VpnConnectionState.DISCONNECTED -> Triple(
                    Color.parseColor("#64748B"),
                    context.getString(R.string.qs_tile_disconnected),
                    context.getString(R.string.widget_action_connect)
                )
            }

            val rateLine = if (telemetry.state == VpnConnectionState.CONNECTED) {
                "↓ ${VpnStateHolder.formatRate(telemetry.downlinkBytesPerSec)}  ↑ ${VpnStateHolder.formatRate(telemetry.uplinkBytesPerSec)}"
            } else {
                telemetry.activeEngineLabel.ifBlank { "${CoreVersionInfo.displayVersion()} · آماده" }
            }

            views.setTextColor(R.id.widget_status_dot, dotColor)
            views.setTextViewText(R.id.widget_status_text, statusText)
            views.setTextViewText(R.id.widget_rate_text, rateLine)
            views.setTextViewText(R.id.widget_toggle_button, btnText)

            // Tapping the body opens the app
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                401,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPending)

            // Tapping the action pill toggles the last session directly (or opens app if no saved session)
            val togglePending = if (HivaVpnService.hasSavedSession(context) ||
                telemetry.state == VpnConnectionState.CONNECTED ||
                telemetry.state == VpnConnectionState.CONNECTING
            ) {
                val toggleIntent = Intent(context, HivaVpnService::class.java).apply {
                    action = HivaVpnService.ACTION_TOGGLE_LAST
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    PendingIntent.getForegroundService(
                        context,
                        402,
                        toggleIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                } else {
                    PendingIntent.getService(
                        context,
                        402,
                        toggleIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                }
            } else {
                openPending
            }
            views.setOnClickPendingIntent(R.id.widget_toggle_button, togglePending)

            return views
        }
    }
}
