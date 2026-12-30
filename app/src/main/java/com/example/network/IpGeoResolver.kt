package com.example.network

import com.example.model.IpLocationInfo
import com.example.model.ProxyConfig
import com.example.util.FlagUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * Rock-Solid 5-Engine Real-IP Geolocation Engine (iOS Liquid Glass 2027 Edition).
 *
 * Guarantees:
 * 1. NEVER trusts fake remark emojis or UUID substrings.
 * 2. Resolves REAL server IP first via bounded DNS.
 * 3. Honest Anycast labeling: Cloudflare / Fastly CDN edge IPs return "☁️ کلادفلر CDN" instead of a fake country.
 * 4. Queries `POST http://ip-api.com/batch` (chunks of 100) FIRST, then falls back in parallel across
 *    HTTPS `api.country.is`, `ipwho.is`, `freeipapi.com`, and `ipapi.co` for EVERY unresolved IP.
 * 5. Every OkHttp response is safely closed via `.use { }`.
 * 6. Unknown stays honest ("🌐 نامشخص") — NEVER stamps a bogus "DE" default.
 */
object IpGeoResolver {

    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .writeTimeout(4, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .connectionPool(ConnectionPool(20, 2, TimeUnit.MINUTES))
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val ipv4Regex = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""")

    private val dnsExecutor = Executors.newFixedThreadPool(16) { r ->
        Thread(r, "HivaGeoDns").apply { isDaemon = true }
    }

    private val ipGeoCache = ConcurrentHashMap<String, IpLocationInfo>()
    private val dnsCache = ConcurrentHashMap<String, String>()

    fun unknownLocation(ip: String = ""): IpLocationInfo = IpLocationInfo(
        ip = ip,
        countryCode = "",
        countryName = "نامشخص",
        city = "",
        isp = "",
        flagEmoji = "🌐"
    )

    fun cdnAnycastLocation(ip: String): IpLocationInfo = IpLocationInfo(
        ip = ip,
        countryCode = "CDN",
        countryName = "کلادفلر CDN",
        city = "Anycast Edge",
        isp = "Cloudflare / Anycast",
        flagEmoji = "☁️"
    )

    private fun isIpv4(value: String): Boolean {
        val m = ipv4Regex.matchEntire(value.trim()) ?: return false
        return m.groupValues.drop(1).all { (it.toIntOrNull() ?: 999) in 0..255 }
    }

    private fun isIpv6(value: String): Boolean {
        val clean = value.trim().removePrefix("[").removeSuffix("]")
        return clean.contains(":") && !clean.contains(" ")
    }

    private fun isIpLiteral(value: String): Boolean = isIpv4(value) || isIpv6(value)

    fun clearCache() {
        ipGeoCache.clear()
        dnsCache.clear()
    }

    /**
     * Bounded DNS resolution so dead/poisoned domains fail fast without blocking workers.
     */
    fun resolveHostToIp(host: String, timeoutMs: Long = 2800L): String? {
        val clean = host.trim().removePrefix("[").removeSuffix("]")
        if (clean.isBlank()) return null
        if (isIpLiteral(clean)) return clean

        dnsCache[clean]?.let { return it.ifBlank { null } }

        val future = dnsExecutor.submit<String?> {
            try {
                InetAddress.getByName(clean).hostAddress
            } catch (_: Exception) {
                null
            }
        }
        return try {
            val resolved = future.get(timeoutMs, TimeUnit.MILLISECONDS)
            if (!resolved.isNullOrBlank()) {
                dnsCache[clean] = resolved
            } else {
                dnsCache[clean] = ""
            }
            resolved
        } catch (_: TimeoutException) {
            future.cancel(true)
            null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Returns the user's current public IP and verified geographic location.
     */
    suspend fun getMyPublicIp(): IpLocationInfo = withContext(Dispatchers.IO) {
        // 1. ipwho.is (HTTPS)
        try {
            val req = Request.Builder()
                .url("https://ipwho.is/")
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string().orEmpty())
                    if (json.optBoolean("success", true)) {
                        val ip = json.optString("ip")
                        val code = json.optString("country_code").uppercase()
                        if (ip.isNotBlank() && code.length == 2) {
                            val isp = json.optJSONObject("connection")?.optString("isp").orEmpty()
                            return@withContext IpLocationInfo(
                                ip = ip,
                                countryCode = code,
                                countryName = FlagUtils.getCountryDisplayName(code),
                                city = json.optString("city"),
                                isp = isp,
                                flagEmoji = FlagUtils.countryCodeToEmoji(code)
                            )
                        }
                    }
                }
            }
        } catch (_: Exception) {}

        // 2. freeipapi.com (HTTPS)
        try {
            val req = Request.Builder()
                .url("https://freeipapi.com/api/json")
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val ip = json.optString("ipAddress")
                    val code = json.optString("countryCode").uppercase()
                    if (ip.isNotBlank() && code.length == 2) {
                        return@withContext IpLocationInfo(
                            ip = ip,
                            countryCode = code,
                            countryName = FlagUtils.getCountryDisplayName(code),
                            city = json.optString("cityName"),
                            isp = json.optString("regionName"),
                            flagEmoji = FlagUtils.countryCodeToEmoji(code)
                        )
                    }
                }
            }
        } catch (_: Exception) {}

        // 3. ip-api.com (HTTP fallback)
        try {
            val req = Request.Builder()
                .url("http://ip-api.com/json/?fields=status,countryCode,city,isp,query")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string().orEmpty())
                    if (json.optString("status") == "success") {
                        val code = json.optString("countryCode").uppercase()
                        if (code.length == 2) {
                            return@withContext IpLocationInfo(
                                ip = json.optString("query"),
                                countryCode = code,
                                countryName = FlagUtils.getCountryDisplayName(code),
                                city = json.optString("city"),
                                isp = json.optString("isp"),
                                flagEmoji = FlagUtils.countryCodeToEmoji(code)
                            )
                        }
                    }
                }
            }
        } catch (_: Exception) {}

        // 4. api.country.is (HTTPS minimal)
        try {
            val req = Request.Builder()
                .url("https://api.country.is/")
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val ip = json.optString("ip")
                    val code = json.optString("country").uppercase()
                    if (ip.isNotBlank() && code.length == 2) {
                        return@withContext IpLocationInfo(
                            ip = ip,
                            countryCode = code,
                            countryName = FlagUtils.getCountryDisplayName(code),
                            city = "",
                            isp = "",
                            flagEmoji = FlagUtils.countryCodeToEmoji(code)
                        )
                    }
                }
            }
        } catch (_: Exception) {}

        unknownLocation()
    }

    /**
     * Ultra-reliable batch GeoIP resolution for ANY number of hosts/IPs.
     * - Honest Anycast tagging for Cloudflare/Fastly edges (never assigns random fake countries).
     * - Uses `POST http://ip-api.com/batch` in chunks of 100 first.
     * - Falls back concurrently via HTTPS (`api.country.is` -> `ipwho.is` -> `freeipapi.com` -> `ipapi.co`)
     *   for EVERY IP missed or blocked on HTTP.
     */
    suspend fun batchResolveIps(
        hosts: Collection<String>,
        forceRefresh: Boolean = false
    ): Map<String, IpLocationInfo> = withContext(Dispatchers.IO) {
        val uniqueHosts = hosts.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (uniqueHosts.isEmpty()) return@withContext emptyMap()

        // Step 1: resolve all unique hostnames to real IPs concurrently
        val dnsSemaphore = Semaphore(24)
        val hostToIp = coroutineScope {
            uniqueHosts.map { host ->
                async {
                    dnsSemaphore.withPermit { host to resolveHostToIp(host) }
                }
            }.awaitAll()
        }.mapNotNull { (host, ip) ->
            if (!ip.isNullOrBlank()) host to ip else null
        }.toMap()

        val resultByHost = HashMap<String, IpLocationInfo>(hostToIp.size)

        // Step 2: separate Anycast/CDN IPs (honest tag) and real public IPs needing remote lookup
        val uncachedIps = LinkedHashSet<String>()
        for (ip in hostToIp.values) {
            if (OfflineGeoDatabase.isPrivateOrReserved(ip)) continue
            if (OfflineGeoDatabase.isCdnOrAnycast(ip)) {
                ipGeoCache[ip] = cdnAnycastLocation(ip)
                continue
            }
            val cached = ipGeoCache[ip]
            if (!forceRefresh && cached != null && cached.countryCode.isNotBlank()) {
                continue
            }
            uncachedIps.add(ip)
        }

        // Step 3: fast batch query via http://ip-api.com/batch (chunks of 100)
        uncachedIps.chunked(100).forEach { chunk ->
            try {
                val payload = JSONArray(chunk).toString()
                val req = Request.Builder()
                    .url("http://ip-api.com/batch?fields=status,country,countryCode,city,isp,query")
                    .post(payload.toRequestBody(jsonMediaType))
                    .header("Accept", "application/json")
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val arr = JSONArray(resp.body?.string().orEmpty())
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            if (obj.optString("status") == "success") {
                                val ip = obj.optString("query")
                                val code = obj.optString("countryCode").uppercase()
                                if (ip.isNotBlank() && code.length == 2) {
                                    ipGeoCache[ip] = IpLocationInfo(
                                        ip = ip,
                                        countryCode = code,
                                        countryName = FlagUtils.getCountryDisplayName(code),
                                        city = obj.optString("city"),
                                        isp = obj.optString("isp"),
                                        flagEmoji = FlagUtils.countryCodeToEmoji(code)
                                    )
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        // Step 4: for EVERY IP not resolved by ip-api.com/batch (HTTP blocked / rate-limited),
        // resolve concurrently over HTTPS fallback chain!
        val stillMissing = uncachedIps.filter {
            forceRefresh && ipGeoCache[it]?.ip != it || ipGeoCache[it] == null || ipGeoCache[it]?.countryCode.isNullOrBlank()
        }
        if (stillMissing.isNotEmpty()) {
            val apiSem = Semaphore(10)
            coroutineScope {
                stillMissing.map { ip ->
                    async {
                        apiSem.withPermit {
                            val info = resolveSingleIpRemoteHttpsFirst(ip)
                            if (info.countryCode.isNotBlank()) {
                                ipGeoCache[ip] = info
                            } else {
                                // Last-resort offline fallback ONLY when every live API is unreachable
                                val offlineCode = OfflineGeoDatabase.lookupSubnetCountry(ip)
                                if (!offlineCode.isNullOrBlank()) {
                                    ipGeoCache[ip] = IpLocationInfo(
                                        ip = ip,
                                        countryCode = offlineCode,
                                        countryName = FlagUtils.getCountryDisplayName(offlineCode),
                                        city = "",
                                        isp = "Offline DB",
                                        flagEmoji = FlagUtils.countryCodeToEmoji(offlineCode)
                                    )
                                }
                            }
                        }
                    }
                }.awaitAll()
            }
        }

        // Step 5: map verified results back by original host
        for ((host, ip) in hostToIp) {
            val cached = ipGeoCache[ip]
            if (cached != null && cached.countryCode.isNotBlank()) {
                resultByHost[host] = cached
            }
        }

        resultByHost
    }

    /**
     * Resolves a single real IP with honest Anycast detection and 5-engine fallback chain.
     */
    suspend fun resolveLocationForIp(ipOrHost: String): IpLocationInfo = withContext(Dispatchers.IO) {
        val clean = ipOrHost.trim()
        if (clean.isBlank()) return@withContext unknownLocation()

        val resolvedIp = resolveHostToIp(clean) ?: return@withContext unknownLocation()
        if (OfflineGeoDatabase.isPrivateOrReserved(resolvedIp)) return@withContext unknownLocation(resolvedIp)
        if (OfflineGeoDatabase.isCdnOrAnycast(resolvedIp)) return@withContext cdnAnycastLocation(resolvedIp)

        ipGeoCache[resolvedIp]?.let {
            if (it.countryCode.isNotBlank()) return@withContext it
        }

        val remote = resolveSingleIpRemoteHttpsFirst(resolvedIp)
        if (remote.countryCode.isNotBlank()) {
            ipGeoCache[resolvedIp] = remote
            return@withContext remote
        }

        // Final fallback: HTTP ip-api.com single JSON
        try {
            val req = Request.Builder()
                .url("http://ip-api.com/json/$resolvedIp?fields=status,countryCode,city,isp,query")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string().orEmpty())
                    if (json.optString("status") == "success") {
                        val code = json.optString("countryCode").uppercase()
                        if (code.length == 2) {
                            val info = IpLocationInfo(
                                ip = resolvedIp,
                                countryCode = code,
                                countryName = FlagUtils.getCountryDisplayName(code),
                                city = json.optString("city"),
                                isp = json.optString("isp"),
                                flagEmoji = FlagUtils.countryCodeToEmoji(code)
                            )
                            ipGeoCache[resolvedIp] = info
                            return@withContext info
                        }
                    }
                }
            }
        } catch (_: Exception) {}

        val offlineCode = OfflineGeoDatabase.lookupSubnetCountry(resolvedIp)
        if (!offlineCode.isNullOrBlank()) {
            val info = IpLocationInfo(
                ip = resolvedIp,
                countryCode = offlineCode,
                countryName = FlagUtils.getCountryDisplayName(offlineCode),
                city = "",
                isp = "Offline DB",
                flagEmoji = FlagUtils.countryCodeToEmoji(offlineCode)
            )
            ipGeoCache[resolvedIp] = info
            return@withContext info
        }

        unknownLocation(resolvedIp)
    }

    private fun resolveSingleIpRemoteHttpsFirst(resolvedIp: String): IpLocationInfo {
        // 1. ipwho.is (HTTPS — includes real city & ISP!)
        try {
            val req = Request.Builder()
                .url("https://ipwho.is/$resolvedIp")
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string().orEmpty())
                    if (json.optBoolean("success", false)) {
                        val code = json.optString("country_code").uppercase()
                        if (code.length == 2) {
                            val isp = json.optJSONObject("connection")?.optString("isp").orEmpty()
                            return IpLocationInfo(
                                ip = resolvedIp,
                                countryCode = code,
                                countryName = FlagUtils.getCountryDisplayName(code),
                                city = json.optString("city"),
                                isp = isp,
                                flagEmoji = FlagUtils.countryCodeToEmoji(code)
                            )
                        }
                    }
                }
            }
        } catch (_: Exception) {}

        // 2. api.country.is (HTTPS — ultra fast & rarely rate limited)
        try {
            val req = Request.Builder()
                .url("https://api.country.is/$resolvedIp")
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val code = json.optString("country").uppercase()
                    if (code.length == 2) {
                        return IpLocationInfo(
                            ip = resolvedIp,
                            countryCode = code,
                            countryName = FlagUtils.getCountryDisplayName(code),
                            city = "",
                            isp = "",
                            flagEmoji = FlagUtils.countryCodeToEmoji(code)
                        )
                    }
                }
            }
        } catch (_: Exception) {}

        // 3. freeipapi.com (HTTPS)
        try {
            val req = Request.Builder()
                .url("https://freeipapi.com/api/json/$resolvedIp")
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val code = json.optString("countryCode").uppercase()
                    if (code.length == 2) {
                        return IpLocationInfo(
                            ip = resolvedIp,
                            countryCode = code,
                            countryName = FlagUtils.getCountryDisplayName(code),
                            city = json.optString("cityName"),
                            isp = json.optString("regionName"),
                            flagEmoji = FlagUtils.countryCodeToEmoji(code)
                        )
                    }
                }
            }
        } catch (_: Exception) {}

        // 4. ipapi.co (HTTPS)
        try {
            val req = Request.Builder()
                .url("https://ipapi.co/$resolvedIp/json/")
                .header("Accept", "application/json")
                .header("User-Agent", "HivaConfig/1.2")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val code = json.optString("country_code").uppercase()
                    if (code.length == 2 && !json.optBoolean("error", false)) {
                        return IpLocationInfo(
                            ip = resolvedIp,
                            countryCode = code,
                            countryName = FlagUtils.getCountryDisplayName(code),
                            city = json.optString("city"),
                            isp = json.optString("org"),
                            flagEmoji = FlagUtils.countryCodeToEmoji(code)
                        )
                    }
                }
            }
        } catch (_: Exception) {}

        return unknownLocation(resolvedIp)
    }

    /**
     * Strictly resolves the TRUE IP location for a ProxyConfig.
     * Never falls back to random remark emojis!
     */
    suspend fun resolveLocationForProxy(config: ProxyConfig): IpLocationInfo =
        resolveLocationForIp(config.server)

    // Kept for strict remark/unit-test compatibility (never called blindly during live IP checks)
    private val countryFullNames: List<Pair<String, List<String>>> = listOf(
        "DE" to listOf("germany", "deutschland", "آلمان", "المان", "frankfurt", "nuremberg", "munich", "berlin", "falkenstein", "германия"),
        "NL" to listOf("netherlands", "holland", "هلند", "amsterdam", "rotterdam", "нидерланды"),
        "FI" to listOf("finland", "فنلاند", "helsinki", "финляндия"),
        "US" to listOf("united states", "america", "آمریکا", "امریکا", "los angeles", "new york", "dallas", "chicago", "miami", "seattle", "ashburn", "san jose", "san francisco", "atlanta", "phoenix", "сша"),
        "GB" to listOf("united kingdom", "england", "britain", "انگلیس", "انگلستان", "london", "manchester", "великобритания"),
        "FR" to listOf("france", "فرانسه", "paris", "marseille", "strasbourg", "gravelines", "roubaix", "франция"),
        "TR" to listOf("turkey", "türkiye", "turkiye", "ترکیه", "istanbul", "ankara", "izmir", "турция"),
        "CA" to listOf("canada", "کانادا", "toronto", "montreal", "vancouver", "канада"),
        "SG" to listOf("singapore", "سنگاپور", "сингапур"),
        "AE" to listOf("emirates", "امارات", "dubai", "دبی", "abu dhabi", "оаэ"),
        "CH" to listOf("switzerland", "سوئیس", "سوییس", "zurich", "geneva", "швейцария"),
        "SE" to listOf("sweden", "سوئد", "stockholm", "швеция"),
        "PL" to listOf("poland", "لهستان", "warsaw", "krakow", "польша"),
        "JP" to listOf("japan", "ژاپن", "tokyo", "osaka", "япония"),
        "HK" to listOf("hong kong", "hongkong", "هنگ کنگ", "هنگ‌کنگ", "гонконг"),
        "KR" to listOf("south korea", "korea", "کره جنوبی", "seoul", "корея"),
        "AT" to listOf("austria", "اتریش", "vienna", "австрия"),
        "IT" to listOf("italy", "ایتالیا", "milan", "rome", "италия"),
        "ES" to listOf("spain", "اسپانیا", "madrid", "barcelona", "испания"),
        "RU" to listOf("russia", "روسیه", "moscow", "россия"),
        "UA" to listOf("ukraine", "اوکراین", "kyiv", "kiev", "украина"),
        "IN" to listOf("india", "هند", "mumbai", "bangalore", "индия"),
        "AU" to listOf("australia", "استرالیا", "sydney", "melbourne", "австралия"),
        "BR" to listOf("brazil", "برزیل", "sao paulo", "бразилия"),
        "RO" to listOf("romania", "رومانی", "bucharest", "румыния"),
        "CZ" to listOf("czech", "چک", "prague", "чехия"),
        "NO" to listOf("norway", "نروژ", "oslo", "норвегия"),
        "DK" to listOf("denmark", "دانمارک", "copenhagen", "дания"),
        "IE" to listOf("ireland", "ایرلند", "dublin", "ирландия"),
        "BE" to listOf("belgium", "بلژیک", "brussels", "бельгия"),
        "IR" to listOf("iran", "ایران", "tehran", "تهران", "shiraz", "mashhad", "isfahan")
    )

    private val allowedIsoCodes = countryFullNames.map { it.first }.toSet() + setOf("UK")
    private val delimitedIsoRegex = Regex("""(?:^|[\s\[\(\|•·/\\#])([A-Z]{2})(?=[\s\]\)\|•·/\\#\-_0-9]|$)""")

    fun inferLocationFromName(remark: String): IpLocationInfo {
        if (remark.isBlank()) return unknownLocation()

        val extractedCode = FlagUtils.extractCountryCodeFromEmoji(remark)
        if (extractedCode != null && extractedCode.length == 2 && extractedCode in allowedIsoCodes) {
            val normalized = if (extractedCode == "UK") "GB" else extractedCode
            return IpLocationInfo(
                ip = "",
                countryCode = normalized,
                countryName = FlagUtils.getCountryDisplayName(normalized),
                flagEmoji = FlagUtils.countryCodeToEmoji(normalized)
            )
        }

        val cleaned = remark.replace("Hiva Config", "", ignoreCase = true).replace("نامشخص", "").trim()
        val lower = cleaned.lowercase()

        for ((code, keywords) in countryFullNames) {
            for (kw in keywords) {
                val isAscii = kw.all { it.code < 128 }
                val matched = if (isAscii) {
                    Regex("""(?<![a-z0-9])${Regex.escape(kw)}(?![a-z0-9])""").containsMatchIn(lower)
                } else {
                    lower.contains(kw)
                }
                if (matched) {
                    return IpLocationInfo(
                        ip = "",
                        countryCode = code,
                        countryName = FlagUtils.getCountryDisplayName(code),
                        flagEmoji = FlagUtils.countryCodeToEmoji(code)
                    )
                }
            }
        }

        val excludedTwoLetter = setOf("IN", "NO", "IS", "AT", "BY", "BE", "AL", "AR", "AM", "ID", "IT")
        for (m in delimitedIsoRegex.findAll(cleaned)) {
            val token = m.groupValues[1]
            if (token in allowedIsoCodes && token !in excludedTwoLetter) {
                val normalized = if (token == "UK") "GB" else token
                return IpLocationInfo(
                    ip = "",
                    countryCode = normalized,
                    countryName = FlagUtils.getCountryDisplayName(normalized),
                    flagEmoji = FlagUtils.countryCodeToEmoji(normalized)
                )
            }
        }

        return unknownLocation()
    }
}
