package com.example.data

import com.example.core.DiagnosticLogBuffer
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class BackupImportSummary(
    val importedMemories: Int,
    val importedVideos: Int,
    val importedTasks: Int,
    val wasEncrypted: Boolean
)

/**
 * Exports & restores MOUSOMI AI Room data and diagnostics as plain JSON or ZIP archive
 * (with optional AES-256-GCM passphrase encryption).
 */
object BackupArchiveManager {
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val ENTRY_MEMORIES = "memories.json"
    private const val ENTRY_VIDEOS = "creator_videos.json"
    private const val ENTRY_TASKS = "scheduled_tasks.json"
    private const val ENTRY_DIAGNOSTICS = "diagnostics.txt"
    private const val ENTRY_ENCRYPTED_PAYLOAD = "mousomi_encrypted.bin"

    fun buildJsonBundle(
        memories: List<MemoryEntry>,
        videos: List<CreatorVideo>,
        tasks: List<ScheduledTaskEntity>
    ): String {
        return JSONObject().apply {
            put("version", 1)
            put("exportedAt", System.currentTimeMillis())
            put("memories", JSONArray().apply {
                memories.forEach { m ->
                    put(JSONObject().apply {
                        put("title", m.title)
                        put("content", m.content)
                        put("category", m.category)
                        put("agentTag", m.agentTag)
                        put("approved", m.approved)
                        put("createdAt", m.createdAt)
                        put("updatedAt", m.updatedAt)
                    })
                }
            })
            put("creatorVideos", JSONArray().apply {
                videos.forEach { v ->
                    put(JSONObject().apply {
                        put("title", v.title)
                        put("stage", v.stage)
                        put("sponsor", v.sponsor)
                        put("dueDate", v.dueDate)
                        put("notes", v.notes)
                        put("updatedAt", v.updatedAt)
                    })
                }
            })
            put("scheduledTasks", JSONArray().apply {
                tasks.forEach { t ->
                    put(JSONObject().apply {
                        put("title", t.title)
                        put("taskType", t.taskType)
                        put("target", t.target)
                        put("payload", t.payload)
                        put("triggerAtMillis", t.triggerAtMillis)
                        put("repeatDaily", t.repeatDaily)
                        put("enabled", t.enabled)
                    })
                }
            })
        }.toString(2)
    }

