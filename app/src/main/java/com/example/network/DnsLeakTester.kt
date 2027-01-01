package com.example.network

import com.example.vpn.CoreLogBuffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class LeakTestReport(
    val publicIp: String = "",
    val countryCode: String = "",
    val countryName: String = "",
    val isp: String = "",
    val ipv6Exposed: Boolean = false,
    val ipv6Address: String = "",
    val routedThroughTunnel: Boolean = false,
    val ipCheckPassed: Boolean = false,
    val verdictTitle: String = "",
    val verdictDetail: String = "",
    val errorMessage: String = ""
)

/**
 * Verifies public IPv4/IPv6 exit address over HTTPS.
 * When VPN is connected, all requests are routed strictly through [TunnelHttpClient]
 * (127.0.0.1:10811 loopback mixed inbound) so they reflect the actual tunnel exit.
 *
 * NOTE: This does NOT perform a DNS resolver leak test. Use an external browser test
 * (e.g. https://dnsleaktest.com) so system DNS resolution passes through the tunnel.
 */
object DnsLeakTester {

    const val EXTERNAL_DNS_LEAK_URL = "https://dnsleaktest.com"

    private val directClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    suspend fun runTest(vpnConnected: Boolean): LeakTestReport = withContext(Dispatchers.IO) {
        val activeClient = if (vpnConnected) TunnelHttpClient.client else directClient
        val modeLabel = if (vpnConnected) "tunnel loopback" else "direct device network"
        CoreLogBuffer.info("IPCHECK", "Starting IP/IPv6 check via $modeLabel")
        try {
            val ipInfo = fetchExitInfo(activeClient)
            val ipv6Addr = fetchIpv6IfExposed(activeClient)
            val isIranExit = ipInfo.countryCode.equals("IR", ignoreCase = true)
            val ipv6Exposed = ipv6Addr.isNotBlank()

            val (passed, title, detail) = when {
                vpnConnected && isIranExit -> Triple(
                    false,
                    "هشدار: IP خروجی تونل داخل ایران است",
                    "درخواست از داخل تونل رفت اما IP خروجی (${ipInfo.publicIp}) هنوز ایران گزارش می‌شود."
                )
                vpnConnected && ipv6Exposed -> Triple(
                    false,
                    "IPv6 از داخل تونل فعال است",
                    "IPv4 از ${ipInfo.countryName.ifBlank { ipInfo.countryCode }} خارج می‌شود و IPv6 ($ipv6Addr) هم در دسترس است."
                )
                vpnConnected -> Triple(
                    true,
                    "خروجی تونل تأیید شد (IPv4)",
                    "آدرس خروجی: ${ipInfo.publicIp} · ${ipInfo.countryName.ifBlank { ipInfo.countryCode }} (${ipInfo.isp.ifBlank { "نامشخص" }}). برای تست نشت DNS از مرورگر استفاده کنید."
                )
                ipv6Exposed -> Triple(
                    false,
                    "شبکه‌ی فعلی دستگاه (IPv4 + IPv6)",
                    "IP عمومی بدون تونل: ${ipInfo.publicIp} · IPv6: $ipv6Addr"
                )
                else -> Triple(
                    true,
                    "شبکه‌ی فعلی دستگاه (بدون تونل)",
                    "IP عمومی دستگاه: ${ipInfo.publicIp} (${ipInfo.countryName.ifBlank { ipInfo.countryCode.ifBlank { "نامشخص" } }})"
                )
            }

            if (passed) {
                CoreLogBuffer.ok("IPCHECK", "Exit ${ipInfo.publicIp} [${ipInfo.countryCode.ifBlank { "?" }}] via $modeLabel")
            } else {
                CoreLogBuffer.warn("IPCHECK", title)
            }

            LeakTestReport(
                publicIp = ipInfo.publicIp,
                countryCode = ipInfo.countryCode,
                countryName = ipInfo.countryName,
                isp = ipInfo.isp,
                ipv6Exposed = ipv6Exposed,
                ipv6Address = ipv6Addr,
                routedThroughTunnel = vpnConnected,
                ipCheckPassed = passed,
                verdictTitle = title,
                verdictDetail = detail
            )
        } catch (e: Throwable) {
            val msg = if (vpnConnected) {
                "بررسی از مسیر تونل ناموفق بود: ${e.message?.take(70) ?: "timeout"}"
            } else {
                e.message?.take(90) ?: "خطا در بررسی IP شبکه"
            }
            CoreLogBuffer.error("IPCHECK", msg)
            LeakTestReport(routedThroughTunnel = vpnConnected, errorMessage = msg)
        }
    }

    private data class ExitInfo(
        val publicIp: String,
        val countryCode: String,
        val countryName: String,
        val isp: String
    )

    private fun fetchExitInfo(client: OkHttpClient): ExitInfo {
        runCatching {
            val req = Request.Builder().url("https://ipwho.is/").build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val json = JSONObject(body)
                    val ip = json.optString("ip")
                    if (ip.isNotBlank()) {
                        val conn = json.optJSONObject("connection")
                        return ExitInfo(
                            publicIp = ip,
                            countryCode = json.optString("country_code"),
                            countryName = json.optString("country"),
                            isp = conn?.optString("org").orEmpty().ifBlank { conn?.optString("isp").orEmpty() }
                        )
                    }
                }
            }
        }
        val req = Request.Builder().url("https://api.ipify.org?format=json").build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("پاسخ ناموفق (${resp.code})")
            val ip = JSONObject(resp.body?.string().orEmpty()).optString("ip")
            if (ip.isBlank()) throw IllegalStateException("IP عمومی دریافت نشد")
            return ExitInfo(publicIp = ip, countryCode = "", countryName = "", isp = "")
        }
    }

    private fun fetchIpv6IfExposed(client: OkHttpClient): String {
        return runCatching {
            val shortClient = client.newBuilder()
                .connectTimeout(2500, TimeUnit.MILLISECONDS)
                .readTimeout(2500, TimeUnit.MILLISECONDS)
                .build()
            val req = Request.Builder().url("https://api6.ipify.org?format=json").build()
            shortClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return ""
                val ip = JSONObject(resp.body?.string().orEmpty()).optString("ip")
                if (ip.contains(":")) ip else ""
            }
        }.getOrDefault("")
    }
}
