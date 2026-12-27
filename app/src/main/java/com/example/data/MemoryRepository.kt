package com.example.data

import com.example.ui.theme.CoreVisualMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

sealed class MemorySaveResult {
    data class Saved(val id: Long) : MemorySaveResult()
    data class DuplicateDetected(val existing: MemoryEntry) : MemorySaveResult()
    data class ContradictionDetected(val existing: MemoryEntry) : MemorySaveResult()
}

class MemoryRepository(
    private val memoryDao: MemoryDao,
    private val logDao: AutomationLogDao,
    private val videoDao: CreatorVideoDao,
    private val scheduledTaskDao: ScheduledTaskDao? = null
) {
    val allMemories: Flow<List<MemoryEntry>> = memoryDao.observeAllMemories()
    val approvedMemories: Flow<List<MemoryEntry>> = memoryDao.observeApprovedMemories()
    val automationLogs: Flow<List<AutomationLog>> = logDao.observeLogs()
    val creatorVideos: Flow<List<CreatorVideo>> = videoDao.observeAll()
    val scheduledTasks: Flow<List<ScheduledTaskEntity>> =
        scheduledTaskDao?.observeAll() ?: kotlinx.coroutines.flow.flowOf(emptyList())

    suspend fun saveWithChecks(
        title: String,
        content: String,
        category: MemoryCategory,
        agentTag: String = CoreVisualMode.MAYA.name,
        approved: Boolean = true,
        editingId: Long? = null,
        forceSave: Boolean = false
    ): MemorySaveResult {
        val cleanTitle = title.trim()
        val cleanContent = content.trim()
        val normalizedAgent = CoreVisualMode.entries.firstOrNull {
            it.name.equals(agentTag.trim(), ignoreCase = true)
        }?.name ?: CoreVisualMode.MAYA.name
        val now = System.currentTimeMillis()

        if (editingId != null) {
            val existing = memoryDao.observeAllMemories().first().firstOrNull { it.id == editingId }
            val updated = MemoryEntry(
                id = editingId,
                title = cleanTitle,
                content = cleanContent,
                category = category.name,
                agentTag = normalizedAgent,
                approved = approved,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
            memoryDao.update(updated)
            return MemorySaveResult.Saved(editingId)
        }

        if (!forceSave) {
            val currentList = memoryDao.observeAllMemories().first()
            val normTitle = normalize(cleanTitle)
            val normContent = normalize(cleanContent)

            val exactDuplicate = currentList.firstOrNull {
                normalize(it.content) == normContent && normalize(it.title) == normTitle
            }
            if (exactDuplicate != null) {
                return MemorySaveResult.DuplicateDetected(exactDuplicate)
            }

            val contradiction = currentList.firstOrNull {
                normalize(it.title) == normTitle &&
                    normTitle.length >= 3 &&
                    normalize(it.content) != normContent
            }
            if (contradiction != null) {
                return MemorySaveResult.ContradictionDetected(contradiction)
            }
        }

        val id = memoryDao.insert(
            MemoryEntry(
                title = cleanTitle,
                content = cleanContent,
                category = category.name,
                agentTag = normalizedAgent,
                approved = approved,
                createdAt = now,
                updatedAt = now
            )
        )
        return MemorySaveResult.Saved(id)
    }

    suspend fun toggleApproval(entry: MemoryEntry) {
        memoryDao.update(entry.copy(approved = !entry.approved, updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteMemory(entry: MemoryEntry) = memoryDao.delete(entry)

    suspend fun recordAutomation(
        modeName: String,
        command: String,
        actionSummary: String,
        status: String
    ) {
        logDao.insert(
            AutomationLog(
                modeName = modeName,
                command = command,
                actionSummary = actionSummary,
                status = status,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearLogs() = logDao.clearAll()

    suspend fun saveCreatorVideo(
        title: String,
        sponsor: String,
        dueDate: String,
        notes: String,
        stage: CreatorVideoStage = CreatorVideoStage.IDEA,
        editingId: Long? = null
    ) {
        val now = System.currentTimeMillis()
        if (editingId != null) {
            videoDao.update(
                CreatorVideo(
                    id = editingId,
                    title = title.trim(),
                    stage = stage.name,
                    sponsor = sponsor.trim(),
                    dueDate = dueDate.trim(),
                    notes = notes.trim(),
                    updatedAt = now
                )
            )
        } else {
            videoDao.insert(
                CreatorVideo(
                    title = title.trim(),
                    stage = stage.name,
                    sponsor = sponsor.trim(),
                    dueDate = dueDate.trim(),
                    notes = notes.trim(),
                    updatedAt = now
                )
            )
        }
    }

    suspend fun advanceVideoStage(video: CreatorVideo) {
        val current = runCatching { CreatorVideoStage.valueOf(video.stage) }
            .getOrDefault(CreatorVideoStage.IDEA)
        videoDao.update(video.copy(stage = current.next().name, updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteCreatorVideo(video: CreatorVideo) = videoDao.delete(video)

    suspend fun saveScheduledTask(task: ScheduledTaskEntity): Long {
        return scheduledTaskDao?.insert(task) ?: 0L
    }

    suspend fun toggleScheduledTask(task: ScheduledTaskEntity) {
        scheduledTaskDao?.update(task.copy(enabled = !task.enabled))
    }

    suspend fun deleteScheduledTask(task: ScheduledTaskEntity) {
        scheduledTaskDao?.delete(task)
    }

    suspend fun importMemories(entries: List<MemoryEntry>): Int {
        var added = 0
        val existing = memoryDao.observeAllMemories().first()
        entries.forEach { entry ->
            val dup = existing.any {
                normalize(it.title) == normalize(entry.title) && normalize(it.content) == normalize(entry.content)
            }
            if (!dup && entry.title.isNotBlank() && entry.content.isNotBlank()) {
                memoryDao.insert(entry.copy(id = 0L))
                added += 1
            }
        }
        return added
    }

    private fun normalize(text: String): String {
        return text.lowercase().replace(Regex("\\s+"), " ").trim()
    }
}
