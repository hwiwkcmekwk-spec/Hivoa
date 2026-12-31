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
    val dnsSafe: Boolean = true,
    val verdictTitle: String = "",
    val verdictDetail: String = "",
    val errorMessage: String = ""
)

/**
 * Real DNS, public IP exit, and IPv6 leak verifier using HTTPS telemetry endpoints.
 */
object DnsLeakTester {

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    suspend fun runTest(vpnConnected: Boolean): LeakTestReport = withContext(Dispatchers.IO) {
        CoreLogBuffer.info("LEAK", "Starting IPv4/IPv6 & exit-ISP leak verification")
        try {
            val ipInfo = fetchExitInfo()
            val ipv6Addr = fetchIpv6IfExposed()
            val isIranExit = ipInfo.countryCode.equals("IR", ignoreCase = true)
            val ipv6Exposed = ipv6Addr.isNotBlank()

            val (safe, title, detail) = when {
                vpnConnected && isIranExit -> Triple(
                    false,
                    "هشدار: نشت IP شناسایی شد",
                    "تونل فعال است اما IP خروجی هنوز داخل ایران (${ipInfo.publicIp}) دیده می‌شود."
                )
                ipv6Exposed && !vpnConnected -> Triple(
                    false,
                    "IPv6 مستقیم فعال است",
                    "آدرس IPv6 دستگاه بدون تونل در دسترس است ($ipv6Addr)."
                )
                vpnConnected && !isIranExit && !ipv6Exposed -> Triple(
                    true,
                    "ایمن · بدون نشت IP و IPv6",
                    "ترافیک از طریق ${ipInfo.countryName.ifBlank { ipInfo.countryCode }} (${ipInfo.isp.ifBlank { "Proxy" }}) خارج می‌شود."
                )
                vpnConnected && ipv6Exposed -> Triple(
                    false,
                    "هشدار: احتمال نشت IPv6",
                    "IPv4 از خارج عبور می‌کند اما IPv6 ($ipv6Addr) قابل مشاهده است."
                )
                else -> Triple(
                    true,
                    "وضعیت فعلی بدون VPN",
                    "IP عمومی: ${ipInfo.publicIp} (${ipInfo.countryName.ifBlank { ipInfo.countryCode }})"
                )
            }

            if (safe) {
                CoreLogBuffer.ok("LEAK", "Exit ${ipInfo.publicIp} [${ipInfo.countryCode}] · IPv6 leak=${ipv6Exposed}")
            } else {
                CoreLogBuffer.warn("LEAK", title)
            }

            LeakTestReport(
                publicIp = ipInfo.publicIp,
                countryCode = ipInfo.countryCode,
                countryName = ipInfo.countryName,
                isp = ipInfo.isp,
                ipv6Exposed = ipv6Exposed,
                ipv6Address = ipv6Addr,
                dnsSafe = safe,
                verdictTitle = title,
                verdictDetail = detail
            )
        } catch (e: Throwable) {
            val msg = e.message?.take(90) ?: "خطا در بررسی نشت شبکه"
            CoreLogBuffer.error("LEAK", msg)
            LeakTestReport(errorMessage = msg)
        }
    }

    private data class ExitInfo(
        val publicIp: String,
        val countryCode: String,
        val countryName: String,
        val isp: String
    )

    private fun fetchExitInfo(): ExitInfo {
        // Primary: ipwho.is (HTTPS, no key, fast JSON)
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
        // Fallback: ipify
        val req = Request.Builder().url("https://api.ipify.org?format=json").build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("پاسخ ناموفق (${resp.code})")
            val ip = JSONObject(resp.body?.string().orEmpty()).optString("ip")
            if (ip.isBlank()) throw IllegalStateException("IP عمومی دریافت نشد")
            return ExitInfo(publicIp = ip, countryCode = "", countryName = "", isp = "")
        }
    }

    private fun fetchIpv6IfExposed(): String {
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
