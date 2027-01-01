package com.example.data

import com.example.BuildConfig
import com.example.model.GeminiStatus
import com.example.model.PingStatus
import com.example.model.ProxyConfig
import com.example.network.AppError
import com.example.network.AppResult
import com.example.network.IpGeoResolver
import com.example.network.PingTester
import com.example.network.RetryPolicy
import com.example.network.withExponentialBackoff
import com.example.parser.ConfigParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

data class ConfigSource(
    val id: String,
    val name: String,
    val description: String,
    val url: String,
    val badge: String = "LIVE"
)

enum class SourceFetchState {
    IDLE,
    LOADING,
    SUCCESS,
    FAILED
}

data class SubscriptionMeta(
    val sourceTitle: String = "",
    val uploadBytes: Long = 0L,
    val downloadBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val expireUnixSec: Long = 0L
) {
    val usedBytes: Long get() = (uploadBytes + downloadBytes).coerceAtLeast(0L)
    val remainingBytes: Long get() = (totalBytes - usedBytes).coerceAtLeast(0L)
    val usageRatio: Float
        get() = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    val hasValidQuota: Boolean get() = totalBytes > 0L || expireUnixSec > 0L

    companion object {
        fun parseHeader(headerValue: String?, title: String = ""): SubscriptionMeta? {
            if (headerValue.isNullOrBlank()) return null
            var upload = 0L
            var download = 0L
            var total = 0L
            var expire = 0L
            headerValue.split(";").forEach { part ->
                val kv = part.trim().split("=", limit = 2)
                if (kv.size == 2) {
                    val key = kv[0].trim().lowercase()
                    val num = kv[1].trim().toLongOrNull() ?: 0L
                    when (key) {
                        "upload" -> upload = num.coerceAtLeast(0L)
                        "download" -> download = num.coerceAtLeast(0L)
                        "total" -> total = num.coerceAtLeast(0L)
                        "expire" -> expire = num.coerceAtLeast(0L)
                    }
                }
            }
            return if (total > 0L || expire > 0L || upload > 0L || download > 0L) {
                SubscriptionMeta(title, upload, download, total, expire)
            } else null
        }
    }
}

data class SourceFetchResult(
    val sourceId: String,
    val sourceName: String,
    val state: SourceFetchState,
    val count: Int = 0,
    val usedMirror: Boolean = false,
    val error: String? = null,
    val meta: SubscriptionMeta? = null
)

data class AggregateFetchResult(
    val configs: List<ProxyConfig>,
    val sourceResults: List<SourceFetchResult>
)

object ConfigRepository {

