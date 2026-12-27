package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ApiHubSummary
import com.example.core.ApiProviderCategory
import com.example.core.ApiProviderId
import com.example.core.ApiProviderPublicConfig
import com.example.core.MetaLinkStatus
import com.example.core.SocialActivityLogEntry
import com.example.core.SocialPostDraft
import com.example.ui.components.ApiProviderVaultCard
import com.example.ui.components.HudGlassCard
import com.example.ui.components.SocialManagerSection
import com.example.ui.components.StatusBadge
import com.example.ui.theme.HudMuted
import com.example.ui.theme.HudSilver
import com.example.ui.theme.HudWhite
import com.example.ui.theme.LocalHudAccents
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusError
import com.example.ui.theme.neonGlow

/**
 * Central "Data & API Hub" dashboard screen for managing AI Agent APIs & Meta (FB/IG) integrations.
 *
 * Navigation: Reached via the bottom NavigationBar / NavigationRail tab ("API HUB", route = "data_hub")
 * or directly from AccessCenterScreen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DataApiHubScreen(
    providers: List<ApiProviderPublicConfig>,
    summary: ApiHubSummary,
    isTestingAll: Boolean,
    metaLinkStatus: MetaLinkStatus,
    socialDrafts: List<SocialPostDraft>,
    socialActivityLogs: List<SocialActivityLogEntry>,
    pickedSocialImageUri: String,
    socialPayloadPreview: String?,
    isPublishingSocial: Boolean,
    onTestAllConnections: () -> Unit,
    onToggleProviderEnabled: (ApiProviderId, Boolean) -> Unit,
    onSaveProviderConfig: (
        id: ApiProviderId,
        newPrimaryKeyOrNull: String?,
        newSecondarySecretOrNull: String?,
        extra1: String,
        extra2: String,
        extra3: String,
        extra4: String,
        backendProxyUrl: String,
        tokenExpiryDays: Int?
    ) -> Unit,
    onTestProviderConnection: (ApiProviderId) -> Unit,
    onRevealSecretForView: (ApiProviderId, secondary: Boolean) -> String,
    onCopySecret: (ApiProviderId, secondary: Boolean) -> Unit,
    onClearProviderSecrets: (ApiProviderId) -> Unit,
    onPickSocialPhoto: () -> Unit,
    onSaveSocialDraft: (SocialPostDraft) -> Unit,
    onDeleteSocialDraft: (String) -> Unit,
    onTestSocialPayload: (SocialPostDraft) -> Unit,
    onPublishSocialNow: (SocialPostDraft) -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalHudAccents.current
    var activeSubTab by rememberSaveable { mutableIntStateOf(0) } // 0 = API Vault, 1 = Social Manager
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf<ApiProviderCategory?>(null) }

    val filteredProviders = providers.filter { it.matchesQuery(searchQuery, selectedCategory) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // Screen Title Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = accents.buttonShape,
                color = accents.primaryGlow.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, accents.primaryGlow.copy(alpha = 0.75f)),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Hub,
                        contentDescription = null,
                        tint = accents.primaryGlow,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "DATA & API HUB",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        .neonGlow(accents.primaryGlow, blur = 16f, alpha = 0.85f),
                    color = HudWhite
                )
                Text(
                    text = "Encrypted Key Vault • Live Diagnostics • Social Manager",
                    style = MaterialTheme.typography.labelSmall,
                    color = accents.secondaryGlow
                )
            }
            StatusBadge(label = "AES-256 VAULT", activeColor = StatusEmerald)
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Sub-Tab Switcher: API VAULT | SOCIAL MANAGER
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val vaultSelected = activeSubTab == 0
            val socialSelected = activeSubTab == 1
            Surface(
                onClick = { activeSubTab = 0 },
                shape = RoundedCornerShape(12.dp),
                color = if (vaultSelected) accents.primaryGlow.copy(alpha = 0.24f) else ObsidianVoid.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, if (vaultSelected) accents.primaryGlow else accents.cardBorder),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("hub_subtab_vault")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "API KEY VAULT",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (vaultSelected) HudWhite else HudSilver
                    )
                }
            }

            Surface(
                onClick = { activeSubTab = 1 },
                shape = RoundedCornerShape(12.dp),
                color = if (socialSelected) accents.primaryGlow.copy(alpha = 0.24f) else ObsidianVoid.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, if (socialSelected) accents.primaryGlow else accents.cardBorder),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("hub_subtab_social")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "SOCIAL MANAGER",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (socialSelected) HudWhite else HudSilver
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Master Status Banner (Global Hub Controls)
        HudGlassCard(
            highlightBorder = summary.activeCount > 0,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .testTag("hub_global_status_banner")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(18.dp))
                        Text(
                            text = "GLOBAL HUB STATUS",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = HudWhite
                        )
                    }
                    Button(
                        onClick = onTestAllConnections,
                        enabled = !isTestingAll,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accents.secondaryGlow, contentColor = ObsidianVoid),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("hub_test_all_button")
                    ) {
                        if (isTestingAll) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ObsidianVoid)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("TESTING ALL...", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                        } else {
                            Icon(Icons.Filled.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("TEST ALL CONNECTIONS", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusBadge(
                        label = "CONFIGURED: ${summary.configuredCount}/${summary.totalProviders}",
                        activeColor = accents.primaryGlow
                    )
                    StatusBadge(
                        label = "ACTIVE FOR AGENT: ${summary.activeCount}",
                        activeColor = if (summary.activeCount > 0) StatusEmerald else StatusAmber
                    )
                    StatusBadge(
                        label = "FAILING: ${summary.failingCount}",
                        activeColor = if (summary.failingCount > 0) StatusError else HudMuted
                    )
                    StatusBadge(
                        label = "EXPIRING/EXPIRED: ${summary.expiringOrExpiredCount}",
                        activeColor = if (summary.expiringOrExpiredCount > 0) StatusAmber else HudMuted
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (activeSubTab == 0) {
            // Search & Filter Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search API providers") },
                    placeholder = { Text("Gemini, OpenRouter, Search, YouTube, Drive, Meta…", color = HudMuted) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = accents.primaryGlow) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = HudSilver)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accents.primaryGlow,
                        unfocusedBorderColor = accents.cardBorder,
                        focusedTextColor = HudWhite,
                        unfocusedTextColor = HudWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hub_search_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val allSelected = selectedCategory == null
                    Surface(
                        onClick = { selectedCategory = null },
                        shape = RoundedCornerShape(50),
                        color = if (allSelected) accents.primaryGlow.copy(alpha = 0.24f) else ObsidianVoid.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, if (allSelected) accents.primaryGlow else accents.cardBorder),
                        modifier = Modifier.height(48.dp).testTag("hub_filter_ALL")
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                            Text("All (${providers.size})", style = MaterialTheme.typography.labelSmall, color = HudWhite)
                        }
                    }

                    ApiProviderCategory.entries.forEach { cat ->
                        val selected = selectedCategory == cat
                        Surface(
                            onClick = { selectedCategory = if (selected) null else cat },
                            shape = RoundedCornerShape(50),
                            color = if (selected) accents.primaryGlow.copy(alpha = 0.24f) else ObsidianVoid.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, if (selected) accents.primaryGlow else accents.cardBorder),
                            modifier = Modifier.height(48.dp).testTag("hub_filter_${cat.name}")
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                Text(cat.label, style = MaterialTheme.typography.labelSmall, color = HudWhite)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Dynamic Collapsible Provider Cards
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filteredProviders.isEmpty()) {
                    HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "No API providers match \"$searchQuery\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = HudMuted,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    filteredProviders.forEach { config ->
                        ApiProviderVaultCard(
                            config = config,
                            onToggleEnabled = { enabled -> onToggleProviderEnabled(config.id, enabled) },
                            onSaveConfig = { pk, sec, e1, e2, e3, e4, proxy, expDays ->
                                onSaveProviderConfig(config.id, pk, sec, e1, e2, e3, e4, proxy, expDays)
                            },
                            onTestConnection = { onTestProviderConnection(config.id) },
                            onRevealSecretForView = { sec -> onRevealSecretForView(config.id, sec) },
                            onCopySecret = { sec -> onCopySecret(config.id, sec) },
                            onClearSecrets = { onClearProviderSecrets(config.id) }
                        )
                    }
                }
            }
        } else {
            // Social Manager Sub-Tab (Facebook & Instagram Control Panel)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
            ) {
                SocialManagerSection(
                    linkStatus = metaLinkStatus,
                    drafts = socialDrafts,
                    activityLogs = socialActivityLogs,
                    pickedLocalImageUri = pickedSocialImageUri,
                    payloadPreviewText = socialPayloadPreview,
                    isPublishing = isPublishingSocial,
                    onRefreshMetaLink = { onTestProviderConnection(ApiProviderId.META_GRAPH) },
                    onPickPhoto = onPickSocialPhoto,
                    onSaveDraft = onSaveSocialDraft,
                    onDeleteDraft = onDeleteSocialDraft,
                    onTestPayload = onTestSocialPayload,
                    onPublishNow = onPublishSocialNow
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}
