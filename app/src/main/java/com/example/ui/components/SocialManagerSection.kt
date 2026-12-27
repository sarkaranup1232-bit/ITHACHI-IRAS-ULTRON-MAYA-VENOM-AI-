package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.MetaLinkStatus
import com.example.core.SocialActivityLogEntry
import com.example.core.SocialPostDraft
import com.example.core.SocialTargetPlatform
import com.example.ui.theme.HudMuted
import com.example.ui.theme.HudSilver
import com.example.ui.theme.HudWhite
import com.example.ui.theme.LocalHudAccents
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusError
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SocialManagerSection(
    linkStatus: MetaLinkStatus,
    drafts: List<SocialPostDraft>,
    activityLogs: List<SocialActivityLogEntry>,
    pickedLocalImageUri: String,
    payloadPreviewText: String?,
    isPublishing: Boolean,
    onRefreshMetaLink: () -> Unit,
    onPickPhoto: () -> Unit,
    onSaveDraft: (SocialPostDraft) -> Unit,
    onDeleteDraft: (String) -> Unit,
    onTestPayload: (SocialPostDraft) -> Unit,
    onPublishNow: (SocialPostDraft) -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalHudAccents.current
    var editingDraftId by rememberSaveable { mutableStateOf(UUID.randomUUID().toString()) }
    var caption by rememberSaveable { mutableStateOf("") }
    var publicImageUrl by rememberSaveable { mutableStateOf("") }
    var platform by rememberSaveable { mutableStateOf(SocialTargetPlatform.BOTH) }
    var showPreviewCard by rememberSaveable { mutableStateOf(false) }

    fun currentDraft() = SocialPostDraft(
        id = editingDraftId,
        caption = caption,
        localMediaUriString = pickedLocalImageUri,
        publicImageUrl = publicImageUrl,
        platform = platform
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Account Link Status Card (Facebook Page + Instagram Business + Long-Lived Token Refresh Reminder)
        HudGlassCard(
            highlightBorder = linkStatus.facebookConnected || linkStatus.instagramConnected,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("social_account_link_card")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Link, contentDescription = null, tint = accents.primaryGlow)
                        Text(
                            text = "META ACCOUNT LINK STATUS",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = HudWhite
                        )
                    }
                    IconButton(
                        onClick = onRefreshMetaLink,
                        modifier = Modifier.testTag("refresh_meta_link_btn")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Verify Meta accounts", tint = accents.secondaryGlow)
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusBadge(
                        label = if (linkStatus.facebookConnected) "FB: ${linkStatus.facebookPageName}" else "FB: NOT LINKED",
                        activeColor = if (linkStatus.facebookConnected) StatusEmerald else StatusAmber
                    )
                    StatusBadge(
                        label = if (linkStatus.instagramConnected) "IG: ${linkStatus.instagramHandle}" else "IG: NOT LINKED",
                        activeColor = if (linkStatus.instagramConnected) StatusEmerald else StatusAmber
                    )
                }

                Text(
                    text = linkStatus.tokenRefreshReminder,
                    style = MaterialTheme.typography.labelSmall,
                    color = HudSilver
                )
                Text(
                    text = "Last checked: ${linkStatus.lastCheckedAt}",
                    style = MaterialTheme.typography.labelSmall,
                    color = HudMuted
                )
            }
        }

        // 2. Post Composer & Preview Card
        HudGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("social_composer_card")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "POST DRAFT & QUEUE COMPOSER",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = HudWhite
                    )
                    Surface(
                        onClick = { showPreviewCard = !showPreviewCard },
                        shape = RoundedCornerShape(10.dp),
                        color = accents.secondaryGlow.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, accents.secondaryGlow.copy(alpha = 0.65f)),
                        modifier = Modifier.height(48.dp).testTag("toggle_post_preview_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.Preview, contentDescription = null, tint = accents.secondaryGlow, modifier = Modifier.size(16.dp))
                            Text(if (showPreviewCard) "HIDE PREVIEW" else "PREVIEW", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                        }
                    }
                }

                // Target Platform Toggle: Facebook / Instagram / Both
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SocialTargetPlatform.entries.forEach { target ->
                        val selected = platform == target
                        Surface(
                            onClick = { platform = target },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) accents.primaryGlow.copy(alpha = 0.24f) else ObsidianVoid.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, if (selected) accents.primaryGlow else accents.cardBorder),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("platform_toggle_${target.name}")
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = target.label,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) HudWhite else HudSilver
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text("Post Caption") },
                    placeholder = { Text("Write or paste your Facebook / Instagram caption…", color = HudMuted) },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accents.primaryGlow,
                        unfocusedBorderColor = accents.cardBorder,
                        focusedTextColor = HudWhite,
                        unfocusedTextColor = HudWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("social_caption_input")
                )

                // Image attachment: Android Photo Picker + Public HTTPS Image URL (for IG Graph API)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onPickPhoto,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, accents.primaryGlow.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("social_pick_photo_btn")
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, tint = accents.primaryGlow, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ATTACH PHOTO", style = MaterialTheme.typography.labelMedium, color = HudWhite)
                    }
                    Text(
                        text = if (pickedLocalImageUri.isNotBlank()) "Local photo attached" else "No local photo chosen",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (pickedLocalImageUri.isNotBlank()) StatusEmerald else HudMuted,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (pickedLocalImageUri.isNotBlank() || publicImageUrl.isNotBlank()) {
                    AsyncImage(
                        model = publicImageUrl.ifBlank { pickedLocalImageUri },
                        contentDescription = "Attached post media preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }

                OutlinedTextField(
                    value = publicImageUrl,
                    onValueChange = { publicImageUrl = it },
                    label = { Text("Public HTTPS Image URL (Required for IG Graph Publish)") },
                    placeholder = { Text("https://cdn.example.com/post.jpg", color = HudMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accents.secondaryGlow,
                        unfocusedBorderColor = accents.cardBorder,
                        focusedTextColor = HudWhite,
                        unfocusedTextColor = HudWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("social_public_image_url_input")
                )

                // Live Preview Mockup
                if (showPreviewCard) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ObsidianVoid.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, accents.secondaryGlow.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("social_live_preview_card")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "PREVIEW • ${platform.label.uppercase()}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accents.secondaryGlow
                            )
                            Text(
                                text = caption.ifBlank { "(No caption entered yet)" },
                                style = MaterialTheme.typography.bodySmall,
                                color = HudWhite
                            )
                        }
                    }
                }

                // Payload test output preview (sanitized)
                if (!payloadPreviewText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianVoid.copy(alpha = 0.8f),
                        border = BorderStroke(1.dp, accents.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = payloadPreviewText,
                            style = MaterialTheme.typography.labelSmall,
                            color = HudSilver,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // Save Draft / Test Payload / Publish Now Buttons
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onSaveDraft(currentDraft())
                            editingDraftId = UUID.randomUUID().toString()
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, accents.primaryGlow),
                        modifier = Modifier.height(48.dp).testTag("social_save_draft_btn")
                    ) {
                        Icon(Icons.Filled.BookmarkAdd, contentDescription = null, tint = accents.primaryGlow, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("SAVE DRAFT", style = MaterialTheme.typography.labelMedium, color = HudWhite)
                    }

                    OutlinedButton(
                        onClick = { onTestPayload(currentDraft()) },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, accents.secondaryGlow),
                        modifier = Modifier.height(48.dp).testTag("social_test_payload_btn")
                    ) {
                        Icon(Icons.Filled.Science, contentDescription = null, tint = accents.secondaryGlow, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("TEST PAYLOAD", style = MaterialTheme.typography.labelMedium, color = HudWhite)
                    }

                    Button(
                        onClick = { onPublishNow(currentDraft()) },
                        enabled = !isPublishing,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StatusEmerald, contentColor = ObsidianVoid),
                        modifier = Modifier.height(48.dp).testTag("social_publish_now_btn")
                    ) {
                        if (isPublishing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ObsidianVoid)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("PUBLISHING...", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                        } else {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("PUBLISH NOW", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }

        // 3. Draft & Queue List
        HudGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("social_draft_queue_card")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "DRAFT & QUEUE MANAGER (${drafts.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = HudWhite
                )
                if (drafts.isEmpty()) {
                    Text(
                        text = "No queued drafts yet. Compose a post above and tap Save Draft.",
                        style = MaterialTheme.typography.labelSmall,
                        color = HudMuted
                    )
                } else {
                    drafts.forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ObsidianVoid.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, accents.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusBadge(label = item.platform.label.uppercase(), activeColor = accents.secondaryGlow)
                                        StatusBadge(
                                            label = item.statusLabel,
                                            activeColor = if (item.statusLabel.contains("PUBLISH")) StatusEmerald else StatusAmber
                                        )
                                    }
                                    Text(
                                        text = item.caption.ifBlank { "(Image-only post)" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = HudWhite,
                                        maxLines = 2
                                    )
                                    if (item.updatedAt.isNotBlank()) {
                                        Text("Updated: ${item.updatedAt}", style = MaterialTheme.typography.labelSmall, color = HudMuted)
                                    }
                                }
                                Row {
                                    IconButton(
                                        onClick = {
                                            editingDraftId = item.id
                                            caption = item.caption
                                            publicImageUrl = item.publicImageUrl
                                            platform = item.platform
                                        },
                                        modifier = Modifier.testTag("edit_draft_${item.id}")
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit draft", tint = accents.primaryGlow)
                                    }
                                    IconButton(
                                        onClick = { onDeleteDraft(item.id) },
                                        modifier = Modifier.testTag("delete_draft_${item.id}")
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete draft", tint = StatusError)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Social API Activity Log
        HudGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("social_activity_log_card")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "META GRAPH ACTIVITY LOG",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = HudWhite
                )
                if (activityLogs.isEmpty()) {
                    Text(
                        text = "No Meta Graph API actions logged yet.",
                        style = MaterialTheme.typography.labelSmall,
                        color = HudMuted
                    )
                } else {
                    activityLogs.take(10).forEach { log ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ObsidianVoid.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, if (log.isSuccess) StatusEmerald.copy(alpha = 0.45f) else StatusError.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = if (log.isSuccess) StatusEmerald else StatusError,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${log.timestamp} • ${log.action} (${log.platform})",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = HudWhite
                                    )
                                    Text(
                                        text = log.summary,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = HudSilver
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
