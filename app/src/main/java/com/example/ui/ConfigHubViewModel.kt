package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ConfigRepository
import com.example.data.ConfigSource
import com.example.data.ConfigStorage
import com.example.data.SourceFetchResult
import com.example.data.SourceFetchState
import com.example.model.GeminiStatus
import com.example.model.IpLocationInfo
import com.example.model.PingStatus
import com.example.model.ProtocolType
import com.example.model.ProxyConfig
import com.example.network.HealthCheckConfig
import com.example.network.HealthChecker
import com.example.network.IpGeoResolver
import com.example.parser.ConfigParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class SortOption(val title: String) {
    LOWEST_PING("کمترین پینگ"),
    COUNTRY("کشور"),
    PROTOCOL("پروتکل"),
    NEWEST("جدیدترین")
}

class ConfigHubViewModel : ViewModel() {

    private var appContext: Context? = null

    private val _configs = MutableStateFlow<List<ProxyConfig>>(ConfigRepository.getPreloadedConfigs())
    val configs: StateFlow<List<ProxyConfig>> = _configs.asStateFlow()

    private val _isExtracting = MutableStateFlow(false)
    val isExtracting: StateFlow<Boolean> = _isExtracting.asStateFlow()

    private val _isTestingPing = MutableStateFlow(false)
    val isTestingPing: StateFlow<Boolean> = _isTestingPing.asStateFlow()

    private val _isDetectingCountry = MutableStateFlow(false)
    val isDetectingCountry: StateFlow<Boolean> = _isDetectingCountry.asStateFlow()

    private val _activeTestLabel = MutableStateFlow("ارزیابی پینگ و سلامت سرورها")
    val activeTestLabel: StateFlow<String> = _activeTestLabel.asStateFlow()

    private val _testedCount = MutableStateFlow(0)
    val testedCount: StateFlow<Int> = _testedCount.asStateFlow()

    private val _totalToTest = MutableStateFlow(0)
    val totalToTest: StateFlow<Int> = _totalToTest.asStateFlow()

    private val _testingProgress = MutableStateFlow(0f)
    val testingProgress: StateFlow<Float> = _testingProgress.asStateFlow()

    private val _selectedProtocol = MutableStateFlow<ProtocolType?>(null)
    val selectedProtocol: StateFlow<ProtocolType?> = _selectedProtocol.asStateFlow()

    private val _filterAliveOnly = MutableStateFlow(false)
    val filterAliveOnly: StateFlow<Boolean> = _filterAliveOnly.asStateFlow()

    private val _filterGeminiOnly = MutableStateFlow(false)
    val filterGeminiOnly: StateFlow<Boolean> = _filterGeminiOnly.asStateFlow()

    private val _filterPinnedOnly = MutableStateFlow(false)
    val filterPinnedOnly: StateFlow<Boolean> = _filterPinnedOnly.asStateFlow()

    private val _selectedCountry = MutableStateFlow<String?>(null)
    val selectedCountry: StateFlow<String?> = _selectedCountry.asStateFlow()

    private val _pinnedIds = MutableStateFlow<Set<String>>(emptySet())
    val pinnedIds: StateFlow<Set<String>> = _pinnedIds.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOption = MutableStateFlow(SortOption.LOWEST_PING)
    val sortOption: StateFlow<SortOption> = _sortOption.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _myIpInfo = MutableStateFlow<IpLocationInfo?>(null)
    val myIpInfo: StateFlow<IpLocationInfo?> = _myIpInfo.asStateFlow()

    private val _sourceResults = MutableStateFlow<Map<String, SourceFetchResult>>(emptyMap())
    val sourceResults: StateFlow<Map<String, SourceFetchResult>> = _sourceResults.asStateFlow()

    private val _customSources = MutableStateFlow<List<ConfigSource>>(emptyList())
    val customSources: StateFlow<List<ConfigSource>> = _customSources.asStateFlow()

    private val _lastSyncAtMs = MutableStateFlow(0L)
    val lastSyncAtMs: StateFlow<Long> = _lastSyncAtMs.asStateFlow()

    val sources: List<ConfigSource> = ConfigRepository.defaultSources

