package com.example.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class MetaConnectionCheckResult(
    val connectionState: ApiConnectionState,
    val statusMessage: String,
    val linkStatus: MetaLinkStatus,
    val detectedExpiresAtMillis: Long? = null
)

data class MetaPublishOutcome(
    val isSuccess: Boolean,
    val statusLabel: String,
    val summary: String,
    val postIds: List<String> = emptyList()
)

/**
 * Meta Graph API v21.0 integration helper for Facebook Page & Instagram Business management.
 * Supports direct Graph API calls with Bearer headers AND optional Backend Vault/Proxy forwarding.
 */
class MetaGraphHelper(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun testMetaConnection(
        appId: String,
        appSecret: String,
        pageId: String,
        pageAccessToken: String,
        igAccountId: String,
        webhookVerifyToken: String,
        proxyUrl: String,
        knownSecrets: Collection<String>
    ): MetaConnectionCheckResult = withContext(Dispatchers.IO) {
        val nowLabel = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val secrets = knownSecrets + listOfNotNull(
            pageAccessToken.takeIf { it.isNotBlank() },
            appSecret.takeIf { it.isNotBlank() },
            webhookVerifyToken.takeIf { it.isNotBlank() }
        )

        if (proxyUrl.isNotBlank()) {
            // BACKEND PROXY HOOK:
            // When your backend vault/proxy is configured, delegate token validation to:
            // POST {proxyUrl}/meta/verify-connection with { appId, pageId, igAccountId }
            val proxyResult = runCatching {
                val payload = JSONObject().apply {
                    put("appId", appId)
                    put("pageId", pageId)
                    put("igAccountId", igAccountId)
                    put("hasWebhookToken", webhookVerifyToken.isNotBlank())
                }
                val req = Request.Builder()
                    .url("${proxyUrl.trimEnd('/')}/meta/verify-connection")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
                http.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        val obj = runCatching { JSONObject(raw) }.getOrNull()
                        val fbName = obj?.optString("facebookPageName", pageId.ifBlank { "Proxy Page" }) ?: "Proxy Page"
                        val igName = obj?.optString("instagramHandle", igAccountId.ifBlank { "Proxy IG" }) ?: "Proxy IG"
                        MetaConnectionCheckResult(
                            connectionState = ApiConnectionState.CONNECTED,
                            statusMessage = "Connected via Backend Vault Proxy ($fbName)",
                            linkStatus = MetaLinkStatus(
                                facebookConnected = pageId.isNotBlank(),
                                facebookPageName = fbName,
                                instagramConnected = igAccountId.isNotBlank(),
                                instagramHandle = igName,
                                tokenRefreshReminder = "Managed via Backend Vault Proxy.",
                                lastCheckedAt = nowLabel
                            )
                        )
                    } else {
                        MetaConnectionCheckResult(
                            connectionState = ApiConnectionState.ERROR,
                            statusMessage = "Proxy returned HTTP ${resp.code}",
                            linkStatus = MetaLinkStatus(
                                tokenRefreshReminder = "Check backend proxy health.",
                                lastCheckedAt = nowLabel
                            )
                        )
                    }
                }
            }
            return@withContext proxyResult.getOrElse { err ->
                MetaConnectionCheckResult(
                    connectionState = ApiConnectionState.ERROR,
                    statusMessage = SecureApiVault.redactSecrets(err.message ?: "Proxy connection failed", secrets),
                    linkStatus = MetaLinkStatus(lastCheckedAt = nowLabel)
                )
            }
        }

        if (pageAccessToken.isBlank()) {
            return@withContext MetaConnectionCheckResult(
                connectionState = ApiConnectionState.INVALID_KEY,
                statusMessage = "Missing Facebook Page Access Token.",
                linkStatus = MetaLinkStatus(
                    tokenRefreshReminder = "Add Page Access Token & Page ID, then tap Save Securely.",
                    lastCheckedAt = nowLabel
                )
            )
        }

        if (pageId.isBlank()) {
            return@withContext MetaConnectionCheckResult(
                connectionState = ApiConnectionState.ERROR,
                statusMessage = "Missing Facebook Page ID.",
                linkStatus = MetaLinkStatus(
                    tokenRefreshReminder = "Enter your Facebook Page ID to link Page posting.",
                    lastCheckedAt = nowLabel
                )
            )
        }

        try {
            // 1. Validate Facebook Page node
            val fbReq = Request.Builder()
                .url("$GRAPH_BASE/${encodePath(pageId)}?fields=id,name")
                .header("Authorization", "Bearer $pageAccessToken")
                .get()
                .build()

            var fbConnected = false
            var fbPageName = "Unverified"
            var fbErrorMsg = ""
            var fbErrorCode = 0

            http.newCall(fbReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                fbErrorCode = resp.code
                if (resp.isSuccessful) {
                    val obj = JSONObject(body)
                    fbConnected = obj.optString("id").isNotBlank()
                    fbPageName = obj.optString("name", "Page ${obj.optString("id")}")
                } else {
                    fbErrorMsg = extractGraphErrorMessage(body, resp.code, secrets)
                }
            }

            if (!fbConnected) {
                val state = if (fbErrorCode == 400 || fbErrorCode == 401 || fbErrorCode == 403) {
                    ApiConnectionState.INVALID_KEY
                } else {
                    ApiConnectionState.ERROR
                }
                return@withContext MetaConnectionCheckResult(
                    connectionState = state,
                    statusMessage = fbErrorMsg.ifBlank { "Invalid Page token or Page ID." },
                    linkStatus = MetaLinkStatus(
                        facebookConnected = false,
                        facebookPageName = "Disconnected",
                        instagramConnected = false,
                        instagramHandle = "Unavailable",
                        tokenRefreshReminder = "Check Page Access Token permissions (pages_manage_posts, pages_read_engagement).",
                        lastCheckedAt = nowLabel
                    )
                )
            }

            // 2. Validate Instagram Business Account if provided
            var igConnected = false
            var igHandle = if (igAccountId.isBlank()) "No IG ID configured" else "Unverified"
            if (igAccountId.isNotBlank()) {
                val igReq = Request.Builder()
                    .url("$GRAPH_BASE/${encodePath(igAccountId)}?fields=id,username")
                    .header("Authorization", "Bearer $pageAccessToken")
                    .get()
                    .build()
                http.newCall(igReq).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        val obj = JSONObject(body)
                        igConnected = obj.optString("id").isNotBlank()
                        val uname = obj.optString("username")
                        igHandle = if (uname.isNotBlank()) "@$uname" else "IG ${obj.optString("id")}"
                    } else {
                        igHandle = extractGraphErrorMessage(body, resp.code, secrets)
                    }
                }
            }

            // 3. Optional /debug_token check if Meta App ID & App Secret are both configured
            var detectedExpiryMillis: Long? = null
            var refreshReminder = if (appId.isBlank() || appSecret.isBlank()) {
                "Add Meta App ID & App Secret to inspect exact long-lived token expiry."
            } else {
                "Token active."
            }
            if (appId.isNotBlank() && appSecret.isNotBlank()) {
                val debugReq = Request.Builder()
                    .url("$GRAPH_BASE/debug_token?input_token=${URLEncoder.encode(pageAccessToken, "UTF-8")}")
                    .header("Authorization", "Bearer $appId|$appSecret")
                    .get()
                    .build()
                runCatching {
                    http.newCall(debugReq).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        if (resp.isSuccessful) {
                            val data = JSONObject(body).optJSONObject("data")
                            if (data != null) {
                                val expiresAtSec = data.optLong("expires_at", 0L)
                                val dataExpSec = data.optLong("data_access_expires_at", 0L)
                                val chosenSec = when {
                                    expiresAtSec > 0L -> expiresAtSec
                                    dataExpSec > 0L -> dataExpSec
                                    else -> 0L
                                }
                                if (chosenSec > 0L) {
                                    val expMs = chosenSec * 1000L
                                    detectedExpiryMillis = expMs
                                    val daysLeft = ((expMs - System.currentTimeMillis()) / DAY_MILLIS)
                                    refreshReminder = when {
                                        daysLeft <= 0L -> "Token expired — generate a fresh long-lived token now."
                                        daysLeft <= 7L -> "Token expires in $daysLeft day(s) — exchange for a 60-day long-lived token soon."
                                        else -> "Long-lived token valid (~$daysLeft days remaining)."
                                    }
                                } else {
                                    refreshReminder = "Never-expiring Page Access Token verified."
                                }
                            }
                        }
                    }
                }
            }

            val webhookNote = if (webhookVerifyToken.isNotBlank()) " • Webhook armed" else ""
            val summary = buildString {
                append("FB: $fbPageName")
                if (igAccountId.isNotBlank()) {
                    append(if (igConnected) " • IG: $igHandle" else " • IG check failed")
                }
                append(webhookNote)
            }

            MetaConnectionCheckResult(
                connectionState = ApiConnectionState.CONNECTED,
                statusMessage = summary,
                linkStatus = MetaLinkStatus(
                    facebookConnected = fbConnected,
                    facebookPageName = fbPageName,
                    instagramConnected = igConnected,
                    instagramHandle = igHandle,
                    tokenRefreshReminder = refreshReminder,
                    lastCheckedAt = nowLabel
                ),
                detectedExpiresAtMillis = detectedExpiryMillis
            )
        } catch (err: Exception) {
            MetaConnectionCheckResult(
                connectionState = ApiConnectionState.ERROR,
                statusMessage = SecureApiVault.redactSecrets(err.message ?: "Network failure contacting Meta Graph API", secrets),
                linkStatus = MetaLinkStatus(
                    tokenRefreshReminder = "Verify internet connection and Meta Graph credentials.",
                    lastCheckedAt = nowLabel
                )
            )
        }
    }

    fun buildPayloadPreview(
        draft: SocialPostDraft,
        pageId: String,
        igAccountId: String,
        proxyUrl: String
    ): Pair<Boolean, String> {
        val caption = draft.caption.trim()
        val imageUrl = draft.publicImageUrl.trim()
        val issues = mutableListOf<String>()

        if (caption.isBlank() && imageUrl.isBlank()) {
            issues += "Caption or image URL is required."
        }

        val root = JSONObject()
        if (draft.platform == SocialTargetPlatform.FACEBOOK || draft.platform == SocialTargetPlatform.BOTH) {
            if (pageId.isBlank()) {
                issues += "Facebook Page ID is missing in Data & API Hub."
            }
            val fbObj = JSONObject().apply {
                put("endpoint", "/v21.0/${pageId.ifBlank { "{page_id}" }}/${if (imageUrl.isNotBlank()) "photos" else "feed"}")
                if (imageUrl.isNotBlank()) {
                    put("url", imageUrl)
                    put("caption", caption)
                } else {
                    put("message", caption)
                }
            }
            root.put("facebook", fbObj)
        }

        if (draft.platform == SocialTargetPlatform.INSTAGRAM || draft.platform == SocialTargetPlatform.BOTH) {
            if (igAccountId.isBlank()) {
                issues += "Instagram Business Account ID is missing in Data & API Hub."
            }
            if (imageUrl.isBlank() && proxyUrl.isBlank()) {
                issues += if (draft.localMediaUriString.isNotBlank()) {
                    "Instagram Graph API requires a public HTTPS Image URL (or Backend Proxy upload) instead of a local device URI."
                } else {
                    "Instagram Graph API requires a public HTTPS Image URL to create a media container."
                }
            } else if (imageUrl.isNotBlank() && !imageUrl.startsWith("https://", ignoreCase = true)) {
                issues += "Instagram Image URL must start with https://"
            }
            val igObj = JSONObject().apply {
                put("step1_container", "/v21.0/${igAccountId.ifBlank { "{ig_user_id}" }}/media")
                put("image_url", imageUrl.ifBlank { "(pending proxy upload)" })
                put("caption", caption)
                put("step2_publish", "/v21.0/${igAccountId.ifBlank { "{ig_user_id}" }}/media_publish")
            }
            root.put("instagram", igObj)
        }

        val ok = issues.isEmpty()
        val body = buildString {
            if (!ok) {
                appendLine("Validation Issues:")
                issues.forEach { appendLine("• $it") }
                appendLine()
            } else {
                appendLine("Payload Validated Ready for Meta Graph v21.0:")
            }
            append(root.toString(2).replace("\\/", "/"))
        }
        return ok to body
    }

    suspend fun publishPost(
        draft: SocialPostDraft,
        pageId: String,
        pageAccessToken: String,
        igAccountId: String,
        proxyUrl: String,
        knownSecrets: Collection<String>
    ): MetaPublishOutcome = withContext(Dispatchers.IO) {
        val secrets = knownSecrets + listOfNotNull(pageAccessToken.takeIf { it.isNotBlank() })
        val (valid, previewOrError) = buildPayloadPreview(draft, pageId, igAccountId, proxyUrl)
        if (!valid) {
            return@withContext MetaPublishOutcome(
                isSuccess = false,
                statusLabel = "VALIDATION FAILED",
                summary = previewOrError.lines().take(4).joinToString(" ")
            )
        }

        if (proxyUrl.isNotBlank()) {
            // BACKEND PROXY HOOK:
            // When Backend Proxy URL is set, POST structured publish payload without exposing Meta App Secret to client.
            return@withContext runCatching {
                val payload = JSONObject().apply {
                    put("platform", draft.platform.name)
                    put("caption", draft.caption.trim())
                    put("publicImageUrl", draft.publicImageUrl.trim())
                    put("pageId", pageId)
                    put("igAccountId", igAccountId)
                }
                val req = Request.Builder()
                    .url("${proxyUrl.trimEnd('/')}/meta/publish")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
                http.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        MetaPublishOutcome(
                            isSuccess = true,
                            statusLabel = "PUBLISHED (PROXY)",
                            summary = "Published via backend vault proxy (${resp.code})."
                        )
                    } else {
                        MetaPublishOutcome(
                            isSuccess = false,
                            statusLabel = "PROXY ERROR",
                            summary = SecureApiVault.redactSecrets("Proxy HTTP ${resp.code}: ${raw.take(120)}", secrets)
                        )
                    }
                }
            }.getOrElse { err ->
                MetaPublishOutcome(
                    isSuccess = false,
                    statusLabel = "PROXY ERROR",
                    summary = SecureApiVault.redactSecrets(err.message ?: "Proxy publish failed", secrets)
                )
            }
        }

        if (pageAccessToken.isBlank()) {
            return@withContext MetaPublishOutcome(
                isSuccess = false,
                statusLabel = "MISSING TOKEN",
                summary = "Add Facebook Page Access Token in Data & API Hub first."
            )
        }

        val results = mutableListOf<String>()
        val postIds = mutableListOf<String>()
        var allOk = true

        // Facebook Publish
        if (draft.platform == SocialTargetPlatform.FACEBOOK || draft.platform == SocialTargetPlatform.BOTH) {
            val imageUrl = draft.publicImageUrl.trim()
            val endpoint = if (imageUrl.isNotBlank()) "photos" else "feed"
            val bodyJson = JSONObject().apply {
                if (imageUrl.isNotBlank()) {
                    put("url", imageUrl)
                    put("caption", draft.caption.trim())
                } else {
                    put("message", draft.caption.trim())
                }
            }
            val fbReq = Request.Builder()
                .url("$GRAPH_BASE/${encodePath(pageId)}/$endpoint")
                .header("Authorization", "Bearer $pageAccessToken")
                .post(bodyJson.toString().toRequestBody(jsonMediaType))
                .build()
            runCatching {
                http.newCall(fbReq).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        val id = runCatching { JSONObject(raw).optString("id") }.getOrDefault("")
                        if (id.isNotBlank()) postIds += id
                        results += "FB published${if (id.isNotBlank()) " (#$id)" else ""}"
                    } else {
                        allOk = false
                        results += "FB error: ${extractGraphErrorMessage(raw, resp.code, secrets)}"
                    }
                }
            }.onFailure { err ->
                allOk = false
                results += "FB error: ${SecureApiVault.redactSecrets(err.message ?: "Network error", secrets)}"
            }
        }

        // Instagram 2-step Container Publish
        if (draft.platform == SocialTargetPlatform.INSTAGRAM || draft.platform == SocialTargetPlatform.BOTH) {
            val imageUrl = draft.publicImageUrl.trim()
            val createBody = JSONObject().apply {
                put("image_url", imageUrl)
                put("caption", draft.caption.trim())
            }
            val createReq = Request.Builder()
                .url("$GRAPH_BASE/${encodePath(igAccountId)}/media")
                .header("Authorization", "Bearer $pageAccessToken")
                .post(createBody.toString().toRequestBody(jsonMediaType))
                .build()

            var creationId = ""
            runCatching {
                http.newCall(createReq).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        creationId = runCatching { JSONObject(raw).optString("id") }.getOrDefault("")
                    } else {
                        allOk = false
                        results += "IG container error: ${extractGraphErrorMessage(raw, resp.code, secrets)}"
                    }
                }
            }.onFailure { err ->
                allOk = false
                results += "IG container error: ${SecureApiVault.redactSecrets(err.message ?: "Network error", secrets)}"
            }

            if (creationId.isNotBlank()) {
                val publishBody = JSONObject().apply { put("creation_id", creationId) }
                val publishReq = Request.Builder()
                    .url("$GRAPH_BASE/${encodePath(igAccountId)}/media_publish")
                    .header("Authorization", "Bearer $pageAccessToken")
                    .post(publishBody.toString().toRequestBody(jsonMediaType))
                    .build()
                runCatching {
                    http.newCall(publishReq).execute().use { resp ->
                        val raw = resp.body?.string().orEmpty()
                        if (resp.isSuccessful) {
                            val id = runCatching { JSONObject(raw).optString("id") }.getOrDefault("")
                            if (id.isNotBlank()) postIds += id
                            results += "IG published${if (id.isNotBlank()) " (#$id)" else ""}"
                        } else {
                            allOk = false
                            results += "IG publish error: ${extractGraphErrorMessage(raw, resp.code, secrets)}"
                        }
                    }
                }.onFailure { err ->
                    allOk = false
                    results += "IG publish error: ${SecureApiVault.redactSecrets(err.message ?: "Network error", secrets)}"
                }
            }
        }

        MetaPublishOutcome(
            isSuccess = allOk,
            statusLabel = if (allOk) "PUBLISHED" else "FAILED",
            summary = results.joinToString(" • ").ifBlank { "No response received." },
            postIds = postIds
        )
    }

    private fun extractGraphErrorMessage(body: String, httpCode: Int, secrets: Collection<String>): String {
        val parsed = runCatching {
            val errObj = JSONObject(body).optJSONObject("error")
            errObj?.optString("message")?.takeIf { it.isNotBlank() }
        }.getOrNull()
        val msg = parsed ?: "HTTP $httpCode from Meta Graph API"
        return SecureApiVault.redactSecrets(msg, secrets)
    }

    private fun encodePath(segment: String): String =
        URLEncoder.encode(segment.trim(), "UTF-8").replace("+", "%20")

    companion object {
        private const val GRAPH_BASE = "https://graph.facebook.com/v21.0"
        private const val DAY_MILLIS = 24L * 60L * 60L * 1000L
    }
}
