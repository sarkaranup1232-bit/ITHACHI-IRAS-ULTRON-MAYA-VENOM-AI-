package com.example.core

import java.util.UUID

enum class ApiProviderCategory(val label: String) {
    AI_CORE("AI Core"),
    DATA_SEARCH("Data/Search"),
    VIDEO("Video"),
    STORAGE("Storage"),
    SOCIAL_MEDIA("Social Media")
}

enum class ApiProviderId(
    val displayName: String,
    val subtitle: String,
    val category: ApiProviderCategory,
    val primaryKeyLabel: String,
    val primaryKeyPlaceholder: String,
    val secondarySecretLabel: String? = null,
    val extraField1Label: String? = null,
    val extraField1Placeholder: String = "",
    val extraField2Label: String? = null,
    val extraField2Placeholder: String = "",
    val extraField3Label: String? = null,
    val extraField3Placeholder: String = "",
    val extraField4Label: String? = null,
    val extraField4Placeholder: String = "",
    val defaultBaseUrl: String = "",
    val supportsTokenExpiry: Boolean = false
) {
    GEMINI(
        displayName = "Gemini API",
        subtitle = "LLM / AI Agent Core & Live Google Search Grounding",
        category = ApiProviderCategory.AI_CORE,
        primaryKeyLabel = "Gemini API Key",
        primaryKeyPlaceholder = "AIzaSy...",
        extraField1Label = "Endpoint Base URL (Optional)",
        extraField1Placeholder = "https://generativelanguage.googleapis.com/v1beta",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        supportsTokenExpiry = false
    ),
    OPENAI_COMPAT(
        displayName = "OpenAI / OpenRouter Core",
        subtitle = "Custom OpenAI-Compatible Endpoint & Multi-Model Router",
        category = ApiProviderCategory.AI_CORE,
        primaryKeyLabel = "API Key / Bearer Token",
        primaryKeyPlaceholder = "sk-or-v1-... or sk-...",
        extraField1Label = "Base URL",
        extraField1Placeholder = "https://openrouter.ai/api/v1",
        extraField2Label = "Preferred Model ID",
        extraField2Placeholder = "openai/gpt-4o-mini",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        supportsTokenExpiry = false
    ),
    GOOGLE_SEARCH(
        displayName = "Google Custom Search",
        subtitle = "Search & Live Facts JSON API",
        category = ApiProviderCategory.DATA_SEARCH,
        primaryKeyLabel = "Custom Search API Key",
        primaryKeyPlaceholder = "AIzaSy...",
        extraField1Label = "Search Engine ID (CX)",
        extraField1Placeholder = "e.g. 017576662512468239146:omuauf_lfve",
        supportsTokenExpiry = false
    ),
    YOUTUBE_DATA(
        displayName = "YouTube Data API v3",
        subtitle = "Video, Channel Analytics & Creator Search",
        category = ApiProviderCategory.VIDEO,
        primaryKeyLabel = "YouTube Data API Key",
        primaryKeyPlaceholder = "AIzaSy...",
        extraField1Label = "Default Channel ID (Optional)",
        extraField1Placeholder = "UC...",
        supportsTokenExpiry = false
    ),
    GOOGLE_DRIVE(
        displayName = "Google Drive API",
        subtitle = "Cloud Storage, Sync & Encrypted Backup Bridge",
        category = ApiProviderCategory.STORAGE,
        primaryKeyLabel = "OAuth Access Token",
        primaryKeyPlaceholder = "ya29.a0...",
        secondarySecretLabel = "Refresh Token (Optional)",
        extraField1Label = "OAuth Client ID",
        extraField1Placeholder = "123456789-xxx.apps.googleusercontent.com",
        extraField2Label = "GCP Project ID (Optional)",
        extraField2Placeholder = "my-cloud-project",
        supportsTokenExpiry = true
    ),
    META_GRAPH(
        displayName = "Meta Graph (FB & IG)",
        subtitle = "Facebook Page & Instagram Business Automation",
        category = ApiProviderCategory.SOCIAL_MEDIA,
        primaryKeyLabel = "Facebook Page Access Token",
        primaryKeyPlaceholder = "EAAG...",
        secondarySecretLabel = "Meta App Secret",
        extraField1Label = "Meta App ID",
        extraField1Placeholder = "123456789012345",
        extraField2Label = "Facebook Page ID",
        extraField2Placeholder = "102938475612345",
        extraField3Label = "Instagram Business Account ID",
        extraField3Placeholder = "1784140...",
        extraField4Label = "Webhook Verify Token",
        extraField4Placeholder = "mousomi_webhook_verify",
        supportsTokenExpiry = true
    )
}