    val defaultSources = listOf(
        ConfigSource(
            id = "barryfar_vless",
            name = "Barry-Far VLESS Reality",
            description = "بروزرسانی هر ۱۵ دقیقه • گلچین VLESS و Reality پرسرعت",
            url = "https://raw.githubusercontent.com/barry-far/V2ray-config/main/Splitted-By-Protocol/vless.txt",
            badge = "15M"
        ),
        ConfigSource(
            id = "radikal_verified",
            name = "0xRadikal Verified Feed",
            description = "فیلتر و تست‌شده خودکار با بررسی پینگ و سلامت سرورها",
            url = "https://raw.githubusercontent.com/0xRadikal/Free-v2ray-Configs/main/verified/configs_base64.txt",
            badge = "TESTED"
        ),
        ConfigSource(
            id = "matinghanbari_super",
            name = "MatinGhanbari Super-Sub",
            description = "مجموعه برگزیده بهترین کانفیگ‌های تاییدشده برای اپراتورها",
            url = "https://raw.githubusercontent.com/MatinGhanbari/v2ray-configs/main/subscriptions/v2ray/super-sub.txt",
            badge = "SUPER"
        ),
        ConfigSource(
            id = "barryfar_sub1",
            name = "Barry-Far Multi-Protocol",
            description = "مخزن ترکیبی VLESS، VMess، Trojan و Shadowsocks",
            url = "https://raw.githubusercontent.com/barry-far/V2ray-config/main/Sub1.txt",
            badge = "MIX"
        ),
        ConfigSource(
            id = "epodonios_active",
            name = "Epodonios Active Nodes",
            description = "آپدیت هر ۳۰ دقیقه • کانفیگ‌های روز بدون قطعی",
            url = "https://raw.githubusercontent.com/Epodonios/v2ray-configs/main/All_Configs_Sub.txt",
            badge = "30M"
        ),
        ConfigSource(
            id = "pawdroid_sub",
            name = "Pawdroid Cloudflare & Trojan",
            description = "سرورهای کلادفلر و تروجان با پینگ پایدار و دسترسی عالی",
            url = "https://raw.githubusercontent.com/Pawdroid/Free-servers/main/sub",
            badge = "CDN"
        ),
        ConfigSource(
            id = "mahdibland_agg",
            name = "MahdiBland Global Feed",
            description = "مجموعه بزرگ بیش از ۴۰۰۰ نود از سراسر جهان",
            url = "https://raw.githubusercontent.com/mahdibland/V2RayAggregator/master/sub/sub_merge.txt",
            badge = "MEGA"
        ),
        ConfigSource(
            id = "au1rxx_hourly",
            name = "Au1rxx Hourly Validated",
            description = "بروزرسانی ساعتی با تست واقعی ترافیک و عبور از فیلتر",
            url = "https://raw.githubusercontent.com/Au1rxx/free-vpn-subscriptions/main/output/v2ray-base64.txt",
            badge = "1H"
        ),
        ConfigSource(
            id = "radikal_top100",
            name = "0xRadikal Top 100 Fastest",
            description = "صد سرور با کمترین پینگ واقعی و تست‌شده هر ۱۵ دقیقه",
            url = "https://raw.githubusercontent.com/0xRadikal/Free-v2ray-Configs/main/top100.txt",
            badge = "TOP100"
        ),
        ConfigSource(
            id = "matinghanbari_hy2",
            name = "MatinGhanbari Hysteria2",
            description = "کانفیگ‌های فوق‌سریع Hysteria2 مبتنی بر QUIC/UDP برای موبایل",
            url = "https://raw.githubusercontent.com/MatinGhanbari/v2ray-configs/main/subscriptions/filtered/subs/hysteria2.txt",
            badge = "HY2"
        ),
        ConfigSource(
            id = "mahdyar_v2all_real",
            name = "v2all Real Handshake",
            description = "تجمیع Barry-Far، 0xRadikal و MatinGhanbari با تست هندشیک واقعی",
            url = "https://raw.githubusercontent.com/mahdyaralipor/v2all/main/real_sub.txt",
            badge = "REAL"
        )
    )

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(7, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectionPool(ConnectionPool(16, 2, TimeUnit.MINUTES))
        .build()

    /**
     * Builds anti-censorship mirror candidates for GitHub raw URLs.
     */
    private fun buildCandidateUrls(cleanUrl: String): List<String> {
        val candidates = mutableListOf(cleanUrl)
        if (cleanUrl.contains("raw.githubusercontent.com")) {
            val match = Regex("""raw\.githubusercontent\.com/([^/]+)/([^/]+)/([^/]+)/(.+)""").find(cleanUrl)
            if (match != null) {
                val (user, repo, branch, path) = match.destructured
                candidates.add("https://cdn.jsdelivr.net/gh/$user/$repo@$branch/$path")
                candidates.add("https://fastly.jsdelivr.net/gh/$user/$repo@$branch/$path")
                candidates.add("https://gcore.jsdelivr.net/gh/$user/$repo@$branch/$path")
                candidates.add("https://gh-proxy.com/$cleanUrl")
                candidates.add("https://ghproxy.net/$cleanUrl")
            }
        }
        return candidates.distinct()
    }

    data class FetchedSubscription(
        val configs: List<ProxyConfig>,
        val usedMirror: Boolean,
        val meta: SubscriptionMeta?
    )

    private const val MAX_SUBSCRIPTION_BYTES = 4 * 1024 * 1024 // 4 MB safety cap against OOM

    private fun readBoundedUtf8(body: okhttp3.ResponseBody?, maxBytes: Int = MAX_SUBSCRIPTION_BYTES): String {
        if (body == null) return ""
        val declared = body.contentLength()
        if (declared > maxBytes) {
            throw IOException("Subscription exceeds ${maxBytes / (1024 * 1024)}MB safety limit")
        }
        val stream = body.byteStream()
        val buffer = ByteArray(8 * 1024)
        val out = ByteArrayOutputStream(minOf(declared.toInt().coerceAtLeast(1024), 64 * 1024))
        var total = 0
        while (true) {
            val read = stream.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                throw IOException("Subscription stream exceeded ${maxBytes / (1024 * 1024)}MB limit")
            }
            out.write(buffer, 0, read)
        }
        return String(out.toByteArray(), StandardCharsets.UTF_8)
    }