    val allSources: StateFlow<List<ConfigSource>> = combine(
        MutableStateFlow(ConfigRepository.defaultSources),
        _customSources
    ) { builtIn, custom ->
        custom + builtIn
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), ConfigRepository.defaultSources)

    private val _filterFlow = combine(
        _selectedProtocol,
        _filterAliveOnly,
        _filterGeminiOnly,
        _filterPinnedOnly,
        _selectedCountry
    ) { proto, alive, gemini, pinnedOnly, country ->
        FilterState(proto, alive, gemini, pinnedOnly, country)
    }

    private data class FilterState(
        val proto: ProtocolType?,
        val aliveOnly: Boolean,
        val geminiOnly: Boolean,
        val pinnedOnly: Boolean,
        val country: String?
    )

    val filteredConfigs: StateFlow<List<ProxyConfig>> = combine(
        _configs,
        _filterFlow,
        _searchQuery,
        _sortOption,
        _pinnedIds
    ) { allConfigs, fs, query, sort, pinned ->
        var res = allConfigs

        if (fs.proto != null) {
            res = res.filter { it.protocol == fs.proto }
        }
        if (fs.aliveOnly) {
            res = res.filter { it.isAlive }
        }
        if (fs.geminiOnly) {
            res = res.filter { it.geminiStatus == GeminiStatus.SUPPORTED }
        }
        if (fs.pinnedOnly) {
            res = res.filter { it.id in pinned }
        }
        if (!fs.country.isNullOrBlank()) {
            res = res.filter { it.countryCode.equals(fs.country, ignoreCase = true) }
        }
        if (query.isNotBlank()) {
            val q = query.trim().lowercase()
            res = res.filter {
                it.name.lowercase().contains(q) ||
                    it.server.lowercase().contains(q) ||
                    it.countryName.lowercase().contains(q) ||
                    it.countryCode.lowercase().contains(q) ||
                    it.city.lowercase().contains(q) ||
                    it.isp.lowercase().contains(q) ||
                    it.transportTag.lowercase().contains(q) ||
                    it.protocol.name.lowercase().contains(q)
            }
        }

        when (sort) {
            SortOption.LOWEST_PING -> res.sortedWith(
                compareByDescending<ProxyConfig> { if (it.id in pinned) 1 else 0 }
                    .thenBy { if (it.isAlive && it.pingMs > 0) 0 else 1 }
                    .thenByDescending { if (it.geminiStatus == GeminiStatus.SUPPORTED) 1 else 0 }
                    .thenBy { if (it.pingMs > 0) it.pingMs else Long.MAX_VALUE }
            )
            SortOption.COUNTRY -> res.sortedWith(
                compareByDescending<ProxyConfig> { if (it.id in pinned) 1 else 0 }
                    .thenBy { it.countryName.ifBlank { "zzz" } }
            )
            SortOption.PROTOCOL -> res.sortedWith(
                compareByDescending<ProxyConfig> { if (it.id in pinned) 1 else 0 }
                    .thenBy { it.protocol.name }
            )
            SortOption.NEWEST -> res.sortedByDescending { if (it.id in pinned) 1 else 0 }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), _configs.value)

    private var storageLoaded = false
    private var pingJob: Job? = null
    private var extractJob: Job? = null
    private val healthChecker by lazy { HealthChecker(HealthCheckConfig(timeoutMs = 500L, maxConcurrency = 24)) }

    /**
     * Cancels active network scans/syncs when the UI moves to background (ON_STOP)
     * to prevent battery drain and unnecessary allocations while preserving cached state.
     */
    fun onAppBackground() {
        pingJob?.cancel()
        pingJob = null
        extractJob?.cancel()
        extractJob = null
        if (_isTestingPing.value) {
            _isTestingPing.value = false
            _configs.update { list ->
                list.map {
                    if (it.pingStatus == PingStatus.TESTING || it.geminiStatus == GeminiStatus.TESTING) {
                        it.copy(
                            pingStatus = if (it.pingStatus == PingStatus.TESTING) PingStatus.IDLE else it.pingStatus,
                            geminiStatus = if (it.geminiStatus == GeminiStatus.TESTING) GeminiStatus.IDLE else it.geminiStatus
                        )
                    } else it
                }
            }
        }
        _isExtracting.value = false
    }

    override fun onCleared() {
        onAppBackground()
        healthChecker.release()
        super.onCleared()
    }

    init {
        _configs.value = ConfigRepository.getPreloadedConfigs()
        fetchMyIp()
    }

    fun attachContext(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        if (!storageLoaded) {
            storageLoaded = true
            viewModelScope.launch {
                val cached = ConfigStorage.loadConfigs(ctx)
                if (!cached.isNullOrEmpty()) {
                    _configs.value = cached
                }
                val vault = ConfigStorage.loadVaultState(ctx)
                if (vault.customSources.isNotEmpty()) {
                    _customSources.value = vault.customSources
                }
                if (vault.sourceResults.isNotEmpty()) {
                    _sourceResults.value = vault.sourceResults
                }
                if (vault.lastSyncAtMs > 0L) {
                    _lastSyncAtMs.value = vault.lastSyncAtMs
                }
                // Automatically verify any unverified server IPs so flags are always real
                if (_configs.value.any { !it.ipVerified }) {
                    resolveUnverifiedCountriesSilently()
                }
            }
        }
    }

    private fun resolveUnverifiedCountriesSilently() {
        val snapshotList = _configs.value
        val unverified = snapshotList.filter { !it.ipVerified }
        if (unverified.isEmpty()) return
        viewModelScope.launch {
            try {
                val indexMap = snapshotList.mapIndexed { idx, c -> c.id to idx }.toMap()
                ConfigRepository.batchResolveCountries(unverified, forceRefresh = false) { _, resolvedMap ->
                    _configs.value = _configs.value.map { existing ->
                        val updated = resolvedMap[existing.id] ?: return@map existing
                        if (updated.ipVerified && existing.name.startsWith("Hiva Config")) {
                            ConfigRepository.renameConfigToAppName(updated, indexMap[existing.id] ?: 0)
                        } else updated
                    }
                }
                persistConfigs()
            } catch (_: Exception) {}
        }
    }

    private fun persistConfigs() {
        val ctx = appContext ?: return
        val snapshot = _configs.value
        viewModelScope.launch {
            ConfigStorage.saveConfigs(ctx, snapshot)
        }
    }

    private fun persistVaultState() {
        val ctx = appContext ?: return
        val state = com.example.data.RepoVaultState(
            customSources = _customSources.value,
            sourceResults = _sourceResults.value,
            lastSyncAtMs = _lastSyncAtMs.value
        )
        viewModelScope.launch {
            ConfigStorage.saveVaultState(ctx, state)
        }
    }

    fun addCustomRepository(rawUrl: String, label: String = ""): Boolean {
        val cleanUrl = rawUrl.trim()
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            _statusMessage.value = "لینک مخزن باید با https:// شروع شود."
            return false
        }
        if (_customSources.value.any { it.url.equals(cleanUrl, ignoreCase = true) }) {
            _statusMessage.value = "این مخزن قبلاً در مخزن دائمی شما ثبت شده است."
            return false
        }
        val inferredName = label.trim().ifBlank {
            runCatching {
                val host = java.net.URI(cleanUrl).host.orEmpty().removePrefix("www.")
                val tail = cleanUrl.substringAfterLast("/").substringBefore("?").take(18)
                if (tail.isNotBlank()) "$host / $tail" else host
            }.getOrDefault("مخزن اختصاصی")
        }
        val newSrc = ConfigSource(
            id = "custom_${System.currentTimeMillis()}",
            name = inferredName,
            description = cleanUrl.take(54),
            url = cleanUrl,
            badge = "PINNED"
        )
        _customSources.value = listOf(newSrc) + _customSources.value
        persistVaultState()
        _statusMessage.value = "مخزن «$inferredName» به صورت دائمی ذخیره شد."
        extractFromSource(newSrc)
        return true
    }

    fun removeCustomRepository(sourceId: String) {
        _customSources.value = _customSources.value.filterNot { it.id == sourceId }
        _sourceResults.value = _sourceResults.value - sourceId
        persistVaultState()
        _statusMessage.value = "مخزن اختصاصی حذف شد."
    }

    fun fetchMyIp() {
        viewModelScope.launch {
            try {
                val ip = IpGeoResolver.getMyPublicIp()
                _myIpInfo.value = ip
                if (com.example.vpn.VpnStateHolder.telemetry.value.state == com.example.vpn.VpnConnectionState.CONNECTED) {
                    com.example.vpn.VpnStateHolder.setExitGeo(ip)
                    appContext?.let { com.example.vpn.HivaVpnWidgetProvider.updateAll(it) }
                }
            } catch (_: Exception) {}
        }
    }

    private suspend fun mergeFetchedConfigs(fetched: List<ProxyConfig>): Pair<Int, Int> =
        withContext(Dispatchers.Default) {
            val currentList = _configs.value
            val currentKeys = currentList.map { it.deduplicationKey }.toSet()
            val rawNew = fetched.filter { it.deduplicationKey !in currentKeys }
            val namedNew = rawNew.mapIndexed { idx, cfg ->
                ConfigRepository.renameConfigToAppName(cfg, currentList.size + idx)
            }
            val merged = (namedNew + currentList).distinctBy { it.deduplicationKey }
            _configs.value = merged
            persistConfigs()
            if (namedNew.isNotEmpty()) {
                resolveUnverifiedCountriesSilently()
            }
            Pair(namedNew.size, merged.size)
        }

    /**
     * One-tap smart sync across ALL active 2026 GitHub sources with automatic CDN mirror failover.
     * Reports live status for every single source so the user sees what works on their ISP.
     */
    fun extractAllSourcesSmart() {
        if (_isExtracting.value) return
        val targetSources = allSources.value
        extractJob?.cancel()
        extractJob = viewModelScope.launch {
            _isExtracting.value = true
            _statusMessage.value = "در حال همگام‌سازی هوشمند از ${targetSources.size} منبع دائمی..."
            try {
                val agg = ConfigRepository.fetchFromAllSources(
                    sources = targetSources,
                    perSourceLimit = 75,
                    onSourceUpdate = { result ->
                        _sourceResults.update { it + (result.sourceId to result) }
                    }
                )
                val okCount = agg.sourceResults.count { it.state == SourceFetchState.SUCCESS }
                if (agg.configs.isNotEmpty()) {
                    _lastSyncAtMs.value = System.currentTimeMillis()
                    val (added, total) = mergeFetchedConfigs(agg.configs)
                    _statusMessage.value = if (added > 0) {
                        "$added کانفیگ تازه از $okCount منبع ذخیره شد (مجموع دائمی: $total)"
                    } else {
                        "${agg.configs.size} کانفیگ بررسی شد از $okCount منبع (تکراری بودند)"
                    }
                } else {
                    _statusMessage.value = "هیچ منبعی پاسخ نداد. اتصال اینترنت یا پروکسی را بررسی کنید."
                }
                persistVaultState()
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _statusMessage.value = "خطا در همگام‌سازی منابع: ${e.localizedMessage ?: "Network error"}"
            } finally {
                _isExtracting.value = false
            }
        }
    }

    /**
     * Strict 500ms concurrent HealthChecker pass: filters dead nodes and sorts survivors by latency.
     */
    fun runStrictHealthCheck(timeoutMs: Long = 500L) {
        if (_isTestingPing.value) return
        val targets = _configs.value
        if (targets.isEmpty()) return
        pingJob?.cancel()
        pingJob = viewModelScope.launch {
            _isTestingPing.value = true
            _activeTestLabel.value = "غربالگری سریع ${timeoutMs}ms"
            _totalToTest.value = targets.size
            _testedCount.value = 0
            _testingProgress.value = 0f
            try {
                val checker = HealthChecker(HealthCheckConfig(timeoutMs = timeoutMs, maxConcurrency = 24))
                val sortedAlive = try {
                    checker.checkAndSort(targets)
                } finally {
                    checker.release()
                }
                val aliveMap = sortedAlive.associateBy { it.id }
                _configs.update { current ->
                    val updated = current.map { cfg ->
                        aliveMap[cfg.id] ?: cfg.copy(isAlive = false, pingMs = -1L, pingStatus = PingStatus.TIMEOUT)
                    }
                    updated.sortedWith(
                        compareBy<ProxyConfig> { if (it.isAlive && it.pingMs > 0) 0 else 1 }
                            .thenBy { if (it.pingMs > 0) it.pingMs else Long.MAX_VALUE }
                    )
                }
                _testedCount.value = targets.size
                _testingProgress.value = 1f
                persistConfigs()
                _statusMessage.value = "${sortedAlive.size} سرور سریع‌تر از ${timeoutMs}ms شناسایی شد."
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                _isTestingPing.value = false
            }
        }
    }

    fun extractFromSource(source: ConfigSource) {
        if (_isExtracting.value) return
        viewModelScope.launch {
            _isExtracting.value = true
            _sourceResults.value = _sourceResults.value + (
                source.id to SourceFetchResult(source.id, source.name, SourceFetchState.LOADING)
            )
            _statusMessage.value = "در حال دریافت کانفیگ‌ها از ${source.name}..."
            try {
                val (fetched, usedMirror, meta) = ConfigRepository.fetchFromUrlWithMeta(source.url, maxNodes = 250)
                if (fetched.isNotEmpty()) {
                    _lastSyncAtMs.value = System.currentTimeMillis()
                    val (added, total) = mergeFetchedConfigs(fetched)
                    _sourceResults.value = _sourceResults.value + (
                        source.id to SourceFetchResult(source.id, source.name, SourceFetchState.SUCCESS, fetched.size, usedMirror, meta = meta)
                    )
                    val mirrorNote = if (usedMirror) " (آینه ضدتحریم)" else ""
                    _statusMessage.value = if (added > 0) {
                        "$added کانفیگ جدید$mirrorNote ذخیره شد (مجموع دائمی: $total)"
                    } else {
                        "${fetched.size} کانفیگ دریافت شد$mirrorNote (همه قبلاً موجود بودند)"
                    }
                } else {
                    _sourceResults.value = _sourceResults.value + (
                        source.id to SourceFetchResult(source.id, source.name, SourceFetchState.FAILED, error = "خالی")
                    )
                    _statusMessage.value = "کانفیگی در این منبع یافت نشد."
                }
                persistVaultState()
            } catch (e: Exception) {
                _sourceResults.value = _sourceResults.value + (
                    source.id to SourceFetchResult(source.id, source.name, SourceFetchState.FAILED, error = e.message?.take(36))
                )
                persistVaultState()
                _statusMessage.value = "خطا در اتصال به منبع: ${e.localizedMessage ?: "Network error"}"
            } finally {
                _isExtracting.value = false
            }
        }
    }

    fun extractFromCustomUrl(url: String) {
        if (url.isBlank()) {
            _statusMessage.value = "لطفاً آدرس لینک یا گیتهاب را وارد کنید."
            return
        }
        viewModelScope.launch {
            _isExtracting.value = true
            _statusMessage.value = "در حال اتصال به لینک سفارشی..."
            try {
                val (fetched, usedMirror, meta) = ConfigRepository.fetchFromUrlWithMeta(url, maxNodes = 400)
                if (fetched.isNotEmpty()) {
                    _lastSyncAtMs.value = System.currentTimeMillis()
                    val (added, total) = mergeFetchedConfigs(fetched)
                    if (meta != null) {
                        _sourceResults.value = _sourceResults.value + (
                            "last_custom_sub" to SourceFetchResult(
                                sourceId = "last_custom_sub",
                                sourceName = meta.sourceTitle.ifBlank { "سابسکریپشن اختصاصی" },
                                state = SourceFetchState.SUCCESS,
                                count = fetched.size,
                                usedMirror = usedMirror,
                                meta = meta
                            )
                        )
                    }
                    persistVaultState()
                    val mirrorNote = if (usedMirror) " (از آینه CDN)" else ""
                    _statusMessage.value = if (added > 0) {
                        "$added کانفیگ جدید$mirrorNote اضافه شد (مجموع: $total)"
                    } else {
                        "${fetched.size} کانفیگ استخراج شد (قبلاً در لیست موجود بودند)"
                    }
                } else {
                    _statusMessage.value = "هیچ کانفیگ معتبری در لینک مشخص شده یافت نشد."
                }
            } catch (e: Exception) {
                _statusMessage.value = "خطا در دریافت لینک: ${e.message}"
            } finally {
                _isExtracting.value = false
            }
        }
    }

    fun extractFromRawText(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            _isExtracting.value = true
            try {
                val parsed = withContext(Dispatchers.Default) {
                    ConfigParser.parseContent(text)
                }
                if (parsed.isNotEmpty()) {
                    val (added, total) = mergeFetchedConfigs(parsed)
                    _statusMessage.value = if (added > 0) {
                        "$added کانفیگ با نام Hiva Config از متن اضافه شد (مجموع: $total)"
                    } else {
                        "${parsed.size} کانفیگ شناسایی شد (تماماً در لیست فعلی وجود داشتند)"
                    }
                } else {
                    _statusMessage.value = "فرمت کانفیگ‌ها در متن وارد شده معتبر نیست یا لینکی یافت نشد."
                }
            } finally {
                _isExtracting.value = false
            }
        }
    }

    fun testAllTcpPings() {
        testPingsInternal(realDelay = false, onlyAlive = false)
    }

    fun testRealDelayOnAliveConfigs() {
        val currentList = _configs.value
        val aliveConfigs = currentList.filter { it.isAlive }
        val targetsToTest = if (aliveConfigs.isNotEmpty()) aliveConfigs else currentList
        testPingsInternal(realDelay = true, onlyAlive = aliveConfigs.isNotEmpty(), customList = targetsToTest)
    }

    fun testAllPings(realDelay: Boolean = false) {
        testPingsInternal(realDelay = realDelay, onlyAlive = false)
    }

    fun cancelPingTest() {
        pingJob?.cancel()
        pingJob = null
        _isTestingPing.value = false

        val updatedList = _configs.value.map {
            if (it.pingStatus == PingStatus.TESTING || it.geminiStatus == GeminiStatus.TESTING) {
                it.copy(
                    pingStatus = if (it.pingStatus == PingStatus.TESTING) PingStatus.IDLE else it.pingStatus,
                    geminiStatus = if (it.geminiStatus == GeminiStatus.TESTING) GeminiStatus.IDLE else it.geminiStatus
                )
            } else it
        }

        val aliveConfigs = updatedList.filter { it.isAlive }
        val otherConfigs = updatedList.filter { !it.isAlive }
        _configs.value = aliveConfigs + otherConfigs
        persistConfigs()

        if (aliveConfigs.isNotEmpty()) {
            _filterAliveOnly.value = true
            _statusMessage.value = "تست متوقف شد؛ ${aliveConfigs.size} کانفیگ سالم آماده استفاده است."
        } else {
            _statusMessage.value = "تست متوقف شد؛ هنوز کانفیگ سالمی تایید نشده بود."
        }
    }

    private fun testPingsInternal(
        realDelay: Boolean,
        onlyAlive: Boolean,
        customList: List<ProxyConfig>? = null
    ) {
        if (_isTestingPing.value) return
        val currentList = _configs.value
        if (currentList.isEmpty()) {
            _statusMessage.value = "لیست کانفیگ‌ها خالی است."
            return
        }

        val targetList = customList ?: currentList
        if (targetList.isEmpty()) return

        pingJob?.cancel()
        pingJob = viewModelScope.launch {
            _isTestingPing.value = true
            _totalToTest.value = targetList.size
            _testedCount.value = 0
            _testingProgress.value = 0f
            _activeTestLabel.value = if (realDelay) {
                "تست تاخیر واقعی (TLS / WS / QUIC)"
            } else {
                "اسکن فوق‌سریع TCP پینگ"
            }

            val orderedIds = currentList.map { it.id }
            val targetIds = targetList.map { it.id }.toSet()
            _configs.value = currentList.map {
                if (it.id in targetIds) it.copy(pingStatus = PingStatus.TESTING) else it
            }

            try {
                ConfigRepository.batchTestPings(targetList, realDelay = realDelay) { count, snapshot ->
                    _configs.update { current ->
                        val byId = current.associateBy { it.id }
                        orderedIds.mapNotNull { id -> snapshot[id] ?: byId[id] }
                    }
                    _testedCount.value = count
                    _testingProgress.value = if (targetList.isNotEmpty()) count.toFloat() / targetList.size else 1f
                }

                persistConfigs()
                val aliveCount = _configs.value.count { it.isAlive }
                _statusMessage.value = if (realDelay) {
                    "تاخیر واقعی تمام شد: $aliveCount سرور سالم تایید شدند."
                } else {
                    "تست سریع پایان یافت: $aliveCount سرور سالم شناسایی شدند."
                }
            } catch (_: CancellationException) {
            } finally {
                _isTestingPing.value = false
            }
        }
    }

    fun testSingleConfig(configId: String, realDelay: Boolean = true) {
        val target = _configs.value.find { it.id == configId } ?: return
        viewModelScope.launch {
            _configs.value = _configs.value.map {
                if (it.id == configId) it.copy(pingStatus = PingStatus.TESTING) else it
            }
            val result = ConfigRepository.testConfigPing(target, realDelay = realDelay, resolveIp = true)
            _configs.value = _configs.value.map {
                if (it.id == configId) result else it
            }
            persistConfigs()
        }
    }

    fun restoreDefaultConfigs() {
        _configs.value = ConfigRepository.getPreloadedConfigs()
        _filterAliveOnly.value = false
        _filterGeminiOnly.value = false
        _searchQuery.value = ""
        _selectedProtocol.value = null
        persistConfigs()
        _statusMessage.value = "${_configs.value.size} کانفیگ پیش‌فرض Hiva بارگذاری شد."
    }

    fun removeDeadConfigs() {
        val before = _configs.value.size
        val filtered = _configs.value.filter { it.isAlive || it.pingStatus == PingStatus.IDLE }
        // If user already tested and has alive nodes, drop untested dead ones too
        val hasAlive = _configs.value.any { it.isAlive }
        val finalList = if (hasAlive) _configs.value.filter { it.isAlive } else filtered
        val removed = before - finalList.size
        _configs.value = finalList
        persistConfigs()
        _statusMessage.value = if (removed > 0) {
            "$removed کانفیگ خراب/ناموفق پاکسازی شد (${finalList.size} باقی‌مانده)."
        } else {
            "ابتدا تست پینگ را اجرا کنید؛ کانفیگ خرابی برای حذف یافت نشد."
        }
    }

    fun detectAllCountries() {
        if (_isDetectingCountry.value) return
        val currentList = _configs.value
        if (currentList.isEmpty()) {
            _statusMessage.value = "لیست کانفیگ‌ها خالی است."
            return
        }
        viewModelScope.launch {
            _isDetectingCountry.value = true
            _statusMessage.value = "در حال استعلام IP واقعی همه سرورها..."
            try {
                IpGeoResolver.clearCache()
                val orderedIds = currentList.map { it.id }
                val indexMap = currentList.mapIndexed { idx, c -> c.id to idx }.toMap()
                ConfigRepository.batchResolveCountries(currentList, forceRefresh = true) { _, snapshot ->
                    val merged = orderedIds.mapNotNull { id ->
                        val item = snapshot[id] ?: return@mapNotNull null
                        if (item.name.startsWith("Hiva Config")) {
                            ConfigRepository.renameConfigToAppName(item, indexMap[id] ?: 0)
                        } else item
                    }
                    _configs.value = merged
                }
                persistConfigs()
                val verified = _configs.value.count { it.ipVerified }
                _statusMessage.value = "IP واقعی $verified از ${_configs.value.size} سرور تایید شد."
            } catch (e: Exception) {
                _statusMessage.value = "خطا در استعلام IP: ${e.message}"
            } finally {
                _isDetectingCountry.value = false
            }
        }
    }

    fun renameAllConfigsToAppName() {
        val currentList = _configs.value
        if (currentList.isEmpty()) {
            _statusMessage.value = "لیست کانفیگ‌ها خالی است."
            return
        }
        viewModelScope.launch {
            val renamed = withContext(Dispatchers.Default) {
                currentList.mapIndexed { index, config ->
                    ConfigRepository.renameConfigToAppName(config, index)
                }
            }
            _configs.value = renamed
            persistConfigs()
            _statusMessage.value = "نام تمام کانفیگ‌ها به «Hiva Config» تغییر یافت (سازگار با VMess)."
        }
    }

    fun deduplicateNow() {
        val before = _configs.value.size
        val deduplicated = _configs.value.distinctBy { it.deduplicationKey }
        val removed = before - deduplicated.size
        _configs.value = deduplicated
        persistConfigs()
        _statusMessage.value = if (removed > 0) "$removed کانفیگ تکراری حذف شد." else "هیچ کانفیگ تکراری یافت نشد."
    }

    fun copyConfig(context: Context, config: ProxyConfig) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("Proxy Config", config.rawUri)
        clipboard.setPrimaryClip(clip)
        _statusMessage.value = "کانفیگ کپی شد: ${config.name}"
    }

    fun copyAllAlive(context: Context) {
        val aliveConfigs = _configs.value.filter { it.isAlive }
        if (aliveConfigs.isEmpty()) {
            _statusMessage.value = "هیچ کانفیگ زنده‌ای برای کپی یافت نشد."
            return
        }
        val text = aliveConfigs.joinToString("\n") { it.rawUri }
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("All Alive Configs", text)
        clipboard.setPrimaryClip(clip)
        _statusMessage.value = "${aliveConfigs.size} کانفیگ سالم کپی شد."
    }

    fun toggleFilterAliveOnly() {
        _filterAliveOnly.value = !_filterAliveOnly.value
    }

    fun toggleFilterGeminiOnly() {
        _filterGeminiOnly.value = !_filterGeminiOnly.value
    }

    fun testGeminiAiAll() {
        if (_isTestingPing.value) return
        val currentList = _configs.value
        if (currentList.isEmpty()) {
            _statusMessage.value = "لیست کانفیگ‌ها خالی است."
            return
        }

        val aliveConfigs = currentList.filter { it.isAlive }
        val targets = if (aliveConfigs.isNotEmpty()) aliveConfigs else currentList

        pingJob?.cancel()
        pingJob = viewModelScope.launch {
            _isTestingPing.value = true
            _totalToTest.value = targets.size
            _testedCount.value = 0
            _testingProgress.value = 0f
            _activeTestLabel.value = "بررسی واقعی دسترسی Gemini AI"

            val orderedIds = currentList.map { it.id }
            val targetIds = targets.map { it.id }.toSet()
            _configs.value = currentList.map {
                if (it.id in targetIds) it.copy(geminiStatus = GeminiStatus.TESTING) else it
            }

            try {
                ConfigRepository.batchTestGemini(targets) { count, snapshot ->
                    _configs.update { current ->
                        val byId = current.associateBy { it.id }
                        orderedIds.mapNotNull { id -> snapshot[id] ?: byId[id] }
                    }
                    _testedCount.value = count
                    _testingProgress.value = if (targets.isNotEmpty()) count.toFloat() / targets.size else 1f
                }

                persistConfigs()
                val geminiReadyCount = _configs.value.count { it.geminiStatus == GeminiStatus.SUPPORTED }
                _statusMessage.value = if (geminiReadyCount > 0) {
                    "تست Gemini تمام شد: $geminiReadyCount سرور سازگار تایید شد."
                } else {
                    "در مسیر فعلی، دسترسی مستقیم به Gemini تایید نشد."
                }
                if (geminiReadyCount > 0) {
                    _filterGeminiOnly.value = true
                }
            } catch (_: CancellationException) {
            } finally {
                _isTestingPing.value = false
            }
        }
    }

    fun testSingleConfigGemini(configId: String) {
        val target = _configs.value.find { it.id == configId } ?: return
        viewModelScope.launch {
            _configs.value = _configs.value.map {
                if (it.id == configId) it.copy(geminiStatus = GeminiStatus.TESTING) else it
            }
            val result = ConfigRepository.testConfigGemini(target)
            _configs.value = _configs.value.map {
                if (it.id == configId) result else it
            }
            persistConfigs()
        }
    }

    fun copyAllGeminiReady(context: Context) {
        val readyConfigs = _configs.value.filter { it.geminiStatus == GeminiStatus.SUPPORTED }
        if (readyConfigs.isEmpty()) {
            _statusMessage.value = "هیچ کانفیگی با تاییدیه Gemini موجود نیست."
            return
        }
        val text = readyConfigs.joinToString("\n") { it.rawUri }
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("Gemini Ready Configs", text)
        clipboard.setPrimaryClip(clip)
        _statusMessage.value = "${readyConfigs.size} کانفیگ تاییدشده Gemini کپی شد."
    }

    fun setProtocol(protocol: ProtocolType?) {
        _selectedProtocol.value = protocol
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSortOption(sort: SortOption) {
        _sortOption.value = sort
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun removeConfig(id: String) {
        _configs.value = _configs.value.filter { it.id != id }
        persistConfigs()
    }

    fun clearAll() {
        _configs.value = emptyList()
        persistConfigs()
        _statusMessage.value = "تمام کانفیگ‌ها پاک شدند."
    }

    fun syncPinnedIds(ids: Set<String>) {
        _pinnedIds.value = ids
    }

    fun toggleFilterPinnedOnly() {
        _filterPinnedOnly.value = !_filterPinnedOnly.value
    }

    fun setSelectedCountry(countryCode: String?) {
        _selectedCountry.value = if (_selectedCountry.value == countryCode) null else countryCode
    }

    fun applyCleanIpToCdnNodes(cleanIp: String): Int {
        var updatedCount = 0
        val next = _configs.value.map { cfg ->
            val isCdn = cfg.countryCode.equals("CDN", ignoreCase = true) ||
                cfg.network.equals("ws", ignoreCase = true) ||
                cfg.network.equals("grpc", ignoreCase = true)
            if (isCdn && cfg.server != cleanIp) {
                val updatedUri = com.example.network.CloudflareCleanIpScanner.applyCleanIpToUri(
                    rawUri = cfg.rawUri,
                    oldServer = cfg.server,
                    cleanIp = cleanIp
                )
                if (updatedUri != cfg.rawUri) {
                    updatedCount++
                    cfg.copy(
                        server = cleanIp,
                        rawUri = updatedUri,
                        sni = cfg.sni.ifBlank { cfg.server },
                        hostHeader = cfg.hostHeader.ifBlank { cfg.server },
                        countryCode = "CDN",
                        countryName = "کلادفلر CDN",
                        flagEmoji = "☁️"
                    )
                } else cfg
            } else cfg
        }
        if (updatedCount > 0) {
            _configs.value = next
            persistConfigs()
            _statusMessage.value = "IP تمیز روی $updatedCount سرور اعمال شد."
        }
        return updatedCount
    }

    fun importRestoredConfigs(restored: List<ProxyConfig>) {
        if (restored.isEmpty()) return
        val merged = (restored + _configs.value).distinctBy { it.deduplicationKey }
        _configs.value = merged
        persistConfigs()
        _statusMessage.value = "${restored.size} سرور بازیابی و ادغام شد."
    }
}