    fun exportZipBytes(
        memories: List<MemoryEntry>,
        videos: List<CreatorVideo>,
        tasks: List<ScheduledTaskEntity>,
        passphrase: String = ""
    ): ByteArray {
        val jsonText = buildJsonBundle(memories, videos, tasks)
        val diagnosticsText = DiagnosticLogBuffer.buildExportReport()
        val cleanPass = passphrase.trim()

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            if (cleanPass.isNotEmpty()) {
                val encrypted = encryptBytes(jsonText.toByteArray(Charsets.UTF_8), cleanPass)
                zos.putNextEntry(ZipEntry(ENTRY_ENCRYPTED_PAYLOAD))
                zos.write(encrypted)
                zos.closeEntry()
            } else {
                zos.putNextEntry(ZipEntry(ENTRY_MEMORIES))
                zos.write(JSONObject(jsonText).getJSONArray("memories").toString(2).toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                zos.putNextEntry(ZipEntry(ENTRY_VIDEOS))
                zos.write(JSONObject(jsonText).getJSONArray("creatorVideos").toString(2).toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                zos.putNextEntry(ZipEntry(ENTRY_TASKS))
                zos.write(JSONObject(jsonText).getJSONArray("scheduledTasks").toString(2).toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            zos.putNextEntry(ZipEntry(ENTRY_DIAGNOSTICS))
            zos.write(diagnosticsText.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        return baos.toByteArray()
    }

    data class ParsedBackup(
        val memories: List<MemoryEntry>,
        val videos: List<CreatorVideo>,
        val tasks: List<ScheduledTaskEntity>,
        val wasEncrypted: Boolean
    )

    fun parseZipBytes(zipBytes: ByteArray, passphrase: String = ""): ParsedBackup {
        var memoriesArr = JSONArray()
        var videosArr = JSONArray()
        var tasksArr = JSONArray()
        var encryptedPayload: ByteArray? = null

        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val bytes = zis.readBytes()
                when (entry.name) {
                    ENTRY_ENCRYPTED_PAYLOAD -> encryptedPayload = bytes
                    ENTRY_MEMORIES -> memoriesArr = JSONArray(bytes.toString(Charsets.UTF_8))
                    ENTRY_VIDEOS -> videosArr = JSONArray(bytes.toString(Charsets.UTF_8))
                    ENTRY_TASKS -> tasksArr = JSONArray(bytes.toString(Charsets.UTF_8))
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val wasEncrypted = encryptedPayload != null
        if (encryptedPayload != null) {
            require(passphrase.isNotBlank()) { "Passphrase required for encrypted backup." }
            val decrypted = decryptBytes(encryptedPayload!!, passphrase.trim()).toString(Charsets.UTF_8)
            val root = JSONObject(decrypted)
            memoriesArr = root.optJSONArray("memories") ?: JSONArray()
            videosArr = root.optJSONArray("creatorVideos") ?: JSONArray()
            tasksArr = root.optJSONArray("scheduledTasks") ?: JSONArray()
        }

        val memories = buildList {
            for (i in 0 until memoriesArr.length()) {
                val o = memoriesArr.optJSONObject(i) ?: continue
                add(
                    MemoryEntry(
                        title = o.optString("title"),
                        content = o.optString("content"),
                        category = o.optString("category", MemoryCategory.PERSONAL.name),
                        agentTag = o.optString("agentTag", "MAYA"),
                        approved = o.optBoolean("approved", true),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }
        }
        val videos = buildList {
            for (i in 0 until videosArr.length()) {
                val o = videosArr.optJSONObject(i) ?: continue
                add(
                    CreatorVideo(
                        title = o.optString("title"),
                        stage = o.optString("stage", CreatorVideoStage.IDEA.name),
                        sponsor = o.optString("sponsor"),
                        dueDate = o.optString("dueDate"),
                        notes = o.optString("notes"),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }
        }
        val tasks = buildList {
            for (i in 0 until tasksArr.length()) {
                val o = tasksArr.optJSONObject(i) ?: continue
                add(
                    ScheduledTaskEntity(
                        title = o.optString("title"),
                        taskType = o.optString("taskType", ScheduledTaskType.BIRTHDAY.name),
                        target = o.optString("target"),
                        payload = o.optString("payload"),
                        triggerAtMillis = o.optLong("triggerAtMillis", System.currentTimeMillis()),
                        repeatDaily = o.optBoolean("repeatDaily", false),
                        enabled = o.optBoolean("enabled", true)
                    )
                )
            }
        }

        return ParsedBackup(memories, videos, tasks, wasEncrypted)
    }

    private fun encryptBytes(plain: ByteArray, passphrase: String): ByteArray {
        val rng = SecureRandom()
        val salt = ByteArray(SALT_LEN).also { rng.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { rng.nextBytes(it) }
        val key = deriveAesKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val ciphertext = cipher.doFinal(plain)
        return salt + iv + ciphertext
    }

    private fun decryptBytes(blob: ByteArray, passphrase: String): ByteArray {
        require(blob.size > SALT_LEN + IV_LEN) { "Invalid encrypted payload." }
        val salt = blob.copyOfRange(0, SALT_LEN)
        val iv = blob.copyOfRange(SALT_LEN, SALT_LEN + IV_LEN)
        val ciphertext = blob.copyOfRange(SALT_LEN + IV_LEN, blob.size)
        val key = deriveAesKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext)
    }

    private fun deriveAesKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, 65_536, 256)
        val secret = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return SecretKeySpec(secret, "AES")
    }
}
