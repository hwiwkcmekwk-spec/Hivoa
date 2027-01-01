package com.example.data

import android.content.Context
import com.example.model.GeminiStatus
import com.example.model.PingStatus
import com.example.model.ProtocolType
import com.example.model.ProxyConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class RepoVaultState(
    val customSources: List<ConfigSource> = emptyList(),
    val sourceResults: Map<String, SourceFetchResult> = emptyMap(),
    val lastSyncAtMs: Long = 0L
)

/**
 * Atomic, mutex-guarded permanent local vault so fetched configs, custom repositories,
 * sync statuses, and real ping results survive app restarts indefinitely.
 */
object ConfigStorage {

    private const val CACHE_FILE = "hiva_configs_cache_v3.json"
    private const val VAULT_META_FILE = "hiva_repo_vault_v4.json"
    private const val LEGACY_CACHE_FILE = "hiva_configs_cache_v2.json"
    private const val MAX_PERSISTED = 1200

    private val writeMutex = Mutex()

    suspend fun saveConfigs(context: Context, configs: List<ProxyConfig>) = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            try {
                val target = File(context.filesDir, CACHE_FILE)
                val tmp = File(context.filesDir, "$CACHE_FILE.tmp")
                val array = JSONArray()
                val trimmed = if (configs.size > MAX_PERSISTED) {
                    configs.sortedWith(
                        compareByDescending<ProxyConfig> { it.geminiStatus == GeminiStatus.SUPPORTED }
                            .thenByDescending { it.isAlive }
                            .thenBy { if (it.pingMs > 0) it.pingMs else Long.MAX_VALUE }
                    ).take(MAX_PERSISTED)
                } else {
                    configs
                }

                for (c in trimmed) {
                    val obj = JSONObject().apply {
                        put("id", c.id)
                        put("name", c.name)
                        put("protocol", c.protocol.name)
                        put("server", c.server)
                        put("port", c.port)
                        put("rawUri", c.rawUri)
                        put("uuidOrPassword", c.uuidOrPassword)
                        put("security", c.security)
                        put("network", c.network)
                        put("path", c.path)
                        put("sni", c.sni)
                        put("hostHeader", c.hostHeader)
                        put("pingMs", c.pingMs)
                        put("pingStatus", if (c.pingStatus == PingStatus.TESTING) PingStatus.IDLE.name else c.pingStatus.name)
                        put("countryCode", c.countryCode)
                        put("countryName", c.countryName)
                        put("city", c.city)
                        put("isp", c.isp)
                        put("flagEmoji", c.flagEmoji)
                        put("isAlive", c.isAlive)
                        put("lastTestedMs", c.lastTestedMs)
                        put("geminiStatus", if (c.geminiStatus == GeminiStatus.TESTING) GeminiStatus.IDLE.name else c.geminiStatus.name)
                        put("geminiLatencyMs", c.geminiLatencyMs)
                        put("statusDetail", c.statusDetail)
                        put("ipVerified", c.ipVerified)
                        if (c.rawOutboundJson.isNotBlank()) {
                            put("rawOutboundJson", c.rawOutboundJson)
                        }
                    }
                    array.put(obj)
                }
                val root = JSONObject().apply {
                    put("savedAt", System.currentTimeMillis())
                    put("configs", array)
                }
                tmp.writeText(root.toString(), Charsets.UTF_8)
                if (target.exists()) target.delete()
                tmp.renameTo(target)
            } catch (_: Exception) {}
        }
    }

    suspend fun loadConfigs(context: Context): List<ProxyConfig>? = withContext(Dispatchers.IO) {
        try {
            val legacy = File(context.filesDir, LEGACY_CACHE_FILE)
            if (legacy.exists()) legacy.delete()
            val file = File(context.filesDir, CACHE_FILE)
            if (!file.exists()) return@withContext null
            val raw = file.readText(Charsets.UTF_8)
            if (raw.isBlank()) return@withContext null
            val root = JSONObject(raw)
            val arr = root.optJSONArray("configs") ?: return@withContext null
            if (arr.length() == 0) return@withContext null

            val list = ArrayList<ProxyConfig>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val proto = try {
                    ProtocolType.valueOf(o.optString("protocol", "OTHER"))
                } catch (_: Exception) {
                    ProtocolType.OTHER
                }
                val pStatus = try {
                    PingStatus.valueOf(o.optString("pingStatus", "IDLE"))
                } catch (_: Exception) {
                    PingStatus.IDLE
                }
                val gStatus = try {
                    GeminiStatus.valueOf(o.optString("geminiStatus", "IDLE"))
                } catch (_: Exception) {
                    GeminiStatus.IDLE
                }
                val server = o.optString("server")
                val rawUri = o.optString("rawUri")
                if (server.isBlank() || rawUri.isBlank()) continue

                list.add(
                    ProxyConfig(
                        id = o.optString("id"),
                        name = o.optString("name"),
                        protocol = proto,
                        server = server,
                        port = o.optInt("port", 443),
                        rawUri = rawUri,
                        uuidOrPassword = o.optString("uuidOrPassword"),
                        security = o.optString("security", "none"),
                        network = o.optString("network", "tcp"),
                        path = o.optString("path"),
                        sni = o.optString("sni"),
                        hostHeader = o.optString("hostHeader"),
                        pingMs = o.optLong("pingMs", -1L),
                        pingStatus = pStatus,
                        countryCode = o.optString("countryCode"),
                        countryName = o.optString("countryName"),
                        city = o.optString("city"),
                        isp = o.optString("isp"),
                        flagEmoji = o.optString("flagEmoji", "🌐"),
                        isAlive = o.optBoolean("isAlive", false),
                        lastTestedMs = o.optLong("lastTestedMs", 0L),
                        geminiStatus = gStatus,
                        geminiLatencyMs = o.optLong("geminiLatencyMs", -1L),
                        statusDetail = o.optString("statusDetail", ""),
                        ipVerified = o.optBoolean("ipVerified", false),
                        rawOutboundJson = o.optString("rawOutboundJson", "")
                    )
                )
            }
            list.takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveVaultState(context: Context, state: RepoVaultState) = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            try {
                val target = File(context.filesDir, VAULT_META_FILE)
                val tmp = File(context.filesDir, "$VAULT_META_FILE.tmp")
                val customArr = JSONArray()
                for (s in state.customSources) {
                    customArr.put(
                        JSONObject()
                            .put("id", s.id)
                            .put("name", s.name)
                            .put("description", s.description)
                            .put("url", s.url)
                            .put("badge", s.badge)
                    )
                }
                val resultsObj = JSONObject()
                for ((k, v) in state.sourceResults) {
                    if (v.state == SourceFetchState.LOADING) continue
                    val itemObj = JSONObject()
                        .put("sourceId", v.sourceId)
                        .put("sourceName", v.sourceName)
                        .put("state", v.state.name)
                        .put("count", v.count)
                        .put("usedMirror", v.usedMirror)
                        .put("error", v.error ?: "")
                    v.meta?.let { m ->
                        itemObj.put(
                            "meta",
                            JSONObject()
                                .put("sourceTitle", m.sourceTitle)
                                .put("uploadBytes", m.uploadBytes)
                                .put("downloadBytes", m.downloadBytes)
                                .put("totalBytes", m.totalBytes)
                                .put("expireUnixSec", m.expireUnixSec)
                        )
                    }
                    resultsObj.put(k, itemObj)
                }
                val root = JSONObject()
                    .put("lastSyncAtMs", state.lastSyncAtMs)
                    .put("customSources", customArr)
                    .put("sourceResults", resultsObj)
                tmp.writeText(root.toString(), Charsets.UTF_8)
                if (target.exists()) target.delete()
                tmp.renameTo(target)
            } catch (_: Exception) {}
        }
    }

    suspend fun loadVaultState(context: Context): RepoVaultState = withContext(Dispatchers.IO) {
        try {
            val file = File(context.filesDir, VAULT_META_FILE)
            if (!file.exists()) return@withContext RepoVaultState()
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val customList = mutableListOf<ConfigSource>()
            root.optJSONArray("customSources")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id")
                    val url = o.optString("url")
                    if (id.isBlank() || url.isBlank()) continue
                    customList.add(
                        ConfigSource(
                            id = id,
                            name = o.optString("name").ifBlank { "مخزن اختصاصی" },
                            description = o.optString("description").ifBlank { url.take(46) },
                            url = url,
                            badge = o.optString("badge").ifBlank { "CUSTOM" }
                        )
                    )
                }
            }
            val resultMap = mutableMapOf<String, SourceFetchResult>()
            root.optJSONObject("sourceResults")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val o = obj.optJSONObject(k) ?: continue
                    val st = runCatching { SourceFetchState.valueOf(o.optString("state", "IDLE")) }
                        .getOrDefault(SourceFetchState.IDLE)
                    val metaObj = o.optJSONObject("meta")
                    val parsedMeta = metaObj?.let { m ->
                        SubscriptionMeta(
                            sourceTitle = m.optString("sourceTitle"),
                            uploadBytes = m.optLong("uploadBytes", 0L),
                            downloadBytes = m.optLong("downloadBytes", 0L),
                            totalBytes = m.optLong("totalBytes", 0L),
                            expireUnixSec = m.optLong("expireUnixSec", 0L)
                        )
                    }
                    resultMap[k] = SourceFetchResult(
                        sourceId = o.optString("sourceId", k),
                        sourceName = o.optString("sourceName"),
                        state = st,
                        count = o.optInt("count", 0),
                        usedMirror = o.optBoolean("usedMirror", false),
                        error = o.optString("error").takeIf { it.isNotBlank() },
                        meta = parsedMeta
                    )
                }
            }
            RepoVaultState(
                customSources = customList,
                sourceResults = resultMap,
                lastSyncAtMs = root.optLong("lastSyncAtMs", 0L)
            )
        } catch (_: Exception) {
            RepoVaultState()
        }
    }
}
