package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AgentCapabilities
import com.example.data.AutomationLog
import com.example.data.CreatorVideo
import com.example.data.CreatorVideoStage
import com.example.data.MemoryCategory
import com.example.data.MemoryEntry
import com.example.data.MemorySaveResult
import com.example.ui.OrbitUiState
import com.example.ui.TaskState
import com.example.ui.components.HudGlassCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.CoreVisualMode
import com.example.ui.theme.HudMuted
import com.example.ui.theme.HudSilver
import com.example.ui.theme.HudWhite
import com.example.ui.theme.LocalHudAccents
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusError
import com.example.ui.theme.neonGlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MemoryCoreScreen(
    uiState: OrbitUiState,
    memories: List<MemoryEntry>,
    logs: List<AutomationLog>,
    creatorVideos: List<CreatorVideo>,
    onSaveMemory: (title: String, content: String, category: MemoryCategory, agentTag: String, editingId: Long?, forceSave: Boolean) -> Unit,
    onToggleApproval: (MemoryEntry) -> Unit,
    onDeleteMemory: (MemoryEntry) -> Unit,
    onClearConflict: () -> Unit,
    onClearLogs: () -> Unit,
    onBoostClick: () -> Unit,
    onActivateAgent: (CoreVisualMode) -> Unit,
    onSaveVideo: (title: String, sponsor: String, dueDate: String, notes: String, stage: CreatorVideoStage) -> Unit,
    onAdvanceVideoStage: (CreatorVideo) -> Unit,
    onDeleteVideo: (CreatorVideo) -> Unit,
    onGenerateDailyBrief: () -> Unit,
    onExportMemoriesJson: () -> String,
    onExportCopied: () -> Unit,
    onExportBackupZip: (passphrase: String) -> Unit = {},
    onImportBackupZip: (passphrase: String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val accents = LocalHudAccents.current
    val clipboard = LocalClipboardManager.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedAgentTag by rememberSaveable { mutableStateOf<String?>(null) }
    var showAgentMatrix by rememberSaveable { mutableStateOf(true) }
    var showEditor by remember { mutableStateOf(false) }
    var showVideoDialog by remember { mutableStateOf(false) }
    var backupZipDialogMode by remember { mutableStateOf<String?>(null) } // "EXPORT" or "IMPORT"
    var zipPassphrase by remember { mutableStateOf("") }
    var editingEntry by remember { mutableStateOf<MemoryEntry?>(null) }
    var pendingDraft by remember { mutableStateOf<Pair<Triple<String, String, MemoryCategory>, String>?>(null) }

    val filteredMemories = remember(memories, searchQuery, selectedCategory, selectedAgentTag) {
        memories.filter { m ->
            val agentOk = selectedAgentTag == null || m.agentTag.equals(selectedAgentTag, ignoreCase = true)
            val catOk = selectedCategory == null || m.category == selectedCategory
            val q = searchQuery.trim().lowercase()
            val qOk = q.isEmpty() ||
                m.title.lowercase().contains(q) ||
                m.content.lowercase().contains(q) ||
                m.agentTag.lowercase().contains(q)
            agentOk && catOk && qOk
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = accents.buttonShape,
                        color = accents.primaryGlow.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, accents.primaryGlow.copy(alpha = 0.72f)),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = when (selectedTab) {
                                    0 -> Icons.Filled.Memory
                                    1 -> Icons.Filled.VideoLibrary
                                    else -> Icons.Filled.History
                                },
                                contentDescription = null,
                                tint = accents.primaryGlow,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = when (selectedTab) {
                                0 -> "MEMORY CORE"
                                1 -> "CREATOR PIPELINE"
                                else -> "TASK & AUDIT LOG"
                            },
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp
                            ).neonGlow(accents.primaryGlow, blur = 16f, alpha = 0.85f),
                            color = HudWhite
                        )
                        Text(
                            text = when (selectedTab) {
                                0 -> "Personal Context & Approved Memories"
                                1 -> "Content Production & Daily Briefs"
                                else -> "Telemetry & Action History"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = accents.secondaryGlow
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (selectedTab == 0) {
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(onExportMemoriesJson()))
                                onExportCopied()
                            },
                            modifier = Modifier.testTag("export_memory_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = "Export memory JSON", tint = accents.secondaryGlow)
                        }
                        IconButton(
                            onClick = {
                                zipPassphrase = ""
                                backupZipDialogMode = "EXPORT"
                            },
                            modifier = Modifier.testTag("export_zip_button")
                        ) {
                            Icon(Icons.Filled.FolderZip, contentDescription = "Export encrypted ZIP backup", tint = accents.primaryGlow)
                        }
                        IconButton(
                            onClick = {
                                zipPassphrase = ""
                                backupZipDialogMode = "IMPORT"
                            },
                            modifier = Modifier.testTag("import_zip_button")
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = "Restore ZIP backup", tint = StatusEmerald)
                        }
                    }
                    StatusBadge(
                        label = when (selectedTab) {
                            1 -> "${creatorVideos.size} VIDEOS"
                            2 -> "${uiState.tasks.size} TASKS"
                            else -> "${memories.count { it.approved }} SYNCED"
                        },
                        activeColor = accents.primaryGlow
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = ObsidianCard.copy(alpha = 0.72f),
                contentColor = accents.primaryGlow,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Filled.Psychology, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    text = { Text("MEMORY", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Filled.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    text = { Text("PIPELINE (${creatorVideos.size})", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    text = { Text("LOG (${logs.size})", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)) }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (selectedTab == 0) {
                // 5-Agent Role & Responsibility Matrix
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "5-AGENT ROLE MATRIX",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = accents.secondaryGlow
                    )
                    TextButton(onClick = { showAgentMatrix = !showAgentMatrix }) {
                        Text(if (showAgentMatrix) "HIDE" else "SHOW ALL 5", color = accents.primaryGlow)
                    }
                }

                if (showAgentMatrix) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 8.dp)
                    ) {
                        items(CoreVisualMode.entries) { agent ->
                            val spec = AgentCapabilities.forMode(agent)
                            val count = memories.count { it.agentTag.equals(agent.name, ignoreCase = true) }
                            val isSelected = selectedAgentTag == agent.name
                            Surface(
                                onClick = {
                                    selectedAgentTag = if (isSelected) null else agent.name
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) agent.primaryGlow.copy(alpha = 0.22f) else ObsidianCard.copy(alpha = 0.85f),
                                border = BorderStroke(
                                    width = if (isSelected) 1.6.dp else 1.dp,
                                    color = agent.primaryGlow.copy(alpha = if (isSelected) 0.95f else 0.55f)
                                ),
                                modifier = Modifier.width(236.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${agent.displayName} • $count",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = agent.primaryGlow
                                        )
                                        TextButton(
                                            onClick = { onActivateAgent(agent) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text("USE", style = MaterialTheme.typography.labelSmall, color = agent.secondaryGlow)
                                        }
                                    }
                                    Text(
                                        text = spec.titleEn,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = HudWhite,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = spec.summaryEn,
                                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp),
                                        color = HudSilver,
                                        maxLines = 3
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = accents.primaryGlow) },
                    placeholder = { Text("Search across all 5 agents & memories…", color = HudMuted) },
                    singleLine = true,
                    shape = accents.buttonShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accents.primaryGlow,
                        unfocusedBorderColor = accents.cardBorder,
                        focusedContainerColor = ObsidianCard.copy(alpha = 0.8f),
                        unfocusedContainerColor = ObsidianCard.copy(alpha = 0.65f),
                        focusedTextColor = HudWhite,
                        unfocusedTextColor = HudWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                )

                // Agent Tag Filter Row
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 2.dp)
                ) {
                    item {
                        CategoryFilterChip("ALL CORES", selectedAgentTag == null) { selectedAgentTag = null }
                    }
                    items(CoreVisualMode.entries) { agent ->
                        CategoryFilterChip(agent.displayName, selectedAgentTag == agent.name) {
                            selectedAgentTag = if (selectedAgentTag == agent.name) null else agent.name
                        }
                    }
                }

                // Category Filter Row
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 6.dp)
                ) {
                    item {
                        CategoryFilterChip("ALL TYPES", selectedCategory == null) { selectedCategory = null }
                    }
                    items(MemoryCategory.entries) { cat ->
                        CategoryFilterChip(cat.label.uppercase(), selectedCategory == cat.name) {
                            selectedCategory = if (selectedCategory == cat.name) null else cat.name
                        }
                    }
                }

                if (filteredMemories.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = 680.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Psychology, contentDescription = null, tint = accents.primaryGlow, modifier = Modifier.size(34.dp))
                                Text("NO MEMORIES SAVED YET", style = MaterialTheme.typography.titleMedium, color = HudWhite)
                                Text(
                                    "Tap + to add personal preferences, contacts, routines, or projects shared across ULTRON, IRIS, ITACHI & MAYA.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = HudSilver
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = 680.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 86.dp)
                    ) {
                        items(filteredMemories, key = { it.id }) { entry ->
                            MemoryItemCard(
                                entry = entry,
                                onToggleApproval = { onToggleApproval(entry) },
                                onEdit = {
                                    editingEntry = entry
                                    showEditor = true
                                },
                                onDelete = { onDeleteMemory(entry) }
                            )
                        }
                    }
                }
            } else if (selectedTab == 1) {
                // Creator Video Pipeline Tab (11-stage spec: IDEA..APPROVAL..SCHEDULED..PUBLISHED..ANALYSIS)
                OutlinedButton(
                    onClick = onGenerateDailyBrief,
                    shape = accents.buttonShape,
                    border = BorderStroke(1.dp, accents.primaryGlow.copy(alpha = 0.72f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .height(48.dp)
                        .testTag("creator_daily_brief_button")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = accents.primaryGlow, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "GENERATE DAILY BRIEF (${uiState.settings.uploadCadenceDays}D CADENCE)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                            .neonGlow(accents.primaryGlow, blur = 10f, alpha = 0.65f),
                        color = HudWhite
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                if (creatorVideos.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = 680.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.VideoLibrary, contentDescription = null, tint = accents.primaryGlow, modifier = Modifier.size(34.dp))
                                Text("CREATOR PIPELINE READY", style = MaterialTheme.typography.titleMedium, color = HudWhite)
                                Text(
                                    "Track YouTube or reel ideas through all 11 ITACHI stages: IDEA → SCRIPT → RECORDING → EDITING → SEO → APPROVAL → PUBLISHED → ANALYSIS.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = HudSilver
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = 680.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 86.dp)
                    ) {
                        items(creatorVideos, key = { it.id }) { video ->
                            val stage = runCatching { CreatorVideoStage.valueOf(video.stage) }
                                .getOrDefault(CreatorVideoStage.IDEA)
                            val isPublished = stage == CreatorVideoStage.PUBLISHED
                            HudGlassCard(highlightBorder = isPublished, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        StatusBadge(
                                            label = stage.label.uppercase(),
                                            activeColor = if (isPublished) StatusEmerald else accents.primaryGlow
                                        )
                                        Row {
                                            if (!isPublished) {
                                                IconButton(onClick = { onAdvanceVideoStage(video) }) {
                                                    Icon(
                                                        Icons.AutoMirrored.Filled.ArrowForward,
                                                        contentDescription = "Advance stage",
                                                        tint = StatusEmerald
                                                    )
                                                }
                                            }
                                            IconButton(onClick = { onDeleteVideo(video) }) {
                                                Icon(Icons.Filled.Delete, contentDescription = "Delete video", tint = StatusError)
                                            }
                                        }
                                    }
                                    Text(video.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                                    val meta = listOfNotNull(
                                        video.sponsor.takeIf { it.isNotBlank() }?.let { "Sponsor: $it" },
                                        video.dueDate.takeIf { it.isNotBlank() }?.let { "Due: $it" }
                                    ).joinToString(" • ")
                                    if (meta.isNotBlank()) {
                                        Text(meta, style = MaterialTheme.typography.labelSmall, color = accents.secondaryGlow)
                                    }
                                    if (video.notes.isNotBlank()) {
                                        Text(video.notes, style = MaterialTheme.typography.bodyMedium, color = HudSilver)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Live Telemetry Strip + Boost Trigger inside History Tab
                HudGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "RAM ${uiState.telemetry.ramPercent}% • BAT ${uiState.telemetry.batteryPercent}%",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = HudWhite
                            )
                            Text(
                                text = "Temp ${String.format(Locale.US, "%.1f°C", uiState.telemetry.batteryTempC)} • ${uiState.telemetry.networkLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = HudSilver
                            )
                        }
                        Button(
                            onClick = onBoostClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accents.primaryGlow,
                                contentColor = ObsidianVoid
                            ),
                            shape = accents.buttonShape,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("BOOST", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                if (uiState.tasks.isNotEmpty()) {
                    Text(
                        text = "TASK STATE ENGINE",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            .neonGlow(accents.secondaryGlow, blur = 10f, alpha = 0.65f),
                        color = accents.secondaryGlow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp)
                            .padding(bottom = 6.dp)
                    )
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp)
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(uiState.tasks.take(8), key = { it.id }) { task ->
                            val stateColor = when (task.state) {
                                TaskState.SUCCEEDED -> StatusEmerald
                                TaskState.WAITING_FOR_APPROVAL, TaskState.BLOCKED -> StatusAmber
                                TaskState.FAILED, TaskState.CANCELLED -> StatusError
                                else -> accents.primaryGlow
                            }
                            HudGlassCard(highlightBorder = task.state == TaskState.RUNNING) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    StatusBadge(label = task.state.label, activeColor = stateColor)
                                    Text(task.title, style = MaterialTheme.typography.labelLarge, color = HudWhite, maxLines = 1)
                                    Text("${task.module} • ${task.updatedAt}", style = MaterialTheme.typography.labelSmall, color = HudMuted, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                if (logs.isEmpty()) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Filled.History, contentDescription = null, tint = HudMuted, modifier = Modifier.size(34.dp))
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("No automation actions recorded yet.", style = MaterialTheme.typography.bodyMedium, color = HudSilver)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onClearLogs) {
                            Text("CLEAR LOG", color = HudSilver)
                        }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = 680.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(logs, key = { it.id }) { log ->
                            val statusColor = when (log.status) {
                                "EXECUTED" -> StatusEmerald
                                "PENDING_APPROVAL" -> StatusAmber
                                "CANCELLED" -> HudSilver
                                else -> StatusError
                            }
                            HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${log.modeName} • ${SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(log.timestamp))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accents.secondaryGlow
                                        )
                                        Text(
                                            text = log.status,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = statusColor
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(log.actionSummary, style = MaterialTheme.typography.bodyLarge, color = HudWhite)
                                    Text(log.command, style = MaterialTheme.typography.labelSmall, color = HudMuted, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectedTab == 0 || selectedTab == 1) {
            FloatingActionButton(
                onClick = {
                    if (selectedTab == 0) {
                        editingEntry = null
                        showEditor = true
                    } else {
                        showVideoDialog = true
                    }
                },
                containerColor = accents.primaryGlow,
                contentColor = ObsidianVoid,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(18.dp)
                    .testTag(if (selectedTab == 0) "add_memory_fab" else "add_video_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = if (selectedTab == 0) "Add memory" else "Add video")
            }
        }
    }

    if (showEditor) {
        MemoryEditorDialog(
            existing = editingEntry,
            defaultAgent = selectedAgentTag ?: uiState.settings.visualMode.name,
            onSave = { title, content, cat, agentTag ->
                pendingDraft = Triple(title, content, cat) to agentTag
                onSaveMemory(title, content, cat, agentTag, editingEntry?.id, false)
                showEditor = false
            },
            onDismiss = { showEditor = false }
        )
    }

    if (showVideoDialog) {
        CreatorVideoDialog(
            onSave = { title, sponsor, due, notes, stage ->
                onSaveVideo(title, sponsor, due, notes, stage)
                showVideoDialog = false
            },
            onDismiss = { showVideoDialog = false }
        )
    }

    backupZipDialogMode?.let { zipMode ->
        AlertDialog(
            onDismissRequest = { backupZipDialogMode = null },
            containerColor = ObsidianCard,
            title = {
                Text(
                    if (zipMode == "EXPORT") "Export ZIP Backup" else "Restore ZIP Backup",
                    color = HudWhite
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (zipMode == "EXPORT") {
                            "Optional AES-256 passphrase. Leave blank for plain readable ZIP (memories + pipeline + tasks + diagnostics)."
                        } else {
                            "Enter the passphrase if this ZIP archive was encrypted, or leave blank for plain ZIP."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = HudSilver
                    )
                    OutlinedTextField(
                        value = zipPassphrase,
                        onValueChange = { zipPassphrase = it },
                        label = { Text("Passphrase (Optional)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("zip_passphrase_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val pass = zipPassphrase
                        backupZipDialogMode = null
                        if (zipMode == "EXPORT") onExportBackupZip(pass) else onImportBackupZip(pass)
                    },
                    modifier = Modifier.testTag("zip_confirm_button")
                ) {
                    Text(if (zipMode == "EXPORT") "SAVE ZIP" else "SELECT ZIP", color = StatusEmerald)
                }
            },
            dismissButton = {
                TextButton(onClick = { backupZipDialogMode = null }) { Text("CANCEL", color = HudSilver) }
            }
        )
    }

    uiState.pendingMemoryConflict?.let { conflict ->
        val (titleText, bodyText, existing) = when (conflict) {
            is MemorySaveResult.DuplicateDetected -> Triple(
                "Duplicate Memory Detected",
                "An identical memory already exists: \"${conflict.existing.title}\". Save anyway?",
                conflict.existing
            )
            is MemorySaveResult.ContradictionDetected -> Triple(
                "Possible Contradiction",
                "You already saved \"${conflict.existing.title}\" as \"${conflict.existing.content}\". Save the new value too?",
                conflict.existing
            )
            else -> return@let
        }
        AlertDialog(
            onDismissRequest = onClearConflict,
            containerColor = ObsidianCard,
            title = { Text(titleText, color = StatusAmber) },
            text = { Text(bodyText, color = HudWhite) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDraft?.let { (triple, tag) ->
                            onSaveMemory(triple.first, triple.second, triple.third, tag, null, true)
                        } ?: onSaveMemory(existing.title, existing.content, MemoryCategory.PERSONAL, existing.agentTag, null, true)
                        onClearConflict()
                    }
                ) { Text("SAVE ANYWAY", color = StatusEmerald) }
            },
            dismissButton = {
                TextButton(onClick = onClearConflict) { Text("CANCEL", color = HudSilver) }
            }
        )
    }
}

@Composable
private fun CategoryFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val accents = LocalHudAccents.current
    Surface(
        onClick = onClick,
        shape = accents.buttonShape,
        color = if (selected) accents.primaryGlow.copy(alpha = 0.22f) else ObsidianCard.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, if (selected) accents.primaryGlow else accents.cardBorder),
        modifier = Modifier.height(48.dp)
    ) {
        Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) HudWhite else HudSilver)
        }
    }
}