enum class ApiConnectionState(val label: String) {
    UNKNOWN("NOT TESTED"),
    TESTING("TESTING..."),
    CONNECTED("CONNECTED"),
    INVALID_KEY("INVALID KEY"),
    ERROR("ERROR")
}

enum class TokenHealth(val label: String) {
    NONE("NO EXPIRY"),
    HEALTHY("TOKEN VALID"),
    EXPIRING_SOON("EXPIRING SOON"),
    EXPIRED("EXPIRED")
}

/**
 * Public UI-safe provider model. Never holds raw plaintext keys or Meta App Secret.
 */
data class ApiProviderPublicConfig(
    val id: ApiProviderId,
    val enabled: Boolean = false,
    val hasPrimaryKey: Boolean = false,
    val maskedPrimaryKey: String = "",
    val hasSecondarySecret: Boolean = false,
    val maskedSecondarySecret: String = "",
    val extraField1Value: String = id.defaultBaseUrl,
    val extraField2Value: String = "",
    val extraField3Value: String = "",
    val extraField4Value: String = "",
    val backendProxyUrl: String = "",
    val tokenExpiresAtMillis: Long? = null,
    val connectionState: ApiConnectionState = ApiConnectionState.UNKNOWN,
    val lastStatusMessage: String = "Configure and test to verify live connectivity.",
    val lastTestedAt: String = "Never"
) {
    val isConfigured: Boolean
        get() = when (id) {
            ApiProviderId.GOOGLE_SEARCH -> hasPrimaryKey && extraField1Value.isNotBlank()
            ApiProviderId.META_GRAPH -> hasPrimaryKey && extraField2Value.isNotBlank()
            ApiProviderId.GOOGLE_DRIVE -> hasPrimaryKey || extraField1Value.isNotBlank()
            else -> hasPrimaryKey
        }

    fun tokenHealth(nowMillis: Long = System.currentTimeMillis()): TokenHealth {
        val exp = tokenExpiresAtMillis ?: return TokenHealth.NONE
        val remaining = exp - nowMillis
        return when {
            remaining <= 0L -> TokenHealth.EXPIRED
            remaining <= 7L * 24L * 60L * 60L * 1000L -> TokenHealth.EXPIRING_SOON
            else -> TokenHealth.HEALTHY
        }
    }

    fun daysUntilExpiry(nowMillis: Long = System.currentTimeMillis()): Long? {
        val exp = tokenExpiresAtMillis ?: return null
        return ((exp - nowMillis) / (24L * 60L * 60L * 1000L))
    }

    fun matchesQuery(query: String, categoryFilter: ApiProviderCategory?): Boolean {
        if (categoryFilter != null && id.category != categoryFilter) return false
        val q = query.trim().lowercase()
        if (q.isEmpty()) return true
        return id.displayName.lowercase().contains(q) ||
            id.subtitle.lowercase().contains(q) ||
            id.category.label.lowercase().contains(q) ||
            extraField1Value.lowercase().contains(q)
    }
}

data class ApiHubSummary(
    val totalProviders: Int = ApiProviderId.entries.size,
    val configuredCount: Int = 0,
    val activeCount: Int = 0,
    val failingCount: Int = 0,
    val expiringOrExpiredCount: Int = 0
)

enum class SocialTargetPlatform(val label: String) {
    FACEBOOK("Facebook"),
    INSTAGRAM("Instagram"),
    BOTH("Facebook + IG")
}

data class SocialPostDraft(
    val id: String = UUID.randomUUID().toString(),
    val caption: String = "",
    val localMediaUriString: String = "",
    val publicImageUrl: String = "",
    val platform: SocialTargetPlatform = SocialTargetPlatform.BOTH,
    val updatedAt: String = "",
    val statusLabel: String = "DRAFT"
)

data class SocialActivityLogEntry(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: String,
    val platform: String,
    val action: String,
    val isSuccess: Boolean,
    val summary: String
)

data class MetaLinkStatus(
    val facebookConnected: Boolean = false,
    val facebookPageName: String = "Not linked",
    val instagramConnected: Boolean = false,
    val instagramHandle: String = "Not linked",
    val tokenRefreshReminder: String = "Add Meta App ID, App Secret, Page ID & Page Access Token to verify link.",
    val lastCheckedAt: String = "Never"
)

enum class AgentHubTask {
    GEMINI_CORE,
    OPENAI_COMPAT_CHAT,
    WEB_SEARCH,
    YOUTUBE_LOOKUP,
    GOOGLE_DRIVE_SYNC,
    META_SOCIAL_POST
}