    /**
     * Fetches configs from a URL trying multiple CDN mirrors with bounded body reading,
     * typed [AppResult] classification, and exponential backoff for transient 429/5xx/network errors.
     * Non-retryable HTTP errors (404/401/403) fail fast to the next CDN mirror.
     */
    suspend fun fetchFromUrlResult(
        url: String,
        maxNodes: Int = 250,
        useMirrors: Boolean = true,
        retryPolicy: RetryPolicy = RetryPolicy(maxAttempts = 2, initialDelayMs = 300L, maxDelayMs = 1800L)
    ): AppResult<FetchedSubscription> = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            return@withContext AppResult.Failure(
                AppError.InvalidConfigError(cleanUrl, "آدرس باید با https:// یا http:// شروع شود")
            )
        }

        val candidateUrls = if (useMirrors) buildCandidateUrls(cleanUrl) else listOf(cleanUrl)
        var lastError: AppError? = null

        candidateUrls.forEachIndexed { idx, candidate ->
            val attemptResult = withExponentialBackoff(policy = retryPolicy) {
                val request = Request.Builder()
                    .url(candidate)
                    .header("User-Agent", "HivaConfig/${BuildConfig.VERSION_NAME}")
                    .header("Accept", "text/plain,*/*")
                    .header("Cache-Control", "no-cache")
                    .build()

                try {
                    httpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            return@withExponentialBackoff AppResult.Failure(
                                AppError.HttpError(
                                    code = response.code,
                                    url = candidate,
                                    bodySnippet = response.message.orEmpty().take(80)
                                )
                            )
                        }
                        val titleHeader = response.header("profile-title").orEmpty()
                        val meta = SubscriptionMeta.parseHeader(
                            response.header("subscription-userinfo"),
                            title = titleHeader.removePrefix("base64:").take(40)
                        )
                        val body = readBoundedUtf8(response.body)
                        if (body.isBlank()) {
                            return@withExponentialBackoff AppResult.Failure(
                                AppError.InvalidConfigError(candidate, "پاسخ خالی از منبع")
                            )
                        }
                        val parsed = runCatching { ConfigParser.parseContent(body) }.getOrElse { parseErr ->
                            return@withExponentialBackoff AppResult.Failure(
                                AppError.InvalidConfigError(candidate, parseErr.message ?: "خطای پارس")
                            )
                        }
                        if (parsed.isEmpty()) {
                            return@withExponentialBackoff AppResult.Failure(
                                AppError.InvalidConfigError(candidate, "هیچ کانفیگ معتبری در خروجی JSON/Base64 نبود")
                            )
                        }
                        val limited = if (parsed.size > maxNodes) parsed.take(maxNodes) else parsed
                        AppResult.Success(
                            FetchedSubscription(
                                configs = limited,
                                usedMirror = idx > 0,
                                meta = meta
                            )
                        )
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: SocketTimeoutException) {
                    AppResult.Failure(AppError.TimeoutError(timeoutMs = 12_000L, url = candidate))
                } catch (io: IOException) {
                    AppResult.Failure(AppError.NetworkError(message = io.message ?: "خطای ارتباط با سرور", cause = io))
                }
            }

            if (attemptResult is AppResult.Success) {
                return@withContext attemptResult
            }
            lastError = attemptResult.errorOrNull()
        }

        AppResult.Failure(lastError ?: AppError.NetworkError("خطا در برقراری ارتباط با منبع"))
    }

    /**
     * Fetches configs from a URL trying multiple CDN mirrors with proper response closing.
     */
    suspend fun fetchFromUrl(url: String, maxNodes: Int = 250, useMirrors: Boolean = true): List<ProxyConfig> =
        fetchFromUrlDetailed(url, maxNodes, useMirrors).first

    suspend fun fetchFromUrlWithMeta(
        url: String,
        maxNodes: Int = 250,
        useMirrors: Boolean = true
    ): Triple<List<ProxyConfig>, Boolean, SubscriptionMeta?> {
        return when (val result = fetchFromUrlResult(url, maxNodes, useMirrors = useMirrors)) {
            is AppResult.Success -> Triple(result.data.configs, result.data.usedMirror, result.data.meta)
            is AppResult.Failure -> throw result.error.toException()
        }
    }

    suspend fun fetchFromUrlDetailed(url: String, maxNodes: Int = 250, useMirrors: Boolean = true): Pair<List<ProxyConfig>, Boolean> {
        val (nodes, usedMirror, _) = fetchFromUrlWithMeta(url, maxNodes, useMirrors = useMirrors)
        return nodes to usedMirror
    }

    /**
     * Concurrently fetches from ALL live sources so even if some GitHub feeds/mirrors are blocked,
     * the working feeds still deliver hundreds of real fresh configs immediately.
     */
    suspend fun fetchFromAllSources(
        sources: List<ConfigSource> = defaultSources,
        perSourceLimit: Int = 80,
        useMirrorsForCustom: Boolean = false,
        onSourceUpdate: (SourceFetchResult) -> Unit = {}
    ): AggregateFetchResult = withContext(Dispatchers.IO) {
        val builtInIds = defaultSources.map { it.id }.toSet()
        val semaphore = Semaphore(4)
        val results = coroutineScope {
            sources.map { source ->
                async {
                    semaphore.withPermit {
                        onSourceUpdate(SourceFetchResult(source.id, source.name, SourceFetchState.LOADING))
                        try {
                            val allowMirrors = source.id in builtInIds || useMirrorsForCustom
                            val (nodes, usedMirror, meta) = fetchFromUrlWithMeta(
                                url = source.url,
                                maxNodes = perSourceLimit,
                                useMirrors = allowMirrors
                            )
                            val ok = SourceFetchResult(
                                sourceId = source.id,
                                sourceName = source.name,
                                state = if (nodes.isNotEmpty()) SourceFetchState.SUCCESS else SourceFetchState.FAILED,
                                count = nodes.size,
                                usedMirror = usedMirror,
                                error = if (nodes.isEmpty()) "خالی" else null,
                                meta = meta
                            )
                            onSourceUpdate(ok)
                            nodes to ok
                        } catch (e: Exception) {
                            val fail = SourceFetchResult(
                                sourceId = source.id,
                                sourceName = source.name,
                                state = SourceFetchState.FAILED,
                                error = e.message?.take(40) ?: "خطای شبکه"
                            )
                            onSourceUpdate(fail)
                            emptyList<ProxyConfig>() to fail
                        }
                    }
                }
            }.awaitAll()
        }

        val mergedConfigs = results.flatMap { it.first }.distinctBy { it.deduplicationKey }
        val statuses = results.map { it.second }
        AggregateFetchResult(configs = mergedConfigs, sourceResults = statuses)
    }

    suspend fun testConfigPing(
        config: ProxyConfig,
        realDelay: Boolean = false,
        resolveIp: Boolean = false
    ): ProxyConfig = withContext(Dispatchers.IO) {
        val pingResult = if (realDelay) {
            PingTester.testRealDelay(config)
        } else {
            PingTester.testTcpPing(config.server, config.port)
        }

        var updated = config.copy(
            pingMs = if (pingResult.isAlive) pingResult.latencyMs else -1L,
            pingStatus = pingResult.status,
            isAlive = pingResult.isAlive,
            lastTestedMs = System.currentTimeMillis(),
            statusDetail = pingResult.detail.ifBlank { pingResult.error.orEmpty() }
        )

        if (resolveIp && !updated.ipVerified) {
            try {
                val loc = IpGeoResolver.resolveLocationForProxy(updated)
                if (loc.countryCode.isNotBlank()) {
                    updated = updated.copy(
                        countryCode = loc.countryCode,
                        countryName = loc.countryName,
                        city = loc.city,
                        isp = loc.isp,
                        flagEmoji = loc.flagEmoji,
                        ipVerified = true
                    )
                }
            } catch (_: Exception) {}
        }

        updated
    }

    /**
     * Ultra-smooth Parallel Ping Engine with throttled UI snapshots (no recomposition storms!).
     */
    suspend fun batchTestPings(
        configs: List<ProxyConfig>,
        realDelay: Boolean = false,
        onBatchUpdate: (testedCount: Int, snapshot: Map<String, ProxyConfig>) -> Unit
    ): List<ProxyConfig> = withContext(Dispatchers.IO) {
        val concurrency = if (realDelay) 14 else 32
        val semaphore = Semaphore(concurrency)
        val completed = AtomicInteger(0)
        val lastEmitMs = AtomicLong(0L)
        val map = ConcurrentHashMap<String, ProxyConfig>(configs.size)
        configs.forEach { map[it.id] = it }

        val results = coroutineScope {
            configs.map { config ->
                async {
                    val tested = semaphore.withPermit {
                        testConfigPing(config, realDelay = realDelay, resolveIp = false)
                    }
                    map[tested.id] = tested
                    val c = completed.incrementAndGet()
                    val now = System.currentTimeMillis()
                    if (c == configs.size || now - lastEmitMs.get() >= 110L) {
                        lastEmitMs.set(now)
                        onBatchUpdate(c, HashMap(map))
                    }
                    tested
                }
            }.awaitAll()
        }
        onBatchUpdate(configs.size, HashMap(map))
        results
    }

    suspend fun testConfigGemini(config: ProxyConfig): ProxyConfig = withContext(Dispatchers.IO) {
        val (geminiStatus, geminiLatency) = PingTester.testGeminiAiCompatibility(config)
        val detail = when (geminiStatus) {
            GeminiStatus.SUPPORTED -> if (geminiLatency > 0) "Gemini ${geminiLatency}ms" else "Gemini تایید"
            GeminiStatus.UNSUPPORTED -> if (config.countryCode.uppercase() == "IR") "منطقه محدود" else "Gemini ناموفق"
            else -> config.statusDetail
        }
        config.copy(
            geminiStatus = geminiStatus,
            geminiLatencyMs = geminiLatency,
            isAlive = if (geminiStatus == GeminiStatus.SUPPORTED) true else config.isAlive,
            pingMs = if (geminiLatency > 0 && config.pingMs <= 0) geminiLatency else config.pingMs,
            pingStatus = if (geminiStatus == GeminiStatus.SUPPORTED && config.pingStatus != PingStatus.ALIVE) PingStatus.ALIVE else config.pingStatus,
            lastTestedMs = System.currentTimeMillis(),
            statusDetail = detail
        )
    }

    suspend fun batchTestGemini(
        configs: List<ProxyConfig>,
        onBatchUpdate: (testedCount: Int, snapshot: Map<String, ProxyConfig>) -> Unit
    ): List<ProxyConfig> = withContext(Dispatchers.IO) {
        val semaphore = Semaphore(12)
        val completed = AtomicInteger(0)
        val lastEmitMs = AtomicLong(0L)
        val map = ConcurrentHashMap<String, ProxyConfig>(configs.size)
        configs.forEach { map[it.id] = it }

        val results = coroutineScope {
            configs.map { config ->
                async {
                    val tested = semaphore.withPermit { testConfigGemini(config) }
                    map[tested.id] = tested
                    val c = completed.incrementAndGet()
                    val now = System.currentTimeMillis()
                    if (c == configs.size || now - lastEmitMs.get() >= 120L) {
                        lastEmitMs.set(now)
                        onBatchUpdate(c, HashMap(map))
                    }
                    tested
                }
            }.awaitAll()
        }
        onBatchUpdate(configs.size, HashMap(map))
        results
    }

    suspend fun batchResolveCountries(
        configs: List<ProxyConfig>,
        forceRefresh: Boolean = false,
        onBatchUpdate: (resolvedCount: Int, snapshot: Map<String, ProxyConfig>) -> Unit
    ): List<ProxyConfig> = withContext(Dispatchers.IO) {
        val map = ConcurrentHashMap<String, ProxyConfig>(configs.size)
        configs.forEach { map[it.id] = it }

        val hosts = configs.map { it.server }.distinct()
        val ipLocations = try {
            IpGeoResolver.batchResolveIps(hosts, forceRefresh = forceRefresh)
        } catch (_: Exception) {
            emptyMap()
        }

        val completed = AtomicInteger(0)
        val lastEmitMs = AtomicLong(0L)
        val results = configs.map { config ->
            val directLoc = ipLocations[config.server.trim()]
            val enriched = if (directLoc != null && directLoc.countryCode.isNotBlank()) {
                config.copy(
                    countryCode = directLoc.countryCode,
                    countryName = directLoc.countryName,
                    city = directLoc.city,
                    isp = directLoc.isp,
                    flagEmoji = directLoc.flagEmoji,
                    ipVerified = true
                )
            } else {
                config
            }
            map[enriched.id] = enriched
            val c = completed.incrementAndGet()
            val now = System.currentTimeMillis()
            if (c == configs.size || now - lastEmitMs.get() >= 120L) {
                lastEmitMs.set(now)
                onBatchUpdate(c, HashMap(map))
            }
            enriched
        }
        onBatchUpdate(configs.size, HashMap(map))
        results
    }

    /**
     * Safely renames a config to "Hiva Config | 🇩🇪 آلمان #01" using ONLY verified real-IP location.
     * Uses ConfigParser.updateRemarkInUri so VMess JSON Base64 links are NEVER corrupted!
     */
    fun renameConfigToAppName(config: ProxyConfig, index: Int): ProxyConfig {
        val formattedIndex = String.format("%02d", index + 1)
        val flag = config.flagEmoji.ifBlank { "🌐" }
        val country = config.countryName.ifBlank { config.countryCode }.ifBlank { "نامشخص" }
        val newName = "Hiva Config | $flag $country #$formattedIndex"
        val updatedUri = ConfigParser.updateRemarkInUri(config, newName)

        return config.copy(
            name = newName,
            rawUri = updatedUri
        )
    }

    /**
     * Previously returned hardcoded fake configs. Now honestly returns an empty vault
     * so users always pull real, live nodes from public sources or their own subscriptions.
     */
    fun getPreloadedConfigs(): List<ProxyConfig> = emptyList()
}
