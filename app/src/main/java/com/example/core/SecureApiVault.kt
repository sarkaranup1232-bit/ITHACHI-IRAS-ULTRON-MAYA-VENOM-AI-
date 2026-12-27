package com.example.core

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Hardware-backed Android Keystore AES-256-GCM vault for storing API keys, OAuth tokens,
 * and Meta App Secrets encrypted inside private SharedPreferences.
 *
 * Raw secrets are NEVER written to plaintext preferences, logs, or unencrypted JSON.
 */
class SecureApiVault(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val secretKey: SecretKey by lazy { getOrCreateAesKey() }

    fun saveProviderSecrets(
        id: ApiProviderId,
        primaryKey: String?,
        secondarySecret: String?
    ) {
        val editor = prefs.edit()
        if (primaryKey != null) {
            val cleaned = primaryKey.trim()
            if (cleaned.isEmpty()) {
                editor.remove(primaryCipherKey(id))
            } else {
                editor.putString(primaryCipherKey(id), encryptString(cleaned))
            }
        }
        if (secondarySecret != null) {
            val cleaned = secondarySecret.trim()
            if (cleaned.isEmpty()) {
                editor.remove(secondaryCipherKey(id))
            } else {
                editor.putString(secondaryCipherKey(id), encryptString(cleaned))
            }
        }
        editor.apply()
    }

    fun readPrimarySecret(id: ApiProviderId): String {
        val cipherText = prefs.getString(primaryCipherKey(id), null) ?: return ""
        return decryptString(cipherText)
    }

    fun readSecondarySecret(id: ApiProviderId): String {
        val cipherText = prefs.getString(secondaryCipherKey(id), null) ?: return ""
        return decryptString(cipherText)
    }

    fun clearProviderSecrets(id: ApiProviderId) {
        prefs.edit()
            .remove(primaryCipherKey(id))
            .remove(secondaryCipherKey(id))
            .apply()
    }

    fun readAllStoredSecretsForRedaction(): List<String> {
        return ApiProviderId.entries.flatMap { id ->
            listOf(readPrimarySecret(id), readSecondarySecret(id))
        }.filter { it.length >= 6 }
    }

    fun saveProviderMeta(config: ApiProviderPublicConfig) {
        val obj = JSONObject().apply {
            put("enabled", config.enabled)
            put("extra1", config.extraField1Value)
            put("extra2", config.extraField2Value)
            put("extra3", config.extraField3Value)
            put("extra4", config.extraField4Value)
            put("proxyUrl", config.backendProxyUrl)
            if (config.tokenExpiresAtMillis != null) {
                put("expiresAt", config.tokenExpiresAtMillis)
            } else {
                put("expiresAt", JSONObject.NULL)
            }
            put("state", config.connectionState.name)
            put("statusMessage", config.lastStatusMessage)
            put("lastTestedAt", config.lastTestedAt)
        }
        prefs.edit().putString(metaKey(config.id), obj.toString()).apply()
    }

    fun loadProviderConfig(id: ApiProviderId): ApiProviderPublicConfig {
        val primary = readPrimarySecret(id)
        val secondary = readSecondarySecret(id)
        val rawJson = prefs.getString(metaKey(id), null)
        if (rawJson.isNullOrBlank()) {
            return ApiProviderPublicConfig(
                id = id,
                enabled = false,
                hasPrimaryKey = primary.isNotBlank(),
                maskedPrimaryKey = maskSecret(primary),
                hasSecondarySecret = secondary.isNotBlank(),
                maskedSecondarySecret = maskSecret(secondary)
            )
        }
        return try {
            val obj = JSONObject(rawJson)
            val stateName = obj.optString("state", ApiConnectionState.UNKNOWN.name)
            val state = ApiConnectionState.entries.firstOrNull { it.name == stateName } ?: ApiConnectionState.UNKNOWN
            val expiresAt = if (obj.isNull("expiresAt")) null else obj.optLong("expiresAt").takeIf { it > 0L }
            ApiProviderPublicConfig(
                id = id,
                enabled = obj.optBoolean("enabled", false),
                hasPrimaryKey = primary.isNotBlank(),
                maskedPrimaryKey = maskSecret(primary),
                hasSecondarySecret = secondary.isNotBlank(),
                maskedSecondarySecret = maskSecret(secondary),
                extraField1Value = obj.optString("extra1", id.defaultBaseUrl),
                extraField2Value = obj.optString("extra2", ""),
                extraField3Value = obj.optString("extra3", ""),
                extraField4Value = obj.optString("extra4", ""),
                backendProxyUrl = obj.optString("proxyUrl", ""),
                tokenExpiresAtMillis = expiresAt,
                connectionState = if (state == ApiConnectionState.TESTING) ApiConnectionState.UNKNOWN else state,
                lastStatusMessage = obj.optString("statusMessage", "Configure and test to verify live connectivity."),
                lastTestedAt = obj.optString("lastTestedAt", "Never")
            )
        } catch (_: Exception) {
            ApiProviderPublicConfig(
                id = id,
                hasPrimaryKey = primary.isNotBlank(),
                maskedPrimaryKey = maskSecret(primary),
                hasSecondarySecret = secondary.isNotBlank(),
                maskedSecondarySecret = maskSecret(secondary)
            )
        }
    }

    fun saveSocialDrafts(drafts: List<SocialPostDraft>) {
        val arr = JSONArray()
        drafts.take(30).forEach { draft ->
            arr.put(
                JSONObject().apply {
                    put("id", draft.id)
                    put("caption", draft.caption)
                    put("localMediaUri", draft.localMediaUriString)
                    put("publicImageUrl", draft.publicImageUrl)
                    put("platform", draft.platform.name)
                    put("updatedAt", draft.updatedAt)
                    put("statusLabel", draft.statusLabel)
                }
            )
        }
        prefs.edit().putString(KEY_SOCIAL_DRAFTS, arr.toString()).apply()
    }

    fun loadSocialDrafts(): List<SocialPostDraft> {
        val raw = prefs.getString(KEY_SOCIAL_DRAFTS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val platName = o.optString("platform", SocialTargetPlatform.BOTH.name)
                    val plat = SocialTargetPlatform.entries.firstOrNull { it.name == platName }
                        ?: SocialTargetPlatform.BOTH
                    add(
                        SocialPostDraft(
                            id = o.optString("id"),
                            caption = o.optString("caption"),
                            localMediaUriString = o.optString("localMediaUri"),
                            publicImageUrl = o.optString("publicImageUrl"),
                            platform = plat,
                            updatedAt = o.optString("updatedAt"),
                            statusLabel = o.optString("statusLabel", "DRAFT")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveSocialActivityLogs(logs: List<SocialActivityLogEntry>) {
        val arr = JSONArray()
        logs.take(40).forEach { entry ->
            arr.put(
                JSONObject().apply {
                    put("id", entry.id)
                    put("timestamp", entry.timestamp)
                    put("platform", entry.platform)
                    put("action", entry.action)
                    put("isSuccess", entry.isSuccess)
                    put("summary", entry.summary)
                }
            )
        }
        prefs.edit().putString(KEY_SOCIAL_LOGS, arr.toString()).apply()
    }

    fun loadSocialActivityLogs(): List<SocialActivityLogEntry> {
        val raw = prefs.getString(KEY_SOCIAL_LOGS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        SocialActivityLogEntry(
                            id = o.optString("id"),
                            timestamp = o.optString("timestamp"),
                            platform = o.optString("platform"),
                            action = o.optString("action"),
                            isSuccess = o.optBoolean("isSuccess", false),
                            summary = o.optString("summary")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveMetaLinkStatus(status: MetaLinkStatus) {
        val obj = JSONObject().apply {
            put("fbConnected", status.facebookConnected)
            put("fbPageName", status.facebookPageName)
            put("igConnected", status.instagramConnected)
            put("igHandle", status.instagramHandle)
            put("reminder", status.tokenRefreshReminder)
            put("lastChecked", status.lastCheckedAt)
        }
        prefs.edit().putString(KEY_META_LINK, obj.toString()).apply()
    }

    fun loadMetaLinkStatus(): MetaLinkStatus {
        val raw = prefs.getString(KEY_META_LINK, null) ?: return MetaLinkStatus()
        return try {
            val o = JSONObject(raw)
            MetaLinkStatus(
                facebookConnected = o.optBoolean("fbConnected", false),
                facebookPageName = o.optString("fbPageName", "Not linked"),
                instagramConnected = o.optBoolean("igConnected", false),
                instagramHandle = o.optString("igHandle", "Not linked"),
                tokenRefreshReminder = o.optString(
                    "reminder",
                    "Add Meta App ID, App Secret, Page ID & Page Access Token to verify link."
                ),
                lastCheckedAt = o.optString("lastChecked", "Never")
            )
        } catch (_: Exception) {
            MetaLinkStatus()
        }
    }

    private fun encryptString(plaintext: String): String {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        val combined = ByteArray(1 + iv.size + cipherBytes.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(cipherBytes, 0, combined, 1 + iv.size, cipherBytes.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decryptString(encoded: String): String {
        return try {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size < 14) return ""
            val ivLen = combined[0].toInt() and 0xFF
            if (ivLen <= 0 || 1 + ivLen >= combined.size) return ""
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val cipherBytes = combined.copyOfRange(1 + ivLen, combined.size)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
    }

    private fun getOrCreateAesKey(): SecretKey {
        // Prefer hardware-backed AndroidKeyStore on real devices.
        try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey
            if (existing != null) return existing
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            generator.init(spec)
            return generator.generateKey()
        } catch (_: Exception) {
            // Robolectric / headless JVM fallback when AndroidKeyStore security provider is absent.
            val existingB64 = prefs.getString(KEY_JVM_FALLBACK_AES, null)
            if (!existingB64.isNullOrBlank()) {
                val raw = Base64.decode(existingB64, Base64.NO_WRAP)
                if (raw.size == 32) return SecretKeySpec(raw, "AES")
            }
            val raw = ByteArray(32).also { SecureRandom().nextBytes(it) }
            prefs.edit().putString(KEY_JVM_FALLBACK_AES, Base64.encodeToString(raw, Base64.NO_WRAP)).apply()
            return SecretKeySpec(raw, "AES")
        }
    }

    private fun primaryCipherKey(id: ApiProviderId) = "sec_primary_${id.name}"
    private fun secondaryCipherKey(id: ApiProviderId) = "sec_secondary_${id.name}"
    private fun metaKey(id: ApiProviderId) = "meta_${id.name}"

    companion object {
        private const val PREFS_NAME = "mousomi_secure_api_vault"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "mousomi_api_hub_aes_key_v1"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val KEY_JVM_FALLBACK_AES = "jvm_fallback_key_material"
        private const val KEY_SOCIAL_DRAFTS = "social_drafts_v1"
        private const val KEY_SOCIAL_LOGS = "social_logs_v1"
        private const val KEY_META_LINK = "meta_link_status_v1"

        fun maskSecret(raw: String): String {
            val cleaned = raw.trim()
            if (cleaned.isEmpty()) return ""
            return if (cleaned.length <= 4) {
                "••••••••"
            } else {
                "••••••••" + cleaned.takeLast(4)
            }
        }

        fun redactSecrets(message: String, knownSecrets: Collection<String> = emptyList()): String {
            var sanitized = message
                .replace(Regex("([?&](?:key|access_token|token|client_secret|secret)=)[^&\\s]+", RegexOption.IGNORE_CASE), "$1[REDACTED]")
                .replace(Regex("(Bearer\\s+)[A-Za-z0-9._\\-|]+", RegexOption.IGNORE_CASE), "$1[REDACTED]")
                .replace(Regex("\\bAIza[0-9A-Za-z_-]{16,}\\b"), "[REDACTED_KEY]")
                .replace(Regex("\\bsk-[0-9A-Za-z_-]{12,}\\b"), "[REDACTED_KEY]")
                .replace(Regex("\\bEAA[0-9A-Za-z]{16,}\\b"), "[REDACTED_TOKEN]")
            for (secret in knownSecrets) {
                if (secret.length >= 6 && sanitized.contains(secret)) {
                    sanitized = sanitized.replace(secret, "[REDACTED]")
                }
            }
            return sanitized
        }
    }
}