@Composable
private fun MemoryItemCard(
    entry: MemoryEntry,
    onToggleApproval: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val accents = LocalHudAccents.current
    val ownerMode = CoreVisualMode.entries.firstOrNull { it.name.equals(entry.agentTag, ignoreCase = true) }
        ?: CoreVisualMode.MAYA
    HudGlassCard(
        highlightBorder = entry.approved,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusBadge(label = ownerMode.displayName, activeColor = ownerMode.primaryGlow)
                        Text(
                            text = entry.category,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = accents.secondaryGlow
                        )
                    }
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = HudWhite
                    )
                }
                Row {
                    IconButton(onClick = onToggleApproval) {
                        Icon(
                            imageVector = if (entry.approved) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                            contentDescription = "Toggle AI access",
                            tint = if (entry.approved) StatusEmerald else HudMuted
                        )
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit memory", tint = HudSilver)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete memory", tint = StatusError)
                    }
                }
            }
            Text(entry.content, style = MaterialTheme.typography.bodyLarge, color = HudSilver)
        }
    }
}

@Composable
private fun MemoryEditorDialog(
    existing: MemoryEntry?,
    defaultAgent: String,
    onSave: (String, String, MemoryCategory, String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var content by remember { mutableStateOf(existing?.content.orEmpty()) }
    var agentTag by remember { mutableStateOf(existing?.agentTag ?: defaultAgent) }
    var category by remember {
        mutableStateOf(
            runCatching { MemoryCategory.valueOf(existing?.category ?: MemoryCategory.PERSONAL.name) }
                .getOrDefault(MemoryCategory.PERSONAL)
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = { Text(if (existing == null) "Add Agent Memory" else "Edit Memory", color = HudWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title / Topic") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Details") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Assign Owner Agent", style = MaterialTheme.typography.labelSmall, color = HudSilver)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CoreVisualMode.entries) { ag ->
                        CategoryFilterChip(ag.displayName, agentTag == ag.name) { agentTag = ag.name }
                    }
                }
                Text("Category", style = MaterialTheme.typography.labelSmall, color = HudSilver)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MemoryCategory.entries) { cat ->
                        CategoryFilterChip(cat.label, category == cat) { category = cat }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (title.isNotBlank() && content.isNotBlank()) {
                        onSave(title, content, category, agentTag)
                    }
                }
            ) { Text("SAVE", color = StatusEmerald) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = HudSilver) }
        }
    )
}

@Composable
private fun CreatorVideoDialog(
    onSave: (String, String, String, String, CreatorVideoStage) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var sponsor by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var stage by remember { mutableStateOf(CreatorVideoStage.IDEA) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = { Text("Add Creator Video", color = HudWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Video Title / Idea") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sponsor,
                    onValueChange = { sponsor = it },
                    label = { Text("Sponsor (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it },
                    label = { Text("Due Date (e.g. 2026-01-15)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Script / SEO Notes") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CreatorVideoStage.entries) { st ->
                        CategoryFilterChip(st.label.uppercase(), stage == st) { stage = st }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (title.isNotBlank()) onSave(title, sponsor, dueDate, notes, stage)
                }
            ) { Text("SAVE", color = StatusEmerald) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = HudSilver) }
        }
    )
}
