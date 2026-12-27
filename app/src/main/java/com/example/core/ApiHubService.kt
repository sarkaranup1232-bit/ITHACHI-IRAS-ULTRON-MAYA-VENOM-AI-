package com.example.core

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Clean service/helper contract consumed by AI Agent layers and ViewModels so the agent
 * only reads currently ENABLED API configurations and never touches raw storage directly.
 */
interface HubConfigProvider {
    val providers: StateFlow<List<ApiProviderPublicConfig>>
    val summary: StateFlow<ApiHubSummary>
    val drafts: StateFlow<List<SocialPostDraft>>
    val activityLogs: StateFlow<List<SocialActivityLogEntry>>
    val metaLinkStatus: StateFlow<MetaLinkStatus>
    val isTestingAll: StateFlow<Boolean>

    fun isProviderEnabledAndConfigured(id: ApiProviderId): Boolean
    fun getActiveConfigSnapshot(id: ApiProviderId): ApiProviderPublicConfig?
    fun requireActiveKey(id: ApiProviderId): Result<String>
    fun checkTaskReadiness(task: AgentHubTask): String?
    fun buildAgentAvailabilitySummary(): String
}

class ApiHubService(
    context: Context,
    private val vault: SecureApiVault = SecureApiVault(context),
    private val metaGraphHelper: MetaGraphHelper = MetaGraphHelper(),
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
) : HubConfigProvider {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val _providers = MutableStateFlow(loadAllProviders())
    override val providers: StateFlow<List<ApiProviderPublicConfig>> = _providers.asStateFlow()

    private val _summary = MutableStateFlow(computeSummary(_providers.value))
    override val summary: StateFlow<ApiHubSummary> = _summary.asStateFlow()

    private val _drafts = MutableStateFlow(vault.loadSocialDrafts())
    override val drafts: StateFlow<List<SocialPostDraft>> = _drafts.asStateFlow()

    private val _activityLogs = MutableStateFlow(vault.loadSocialActivityLogs())
    override val activityLogs: StateFlow<List<SocialActivityLogEntry>> = _activityLogs.asStateFlow()

    private val _metaLinkStatus = MutableStateFlow(vault.loadMetaLinkStatus())
    override val metaLinkStatus: StateFlow<MetaLinkStatus> = _metaLinkStatus.asStateFlow()

    private val _isTestingAll = MutableStateFlow(false)
    override val isTestingAll: StateFlow<Boolean> = _isTestingAll.asStateFlow()

    private fun loadAllProviders(): List<ApiProviderPublicConfig> {
        return ApiProviderId.entries.map { vault.loadProviderConfig(it) }
    }

    private fun refreshStateFromVault(overrideStates: Map<ApiProviderId, ApiConnectionState> = emptyMap()) {
        val loaded = loadAllProviders().map { cfg ->
            val forced = overrideStates[cfg.id]
            if (forced != null) cfg.copy(connectionState = forced) else cfg
        }
        _providers.value = loaded
        _summary.value = computeSummary(loaded)
    }

    private fun computeSummary(list: List<ApiProviderPublicConfig>): ApiHubSummary {
        val now = System.currentTimeMillis()
        val configured = list.count { it.isConfigured }
        val active = list.count { it.enabled && it.isConfigured }
        val failing = list.count {
            it.enabled && (it.connectionState == ApiConnectionState.ERROR || it.connectionState == ApiConnectionState.INVALID_KEY)
        }
        val expiring = list.count {
            val h = it.tokenHealth(now)
            it.isConfigured && (h == TokenHealth.EXPIRING_SOON || h == TokenHealth.EXPIRED)
        }
        return ApiHubSummary(
            totalProviders = list.size,
            configuredCount = configured,
            activeCount = active,
            failingCount = failing,
            expiringOrExpiredCount = expiring
        )
    }

    override fun isProviderEnabledAndConfigured(id: ApiProviderId): Boolean {
        val cfg = _providers.value.firstOrNull { it.id == id } ?: return false
        return cfg.enabled && cfg.isConfigured
    }

    override fun getActiveConfigSnapshot(id: ApiProviderId): ApiProviderPublicConfig? {
        val cfg = _providers.value.firstOrNull { it.id == id } ?: return null
        return if (cfg.enabled && cfg.isConfigured) cfg else null
    }

    override fun requireActiveKey(id: ApiProviderId): Result<String> {
        val cfg = _providers.value.firstOrNull { it.id == id }
            ?: return Result.failure(IllegalStateException("Provider not found."))
        if (!cfg.enabled) {
            return Result.failure(
                IllegalStateException("${id.displayName} is currently disabled. Enable it in Data & API Hub to use this feature.")
            )
        }
        val key = vault.readPrimarySecret(id)
        if (key.isBlank()) {
            return Result.failure(
                IllegalStateException("${id.displayName} API key is missing. Add it securely in Data & API Hub.")
            )
        }
        if (cfg.tokenHealth() == TokenHealth.EXPIRED) {
            return Result.failure(
                IllegalStateException("${id.displayName} access token has expired. Refresh it in Data & API Hub.")
            )
        }
        return Result.success(key)
    }

    override fun checkTaskReadiness(task: AgentHubTask): String? {
        return when (task) {
            AgentHubTask.GEMINI_CORE -> {
                val cfg = _providers.value.first { it.id == ApiProviderId.GEMINI }
                if (!cfg.enabled || !cfg.hasPrimaryKey) {
                    "Gemini API is not enabled/configured in Data & API Hub. Open the Hub tab to activate or add a Gemini key."
                } else null
            }
            AgentHubTask.OPENAI_COMPAT_CHAT -> {
                val cfg = _providers.value.first { it.id == ApiProviderId.OPENAI_COMPAT }
                when {
                    !cfg.enabled -> "OpenAI / OpenRouter Core is disabled. Enable it inside Data & API Hub first."
                    !cfg.hasPrimaryKey -> "OpenAI / OpenRouter API key is missing. Save your key inside Data & API Hub."
                    else -> null
                }
            }
            AgentHubTask.WEB_SEARCH -> {
                val cfg = _providers.value.first { it.id == ApiProviderId.GOOGLE_SEARCH }
                when {
                    !cfg.enabled -> "Google Custom Search is disabled. Enable it inside Data & API Hub to fetch custom search results."
                    !cfg.hasPrimaryKey || cfg.extraField1Value.isBlank() ->
                        "Google Custom Search requires both an API Key and Search Engine ID (CX). Configure them in Data & API Hub."
                    else -> null
                }
            }
            AgentHubTask.YOUTUBE_LOOKUP -> {
                val cfg = _providers.value.first { it.id == ApiProviderId.YOUTUBE_DATA }
                when {
                    !cfg.enabled -> "YouTube Data API v3 is disabled. Enable it inside Data & API Hub first."
                    !cfg.hasPrimaryKey -> "YouTube Data API v3 key is missing. Add your API key inside Data & API Hub."
                    else -> null
                }
            }
            AgentHubTask.GOOGLE_DRIVE_SYNC -> {
                val cfg = _providers.value.first { it.id == ApiProviderId.GOOGLE_DRIVE }
                when {
                    !cfg.enabled -> "Google Drive API is disabled. Enable it inside Data & API Hub first."
                    !cfg.isConfigured -> "Google Drive OAuth token or Client ID is missing. Configure it inside Data & API Hub."
                    cfg.tokenHealth() == TokenHealth.EXPIRED -> "Google Drive OAuth token is expired. Refresh it inside Data & API Hub."
                    else -> null
                }
            }
            AgentHubTask.META_SOCIAL_POST -> {
                val cfg = _providers.value.first { it.id == ApiProviderId.META_GRAPH }
                when {
                    !cfg.enabled -> "Meta Graph (Facebook & Instagram) is disabled. Enable it inside Data & API Hub first."
                    !cfg.isConfigured -> "Meta Graph credentials (Page ID & Page Access Token) are missing. Configure them inside Data & API Hub."
                    cfg.tokenHealth() == TokenHealth.EXPIRED -> "Meta Page Access Token is expired. Refresh it in Data & API Hub before publishing."
                    else -> null
                }
            }
        }
    }

    override fun buildAgentAvailabilitySummary(): String {
        return _providers.value.joinToString("\n") { cfg ->
            val status = when {
                !cfg.enabled -> "DISABLED"
                !cfg.isConfigured -> "ENABLED_MISSING_KEY"
                cfg.tokenHealth() == TokenHealth.EXPIRED -> "EXPIRED_TOKEN"
                else -> "ACTIVE (${cfg.connectionState.label})"
            }
            "- ${cfg.id.displayName} [${cfg.id.category.label}]: $status"
        }
    }

    fun saveProviderConfig(
        id: ApiProviderId,
        enabled: Boolean,
        newPrimaryKeyOrNull: String?,
        newSecondarySecretOrNull: String?,
        extra1: String,
        extra2: String,
        extra3: String,
        extra4: String,
        backendProxyUrl: String,
        tokenExpiryDays: Int?
    ) {
        if (newPrimaryKeyOrNull != null || newSecondarySecretOrNull != null) {
            vault.saveProviderSecrets(
                id = id,
                primaryKey = newPrimaryKeyOrNull,
                secondarySecret = newSecondarySecretOrNull
            )
        }
        val current = vault.loadProviderConfig(id)
        val expiresAt = when {
            !id.supportsTokenExpiry -> null
            tokenExpiryDays != null && tokenExpiryDays > 0 ->
                System.currentTimeMillis() + tokenExpiryDays.toLong() * DAY_MILLIS
            else -> current.tokenExpiresAtMillis
        }
        val updated = current.copy(
            enabled = enabled,
            extraField1Value = extra1.trim().ifBlank { id.defaultBaseUrl },
            extraField2Value = extra2.trim(),
            extraField3Value = extra3.trim(),
            extraField4Value = extra4.trim(),
            backendProxyUrl = backendProxyUrl.trim(),
            tokenExpiresAtMillis = expiresAt,
            lastStatusMessage = if (current.hasPrimaryKey || current.isConfigured) {
                "Saved securely to Android Keystore vault."
            } else {
                "Settings saved. Add an API key/token to activate."
            }
        )
        vault.saveProviderMeta(updated)
        refreshStateFromVault()
    }

    fun syncGeminiFromLegacySettings(geminiKey: String) {
        val cleaned = geminiKey.trim()
        val current = vault.loadProviderConfig(ApiProviderId.GEMINI)
        if (cleaned.isBlank()) {
            vault.saveProviderSecrets(ApiProviderId.GEMINI, "", null)
            vault.saveProviderMeta(current.copy(enabled = false, connectionState = ApiConnectionState.UNKNOWN))
        } else {
            vault.saveProviderSecrets(ApiProviderId.GEMINI, cleaned, null)
            vault.saveProviderMeta(
                current.copy(
                    enabled = true,
                    lastStatusMessage = "Synced with Gemini key."
                )
            )
        }
        refreshStateFromVault()
    }

    fun setProviderEnabled(id: ApiProviderId, enabled: Boolean) {
        val current = vault.loadProviderConfig(id)
        vault.saveProviderMeta(current.copy(enabled = enabled))
        refreshStateFromVault()
    }

    fun clearProviderSecrets(id: ApiProviderId) {
        vault.clearProviderSecrets(id)
        val current = vault.loadProviderConfig(id)
        vault.saveProviderMeta(
            current.copy(
                enabled = false,
                hasPrimaryKey = false,
                maskedPrimaryKey = "",
                hasSecondarySecret = false,
                maskedSecondarySecret = "",
                connectionState = ApiConnectionState.UNKNOWN,
                lastStatusMessage = "Secrets wiped from encrypted vault.",
                lastTestedAt = "Never"
            )
        )
        if (id == ApiProviderId.META_GRAPH) {
            val resetLink = MetaLinkStatus()
            vault.saveMetaLinkStatus(resetLink)
            _metaLinkStatus.value = resetLink
        }
        refreshStateFromVault()
    }

    fun readSecretForClipboard(id: ApiProviderId, secondary: Boolean = false): String {
        return if (secondary) vault.readSecondarySecret(id) else vault.readPrimarySecret(id)
    }

    suspend fun testConnection(id: ApiProviderId): ApiProviderPublicConfig {
        refreshStateFromVault(mapOf(id to ApiConnectionState.TESTING))
        val cfg = vault.loadProviderConfig(id)
        val primaryKey = vault.readPrimarySecret(id)
        val secondarySecret = vault.readSecondarySecret(id)
        val knownSecrets = vault.readAllStoredSecretsForRedaction()
        val nowStr = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())

        val resultConfig: ApiProviderPublicConfig = when (id) {
            ApiProviderId.GEMINI -> testGemini(cfg, primaryKey, knownSecrets, nowStr)
            ApiProviderId.OPENAI_COMPAT -> testOpenAiCompat(cfg, primaryKey, knownSecrets, nowStr)
            ApiProviderId.GOOGLE_SEARCH -> testGoogleCustomSearch(cfg, primaryKey, knownSecrets, nowStr)
            ApiProviderId.YOUTUBE_DATA -> testYouTubeData(cfg, primaryKey, knownSecrets, nowStr)
            ApiProviderId.GOOGLE_DRIVE -> testGoogleDrive(cfg, primaryKey, knownSecrets, nowStr)
            ApiProviderId.META_GRAPH -> {
                val res = metaGraphHelper.testMetaConnection(
                    appId = cfg.extraField1Value,
                    appSecret = secondarySecret,
                    pageId = cfg.extraField2Value,
                    pageAccessToken = primaryKey,
                    igAccountId = cfg.extraField3Value,
                    webhookVerifyToken = cfg.extraField4Value,
                    proxyUrl = cfg.backendProxyUrl,
                    knownSecrets = knownSecrets
                )
                vault.saveMetaLinkStatus(res.linkStatus)
                _metaLinkStatus.value = res.linkStatus
                cfg.copy(
                    connectionState = res.connectionState,
                    lastStatusMessage = res.statusMessage,
                    lastTestedAt = nowStr,
                    tokenExpiresAtMillis = res.detectedExpiresAtMillis ?: cfg.tokenExpiresAtMillis
                )
            }
        }

        vault.saveProviderMeta(resultConfig)
        refreshStateFromVault()
        return vault.loadProviderConfig(id)
    }

    suspend fun testAllConnections() {
        if (_isTestingAll.value) return
        _isTestingAll.value = true
        try {
            val targets = _providers.value.filter { it.isConfigured || it.enabled }
            for (provider in targets) {
                testConnection(provider.id)
            }
        } finally {
            _isTestingAll.value = false
        }
    }

    private suspend fun testGemini(
        cfg: ApiProviderPublicConfig,
        key: String,
        secrets: Collection<String>,
        nowStr: String
    ): ApiProviderPublicConfig = withContext(Dispatchers.IO) {
        if (key.isBlank()) {
            return@withContext cfg.copy(
                connectionState = ApiConnectionState.INVALID_KEY,
                lastStatusMessage = "Missing Gemini API Key.",
                lastTestedAt = nowStr
            )
        }
        val base = cfg.extraField1Value.ifBlank { ApiProviderId.GEMINI.defaultBaseUrl }.trimEnd('/')
        return@withContext runCatching {
            val req = Request.Builder()
                .url("$base/models?pageSize=20")
                .header("x-goog-api-key", key)
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                when {
                    resp.isSuccessful -> {
                        val count = JSONObject(raw).optJSONArray("models")?.length() ?: 0
                        cfg.copy(
                            connectionState = ApiConnectionState.CONNECTED,
                            lastStatusMessage = "Connected • $count Gemini models available",
                            lastTestedAt = nowStr
                        )
                    }
                    resp.code in listOf(400, 401, 403) -> cfg.copy(
                        connectionState = ApiConnectionState.INVALID_KEY,
                        lastStatusMessage = "Invalid Gemini API key (HTTP ${resp.code}).",
                        lastTestedAt = nowStr
                    )
                    else -> cfg.copy(
                        connectionState = ApiConnectionState.ERROR,
                        lastStatusMessage = "Gemini endpoint returned HTTP ${resp.code}.",
                        lastTestedAt = nowStr
                    )
                }
            }
        }.getOrElse { err ->
            cfg.copy(
                connectionState = ApiConnectionState.ERROR,
                lastStatusMessage = SecureApiVault.redactSecrets(err.message ?: "Network error", secrets),
                lastTestedAt = nowStr
            )
        }
    }

    private suspend fun testOpenAiCompat(
        cfg: ApiProviderPublicConfig,
        key: String,
        secrets: Collection<String>,
        nowStr: String
    ): ApiProviderPublicConfig = withContext(Dispatchers.IO) {
        if (key.isBlank()) {
            return@withContext cfg.copy(
                connectionState = ApiConnectionState.INVALID_KEY,
                lastStatusMessage = "Missing OpenAI / OpenRouter API key.",
                lastTestedAt = nowStr
            )
        }
        val base = cfg.extraField1Value.ifBlank { ApiProviderId.OPENAI_COMPAT.defaultBaseUrl }.trimEnd('/')
        return@withContext runCatching {
            val req = Request.Builder()
                .url("$base/models")
                .header("Authorization", "Bearer $key")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                when {
                    resp.isSuccessful -> {
                        val count = runCatching { JSONObject(raw).optJSONArray("data")?.length() ?: 0 }.getOrDefault(0)
                        cfg.copy(
                            connectionState = ApiConnectionState.CONNECTED,
                            lastStatusMessage = "Connected • $count endpoint models reachable",
                            lastTestedAt = nowStr
                        )
                    }
                    resp.code in listOf(401, 403) -> cfg.copy(
                        connectionState = ApiConnectionState.INVALID_KEY,
                        lastStatusMessage = "Authentication failed (HTTP ${resp.code}).",
                        lastTestedAt = nowStr
                    )
                    else -> cfg.copy(
                        connectionState = ApiConnectionState.ERROR,
                        lastStatusMessage = "Endpoint returned HTTP ${resp.code}.",
                        lastTestedAt = nowStr
                    )
                }
            }
        }.getOrElse { err ->
            cfg.copy(
                connectionState = ApiConnectionState.ERROR,
                lastStatusMessage = SecureApiVault.redactSecrets(err.message ?: "Network error", secrets),
                lastTestedAt = nowStr
            )
        }
    }

    private suspend fun testGoogleCustomSearch(
        cfg: ApiProviderPublicConfig,
        key: String,
        secrets: Collection<String>,
        nowStr: String
    ): ApiProviderPublicConfig = withContext(Dispatchers.IO) {
        if (key.isBlank()) {
            return@withContext cfg.copy(
                connectionState = ApiConnectionState.INVALID_KEY,
                lastStatusMessage = "Missing Custom Search API Key.",
                lastTestedAt = nowStr
            )
        }
        val cx = cfg.extraField1Value.trim()
        if (cx.isBlank()) {
            return@withContext cfg.copy(
                connectionState = ApiConnectionState.ERROR,
                lastStatusMessage = "Search Engine ID (CX) is required.",
                lastTestedAt = nowStr
            )
        }
        return@withContext runCatching {
            val req = Request.Builder()
                .url("https://www.googleapis.com/customsearch/v1?cx=${URLEncoder.encode(cx, "UTF-8")}&q=android&num=1")
                .header("X-Goog-Api-Key", key)
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                when {
                    resp.isSuccessful -> cfg.copy(
                        connectionState = ApiConnectionState.CONNECTED,
                        lastStatusMessage = "Connected • Custom Search JSON API ready",
                        lastTestedAt = nowStr
                    )
                    resp.code in listOf(400, 401, 403) -> cfg.copy(
                        connectionState = ApiConnectionState.INVALID_KEY,
                        lastStatusMessage = "Invalid Search API key or CX ID (HTTP ${resp.code}).",
                        lastTestedAt = nowStr
                    )
                    else -> cfg.copy(
                        connectionState = ApiConnectionState.ERROR,
                        lastStatusMessage = "Search API returned HTTP ${resp.code}.",
                        lastTestedAt = nowStr
                    )
                }
            }
        }.getOrElse { err ->
            cfg.copy(
                connectionState = ApiConnectionState.ERROR,
                lastStatusMessage = SecureApiVault.redactSecrets(err.message ?: "Network error", secrets),
                lastTestedAt = nowStr
            )
        }
    }

    private suspend fun testYouTubeData(
        cfg: ApiProviderPublicConfig,
        key: String,
        secrets: Collection<String>,
        nowStr: String
    ): ApiProviderPublicConfig = withContext(Dispatchers.IO) {
        if (key.isBlank()) {
            return@withContext cfg.copy(
                connectionState = ApiConnectionState.INVALID_KEY,
                lastStatusMessage = "Missing YouTube Data API v3 Key.",
                lastTestedAt = nowStr
            )
        }
        return@withContext runCatching {
            val req = Request.Builder()
                .url("https://www.googleapis.com/youtube/v3/videos?part=id&chart=mostPopular&maxResults=1")
                .header("X-Goog-Api-Key", key)
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                when {
                    resp.isSuccessful -> cfg.copy(
                        connectionState = ApiConnectionState.CONNECTED,
                        lastStatusMessage = "Connected • YouTube Data API v3 operational",
                        lastTestedAt = nowStr
                    )
                    resp.code in listOf(400, 401, 403) -> cfg.copy(
                        connectionState = ApiConnectionState.INVALID_KEY,
                        lastStatusMessage = "Invalid YouTube API key or quota disabled (HTTP ${resp.code}).",
                        lastTestedAt = nowStr
                    )
                    else -> cfg.copy(
                        connectionState = ApiConnectionState.ERROR,
                        lastStatusMessage = "YouTube API returned HTTP ${resp.code}.",
                        lastTestedAt = nowStr
                    )
                }
            }
        }.getOrElse { err ->
            cfg.copy(
                connectionState = ApiConnectionState.ERROR,
                lastStatusMessage = SecureApiVault.redactSecrets(err.message ?: "Network error", secrets),
                lastTestedAt = nowStr
            )
        }
    }

    private suspend fun testGoogleDrive(
        cfg: ApiProviderPublicConfig,
        token: String,
        secrets: Collection<String>,
        nowStr: String
    ): ApiProviderPublicConfig = withContext(Dispatchers.IO) {
        if (token.isBlank()) {
            val hasClientId = cfg.extraField1Value.isNotBlank()
            return@withContext cfg.copy(
                connectionState = if (hasClientId) ApiConnectionState.UNKNOWN else ApiConnectionState.INVALID_KEY,
                lastStatusMessage = if (hasClientId) {
                    "OAuth Client ID saved — paste an OAuth Access Token to test live Drive sync."
                } else {
                    "Missing Google Drive OAuth Access Token and Client ID."
                },
                lastTestedAt = nowStr
            )
        }
        return@withContext runCatching {
            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/about?fields=user(displayName,emailAddress)")
                .header("Authorization", "Bearer $token")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                when {
                    resp.isSuccessful -> {
                        val user = runCatching { JSONObject(raw).optJSONObject("user")?.optString("displayName") }.getOrNull().orEmpty()
                        cfg.copy(
                            connectionState = ApiConnectionState.CONNECTED,
                            lastStatusMessage = "Connected${if (user.isNotBlank()) " • $user" else " • Drive API ready"}",
                            lastTestedAt = nowStr
                        )
                    }
                    resp.code in listOf(401, 403) -> cfg.copy(
                        connectionState = ApiConnectionState.INVALID_KEY,
                        lastStatusMessage = "Drive OAuth token invalid or expired (HTTP ${resp.code}).",
                        lastTestedAt = nowStr
                    )
                    else -> cfg.copy(
                        connectionState = ApiConnectionState.ERROR,
                        lastStatusMessage = "Drive API returned HTTP ${resp.code}.",
                        lastTestedAt = nowStr
                    )
                }
            }
        }.getOrElse { err ->
            cfg.copy(
                connectionState = ApiConnectionState.ERROR,
                lastStatusMessage = SecureApiVault.redactSecrets(err.message ?: "Network error", secrets),
                lastTestedAt = nowStr
            )
        }
    }

    // ==================== AI AGENT LIVE TASK EXECUTION HOOKS ====================

    suspend fun executeCustomSearch(query: String): Result<List<SearchIntelCard>> = withContext(Dispatchers.IO) {
        val guidance = checkTaskReadiness(AgentHubTask.WEB_SEARCH)
        if (guidance != null) return@withContext Result.failure(IllegalStateException(guidance))

        val cfg = _providers.value.first { it.id == ApiProviderId.GOOGLE_SEARCH }
        val key = vault.readPrimarySecret(ApiProviderId.GOOGLE_SEARCH)
        val cx = cfg.extraField1Value.trim()
        val secrets = vault.readAllStoredSecretsForRedaction()

        runCatching {
            val req = Request.Builder()
                .url("https://www.googleapis.com/customsearch/v1?cx=${URLEncoder.encode(cx, "UTF-8")}&q=${URLEncoder.encode(query, "UTF-8")}&num=4")
                .header("X-Goog-Api-Key", key)
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("Custom Search failed (HTTP ${resp.code}). Verify key in Data & API Hub.")
                }
                val items = JSONObject(raw).optJSONArray("items") ?: JSONArray()
                buildList {
                    for (i in 0 until items.length()) {
                        val item = items.optJSONObject(i) ?: continue
                        val url = item.optString("link")
                        val domain = item.optString("displayLink").ifBlank { "Google Search" }
                        add(
                            SearchIntelCard(
                                title = item.optString("title", "Result"),
                                bullets = listOf(item.optString("snippet", "").take(160)).filter { it.isNotBlank() },
                                sourceUrl = url,
                                sourceDomain = domain,
                                credibilityBadge = "GOOGLE SEARCH API"
                            )
                        )
                    }
                }
            }
        }.recoverCatching { err ->
            throw IllegalStateException(SecureApiVault.redactSecrets(err.message ?: "Search failed", secrets))
        }
    }

    suspend fun executeYouTubeLookup(query: String): Result<List<SearchIntelCard>> = withContext(Dispatchers.IO) {
        val guidance = checkTaskReadiness(AgentHubTask.YOUTUBE_LOOKUP)
        if (guidance != null) return@withContext Result.failure(IllegalStateException(guidance))

        val key = vault.readPrimarySecret(ApiProviderId.YOUTUBE_DATA)
        val secrets = vault.readAllStoredSecretsForRedaction()

        runCatching {
            val req = Request.Builder()
                .url("https://www.googleapis.com/youtube/v3/search?part=snippet&type=video&maxResults=4&q=${URLEncoder.encode(query, "UTF-8")}")
                .header("X-Goog-Api-Key", key)
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("YouTube Data API lookup failed (HTTP ${resp.code}). Check your key in Data & API Hub.")
                }
                val items = JSONObject(raw).optJSONArray("items") ?: JSONArray()
                buildList {
                    for (i in 0 until items.length()) {
                        val item = items.optJSONObject(i) ?: continue
                        val videoId = item.optJSONObject("id")?.optString("videoId").orEmpty()
                        val snippet = item.optJSONObject("snippet") ?: continue
                        val thumb = snippet.optJSONObject("thumbnails")?.optJSONObject("high")?.optString("url")?.takeIf { it.isNotBlank() }
                        val channel = snippet.optString("channelTitle").ifBlank { "YouTube" }
                        val desc = snippet.optString("description").take(110)
                        add(
                            SearchIntelCard(
                                title = snippet.optString("title", "YouTube Video"),
                                bullets = listOfNotNull(
                                    "Channel: $channel",
                                    desc.takeIf { it.isNotBlank() }
                                ),
                                imageUrl = thumb,
                                sourceUrl = if (videoId.isNotBlank()) "https://www.youtube.com/watch?v=$videoId" else "https://www.youtube.com",
                                sourceDomain = "youtube.com",
                                credibilityBadge = "YOUTUBE DATA v3"
                            )
                        )
                    }
                }
            }
        }.recoverCatching { err ->
            throw IllegalStateException(SecureApiVault.redactSecrets(err.message ?: "YouTube lookup failed", secrets))
        }
    }

    suspend fun executeOpenAiCompatChat(
        systemPrompt: String,
        history: List<Pair<String, String>>,
        userPrompt: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val guidance = checkTaskReadiness(AgentHubTask.OPENAI_COMPAT_CHAT)
        if (guidance != null) return@withContext Result.failure(IllegalStateException(guidance))

        val cfg = _providers.value.first { it.id == ApiProviderId.OPENAI_COMPAT }
        val key = vault.readPrimarySecret(ApiProviderId.OPENAI_COMPAT)
        val base = cfg.extraField1Value.ifBlank { ApiProviderId.OPENAI_COMPAT.defaultBaseUrl }.trimEnd('/')
        val model = cfg.extraField2Value.ifBlank { "openai/gpt-4o-mini" }
        val secrets = vault.readAllStoredSecretsForRedaction()

        runCatching {
            val msgs = JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                history.takeLast(12).forEach { (role, text) ->
                    put(JSONObject().apply {
                        put("role", if (role == "model") "assistant" else "user")
                        put("content", text)
                    })
                }
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", userPrompt)
                })
            }
            val body = JSONObject().apply {
                put("model", model)
                put("messages", msgs)
                put("temperature", 0.7)
            }
            val req = Request.Builder()
                .url("$base/chat/completions")
                .header("Authorization", "Bearer $key")
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("OpenAI/OpenRouter endpoint returned HTTP ${resp.code}.")
                }
                val content = JSONObject(raw)
                    .optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    ?.trim()
                    .orEmpty()
                if (content.isBlank()) error("Empty completion returned.")
                content
            }
        }.recoverCatching { err ->
            throw IllegalStateException(SecureApiVault.redactSecrets(err.message ?: "Chat completion failed", secrets))
        }
    }

    // ==================== SOCIAL MANAGER DRAFTS, PAYLOAD TEST & PUBLISH ====================

    fun saveSocialDraft(draft: SocialPostDraft): SocialPostDraft {
        val nowStr = SimpleDateFormat("MMM dd HH:mm", Locale.US).format(Date())
        val finalized = draft.copy(
            updatedAt = nowStr,
            statusLabel = if (draft.statusLabel.isBlank()) "DRAFT" else draft.statusLabel
        )
        val updated = (_drafts.value.filterNot { it.id == finalized.id } + finalized)
            .sortedByDescending { it.id == finalized.id }
        vault.saveSocialDrafts(updated)
        _drafts.value = updated
        recordSocialActivity(
            platform = finalized.platform.label,
            action = "Save Draft",
            isSuccess = true,
            summary = "Saved draft (${finalized.caption.take(40)}${if (finalized.caption.length > 40) "…" else ""})"
        )
        return finalized
    }

    fun deleteSocialDraft(draftId: String) {
        val updated = _drafts.value.filterNot { it.id == draftId }
        vault.saveSocialDrafts(updated)
        _drafts.value = updated
    }

    fun testSocialPayload(draft: SocialPostDraft): Pair<Boolean, String> {
        val guidance = checkTaskReadiness(AgentHubTask.META_SOCIAL_POST)
        if (guidance != null) {
            recordSocialActivity(
                platform = draft.platform.label,
                action = "Test Payload",
                isSuccess = false,
                summary = guidance
            )
            return false to guidance
        }
        val meta = _providers.value.first { it.id == ApiProviderId.META_GRAPH }
        val (ok, preview) = metaGraphHelper.buildPayloadPreview(
            draft = draft,
            pageId = meta.extraField2Value,
            igAccountId = meta.extraField3Value,
            proxyUrl = meta.backendProxyUrl
        )
        recordSocialActivity(
            platform = draft.platform.label,
            action = "Test Payload",
            isSuccess = ok,
            summary = if (ok) "Payload validated cleanly for Meta Graph v21.0." else preview.lines().take(3).joinToString(" ")
        )
        return ok to preview
    }

    suspend fun publishSocialDraft(draft: SocialPostDraft): MetaPublishOutcome {
        val guidance = checkTaskReadiness(AgentHubTask.META_SOCIAL_POST)
        if (guidance != null) {
            recordSocialActivity(
                platform = draft.platform.label,
                action = "Publish Now",
                isSuccess = false,
                summary = guidance
            )
            return MetaPublishOutcome(isSuccess = false, statusLabel = "NOT ARMED", summary = guidance)
        }
        val meta = _providers.value.first { it.id == ApiProviderId.META_GRAPH }
        val pageToken = vault.readPrimarySecret(ApiProviderId.META_GRAPH)
        val secrets = vault.readAllStoredSecretsForRedaction()

        val outcome = metaGraphHelper.publishPost(
            draft = draft,
            pageId = meta.extraField2Value,
            pageAccessToken = pageToken,
            igAccountId = meta.extraField3Value,
            proxyUrl = meta.backendProxyUrl,
            knownSecrets = secrets
        )
        val updatedDraft = draft.copy(
            statusLabel = outcome.statusLabel,
            updatedAt = SimpleDateFormat("MMM dd HH:mm", Locale.US).format(Date())
        )
        val nextDrafts = listOf(updatedDraft) + _drafts.value.filterNot { it.id == updatedDraft.id }
        vault.saveSocialDrafts(nextDrafts)
        _drafts.value = nextDrafts

        recordSocialActivity(
            platform = draft.platform.label,
            action = "Publish Now",
            isSuccess = outcome.isSuccess,
            summary = outcome.summary
        )
        return outcome
    }

    private fun recordSocialActivity(
        platform: String,
        action: String,
        isSuccess: Boolean,
        summary: String
    ) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val entry = SocialActivityLogEntry(
            timestamp = ts,
            platform = platform,
            action = action,
            isSuccess = isSuccess,
            summary = SecureApiVault.redactSecrets(summary, vault.readAllStoredSecretsForRedaction())
        )
        val next = listOf(entry) + _activityLogs.value.take(39)
        vault.saveSocialActivityLogs(next)
        _activityLogs.value = next
    }

    companion object {
        private const val DAY_MILLIS = 24L * 60L * 60L * 1000L
    }
}
