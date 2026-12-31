package com.example.network

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Collections

/**
 * Helper for LAN / Hotspot Proxy Sharing:
 * Detects the device's real Wi-Fi / Hotspot IPv4 address and renders crisp QR codes via zxing-core.
 */
object LanShareHelper {

    fun findLocalIpv4(): String? {
        return try {
            val interfaces = Collections.list(NetworkInterface.getNetworkInterfaces() ?: return null)
            // Prefer hotspot / Wi-Fi interfaces first
            val sorted = interfaces.sortedByDescending { ni ->
                val n = ni.name.lowercase()
                when {
                    n.startsWith("ap") || n.startsWith("swlan") || n.startsWith("softap") -> 3
                    n.startsWith("wlan") -> 2
                    n.startsWith("eth") || n.startsWith("rndis") -> 1
                    else -> 0
                }
            }
            for (ni in sorted) {
                if (!ni.isUp || ni.isLoopback) continue
                val n = ni.name.lowercase()
                if (n.startsWith("tun") || n.startsWith("ppp") || n.startsWith("rmnet") || n.startsWith("ccmni")) continue
                for (addr in Collections.list(ni.inetAddresses)) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        return addr.hostAddress
                    }
                }
            }
            null
        } catch (_: Throwable) {
            null
        }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 520): Bitmap? {
        return try {
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val width = matrix.width
            val height = matrix.height
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (matrix[x, y]) Color.parseColor("#040914") else Color.WHITE
                }
            }
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, width, 0, 0, width, height)
            }
        } catch (_: Throwable) {
            null
        }
    }
}
