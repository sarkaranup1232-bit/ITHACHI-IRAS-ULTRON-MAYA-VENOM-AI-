package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.ApiConnectionState
import com.example.core.ApiProviderId
import com.example.core.ApiProviderPublicConfig
import com.example.core.TokenHealth
import com.example.ui.theme.HudMuted
import com.example.ui.theme.HudSilver
import com.example.ui.theme.HudWhite
import com.example.ui.theme.LocalHudAccents
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusError

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ApiProviderVaultCard(
    config: ApiProviderPublicConfig,
    initiallyExpanded: Boolean = false,
    onToggleEnabled: (Boolean) -> Unit,
    onSaveConfig: (
        newPrimaryKeyOrNull: String?,
        newSecondarySecretOrNull: String?,
        extra1: String,
        extra2: String,
        extra3: String,
        extra4: String,
        backendProxyUrl: String,
        tokenExpiryDays: Int?
    ) -> Unit,
    onTestConnection: () -> Unit,
    onRevealSecretForView: (secondary: Boolean) -> String,
    onCopySecret: (secondary: Boolean) -> Unit,
    onClearSecrets: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalHudAccents.current
    val provider = config.id

    var expanded by remember(provider) { mutableStateOf(initiallyExpanded) }
    var primaryDraft by remember(provider) { mutableStateOf("") }
    var secondaryDraft by remember(provider) { mutableStateOf("") }
    var showPrimaryPlain by remember(provider) { mutableStateOf(false) }
    var showSecondaryPlain by remember(provider) { mutableStateOf(false) }
    var revealedPrimary by remember(provider, config.maskedPrimaryKey) { mutableStateOf<String?>(null) }
    var revealedSecondary by remember(provider, config.maskedSecondarySecret) { mutableStateOf<String?>(null) }

    var extra1Draft by remember(provider, config.extraField1Value) { mutableStateOf(config.extraField1Value) }
    var extra2Draft by remember(provider, config.extraField2Value) { mutableStateOf(config.extraField2Value) }
    var extra3Draft by remember(provider, config.extraField3Value) { mutableStateOf(config.extraField3Value) }
    var extra4Draft by remember(provider, config.extraField4Value) { mutableStateOf(config.extraField4Value) }
    var proxyDraft by remember(provider, config.backendProxyUrl) { mutableStateOf(config.backendProxyUrl) }
    var selectedExpiryDays by remember(provider, config.tokenExpiresAtMillis) {
        mutableStateOf<Int?>(null)
    }

    val statusColor = when (config.connectionState) {
        ApiConnectionState.CONNECTED -> StatusEmerald
        ApiConnectionState.TESTING -> accents.secondaryGlow
        ApiConnectionState.INVALID_KEY, ApiConnectionState.ERROR -> StatusError
        ApiConnectionState.UNKNOWN -> if (config.isConfigured) StatusAmber else HudMuted
    }
    val tokenHealth = config.tokenHealth()

    HudGlassCard(
        highlightBorder = config.enabled && config.connectionState == ApiConnectionState.CONNECTED,
        modifier = modifier
            .fillMaxWidth()
            .testTag("provider_card_${provider.name}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Header row (tap to expand/collapse)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .testTag("provider_header_${provider.name}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Key,
                            contentDescription = null,
                            tint = if (config.enabled) accents.primaryGlow else HudMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = provider.displayName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = HudWhite
                        )
                    }
                    Text(
                        text = provider.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = HudSilver
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StatusBadge(label = provider.category.label.uppercase(), activeColor = accents.secondaryGlow)
                        StatusBadge(label = config.connectionState.label, activeColor = statusColor)
                        if (tokenHealth == TokenHealth.EXPIRING_SOON || tokenHealth == TokenHealth.EXPIRED) {
                            val daysLeft = config.daysUntilExpiry()
                            val label = if (tokenHealth == TokenHealth.EXPIRED) "TOKEN EXPIRED"
                            else "EXPIRES IN ${daysLeft?.coerceAtLeast(1L) ?: 1}D"
                            StatusBadge(label = label, activeColor = if (tokenHealth == TokenHealth.EXPIRED) StatusError else StatusAmber)
                        } else if (tokenHealth == TokenHealth.HEALTHY) {
                            StatusBadge(label = "TOKEN OK", activeColor = StatusEmerald)
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = config.enabled,
                        onCheckedChange = onToggleEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianVoid,
                            checkedTrackColor = StatusEmerald
                        ),
                        modifier = Modifier.testTag("provider_switch_${provider.name}")
                    )
                    IconButton(
                        onClick = { expanded = !expanded },
                        modifier = Modifier.testTag("provider_expand_${provider.name}")
                    ) {
                        Icon(
                            imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (expanded) "Collapse ${provider.displayName}" else "Expand ${provider.displayName}",
                            tint = HudSilver
                        )
                    }
                }
            }

            // Compact summary line when collapsed
            if (!expanded) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (config.hasPrimaryKey) "Vault: ${config.maskedPrimaryKey}" else "No secret saved",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (config.hasPrimaryKey) HudSilver else HudMuted
                    )
                    Text(
                        text = "Checked: ${config.lastTestedAt}",
                        style = MaterialTheme.typography.labelSmall,
                        color = HudMuted
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Status readout box
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianVoid.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = config.lastStatusMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = HudWhite
                            )
                            Text(
                                text = "Last checked: ${config.lastTestedAt} • Vault Storage: Android Keystore AES-256-GCM",
                                style = MaterialTheme.typography.labelSmall,
                                color = HudMuted
                            )
                        }
                    }

                    // Primary Secret Field (Masked immediately after save, Eye to show/hide, Copy button)
                    val displayPrimaryValue = if (primaryDraft.isNotEmpty()) {
                        primaryDraft
                    } else if (showPrimaryPlain && revealedPrimary != null) {
                        revealedPrimary.orEmpty()
                    } else {
                        ""
                    }
                    OutlinedTextField(
                        value = displayPrimaryValue,
                        onValueChange = {
                            revealedPrimary = null
                            primaryDraft = it
                        },
                        label = { Text(provider.primaryKeyLabel) },
                        placeholder = {
                            Text(
                                text = if (config.hasPrimaryKey) {
                                    "Saved (${config.maskedPrimaryKey}) — type to replace"
                                } else {
                                    provider.primaryKeyPlaceholder
                                },
                                color = HudMuted
                            )
                        },
                        singleLine = true,
                        visualTransformation = if (showPrimaryPlain) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        val nextShow = !showPrimaryPlain
                                        showPrimaryPlain = nextShow
                                        if (nextShow && primaryDraft.isEmpty() && config.hasPrimaryKey) {
                                            revealedPrimary = onRevealSecretForView(false)
                                        }
                                    },
                                    modifier = Modifier.testTag("toggle_eye_${provider.name}")
                                ) {
                                    Icon(
                                        imageVector = if (showPrimaryPlain) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (showPrimaryPlain) "Hide secret" else "Show secret",
                                        tint = accents.primaryGlow
                                    )
                                }
                                IconButton(
                                    onClick = { onCopySecret(false) },
                                    modifier = Modifier.testTag("copy_secret_${provider.name}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "Copy ${provider.primaryKeyLabel}",
                                        tint = accents.secondaryGlow
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accents.primaryGlow,
                            unfocusedBorderColor = accents.cardBorder,
                            focusedTextColor = HudWhite,
                            unfocusedTextColor = HudWhite,
                            cursorColor = accents.primaryGlow
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("primary_key_input_${provider.name}")
                    )

                    // Optional Secondary Secret Field (Meta App Secret / Drive Refresh Token)
                    provider.secondarySecretLabel?.let { secLabel ->
                        val displaySecValue = if (secondaryDraft.isNotEmpty()) {
                            secondaryDraft
                        } else if (showSecondaryPlain && revealedSecondary != null) {
                            revealedSecondary.orEmpty()
                        } else {
                            ""
                        }
                        OutlinedTextField(
                            value = displaySecValue,
                            onValueChange = {
                                revealedSecondary = null
                                secondaryDraft = it
                            },
                            label = { Text(secLabel) },
                            placeholder = {
                                Text(
                                    text = if (config.hasSecondarySecret) {
                                        "Saved (${config.maskedSecondarySecret}) — type to replace"
                                    } else {
                                        "Enter $secLabel"
                                    },
                                    color = HudMuted
                                )
                            },
                            singleLine = true,
                            visualTransformation = if (showSecondaryPlain) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            val nextShow = !showSecondaryPlain
                                            showSecondaryPlain = nextShow
                                            if (nextShow && secondaryDraft.isEmpty() && config.hasSecondarySecret) {
                                                revealedSecondary = onRevealSecretForView(true)
                                            }
                                        },
                                        modifier = Modifier.testTag("toggle_sec_eye_${provider.name}")
                                    ) {
                                        Icon(
                                            imageVector = if (showSecondaryPlain) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (showSecondaryPlain) "Hide $secLabel" else "Show $secLabel",
                                            tint = accents.primaryGlow
                                        )
                                    }
                                    IconButton(
                                        onClick = { onCopySecret(true) },
                                        modifier = Modifier.testTag("copy_sec_${provider.name}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ContentCopy,
                                            contentDescription = "Copy $secLabel",
                                            tint = accents.secondaryGlow
                                        )
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accents.primaryGlow,
                                unfocusedBorderColor = accents.cardBorder,
                                focusedTextColor = HudWhite,
                                unfocusedTextColor = HudWhite,
                                cursorColor = accents.primaryGlow
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("secondary_secret_input_${provider.name}")
                        )
                    }

                    // Dynamic Extra Fields (Base URL, CX ID, Client ID, Meta App ID, FB Page ID, IG Business ID, Webhook Verify Token)
                    provider.extraField1Label?.let { label ->
                        OutlinedTextField(
                            value = extra1Draft,
                            onValueChange = { extra1Draft = it },
                            label = { Text(label) },
                            placeholder = { Text(provider.extraField1Placeholder, color = HudMuted) },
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
                                .testTag("extra1_input_${provider.name}")
                        )
                    }

                    provider.extraField2Label?.let { label ->
                        OutlinedTextField(
                            value = extra2Draft,
                            onValueChange = { extra2Draft = it },
                            label = { Text(label) },
                            placeholder = { Text(provider.extraField2Placeholder, color = HudMuted) },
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
                                .testTag("extra2_input_${provider.name}")
                        )
                    }

                    provider.extraField3Label?.let { label ->
                        OutlinedTextField(
                            value = extra3Draft,
                            onValueChange = { extra3Draft = it },
                            label = { Text(label) },
                            placeholder = { Text(provider.extraField3Placeholder, color = HudMuted) },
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
                                .testTag("extra3_input_${provider.name}")
                        )
                    }

                    provider.extraField4Label?.let { label ->
                        OutlinedTextField(
                            value = extra4Draft,
                            onValueChange = { extra4Draft = it },
                            label = { Text(label) },
                            placeholder = { Text(provider.extraField4Placeholder, color = HudMuted) },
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
                                .testTag("extra4_input_${provider.name}")
                        )
                    }

                    // Optional Backend Proxy / Vault URL hook
                    OutlinedTextField(
                        value = proxyDraft,
                        onValueChange = { proxyDraft = it },
                        label = { Text("Backend Vault / Proxy URL (Optional)") },
                        placeholder = { Text("https://your-backend-vault.example.com", color = HudMuted) },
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
                            .testTag("proxy_input_${provider.name}")
                    )

                    // Token Expiry Reminder Window (for OAuth / Meta Long-Lived tokens)
                    if (provider.supportsTokenExpiry) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.Warning, contentDescription = null, tint = StatusAmber, modifier = Modifier.size(16.dp))
                                Text(
                                    text = if (provider == ApiProviderId.META_GRAPH) {
                                        "Long-Lived Token Refresh Window (auto-updated if App ID+Secret checked)"
                                    } else {
                                        "OAuth Token Expiry Reminder Window"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HudSilver
                                )
                            }
                            val dayOptions = listOf(7 to "7 Days", 30 to "30 Days", 60 to "60 Days (Meta LL)")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                dayOptions.forEach { (days, label) ->
                                    val selected = selectedExpiryDays == days
                                    Surface(
                                        onClick = { selectedExpiryDays = if (selected) null else days },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) accents.primaryGlow.copy(alpha = 0.22f) else ObsidianVoid.copy(alpha = 0.6f),
                                        border = BorderStroke(1.dp, if (selected) accents.primaryGlow else accents.cardBorder),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                            Text(label, style = MaterialTheme.typography.labelSmall, color = HudWhite)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Action Buttons: Save Securely, Test Connection, Wipe Secrets
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                val keyUpdate = primaryDraft.trim().takeIf { it.isNotEmpty() }
                                val secUpdate = secondaryDraft.trim().takeIf { it.isNotEmpty() }
                                onSaveConfig(
                                    keyUpdate,
                                    secUpdate,
                                    extra1Draft,
                                    extra2Draft,
                                    extra3Draft,
                                    extra4Draft,
                                    proxyDraft,
                                    selectedExpiryDays
                                )
                                // Immediately mask & clear raw draft buffer after saving securely
                                primaryDraft = ""
                                secondaryDraft = ""
                                revealedPrimary = null
                                revealedSecondary = null
                                showPrimaryPlain = false
                                showSecondaryPlain = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accents.primaryGlow, contentColor = ObsidianVoid),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("save_securely_${provider.name}")
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("SAVE SECURELY", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                        }

                        OutlinedButton(
                            onClick = onTestConnection,
                            enabled = config.connectionState != ApiConnectionState.TESTING,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, accents.secondaryGlow.copy(alpha = 0.8f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("test_connection_${provider.name}")
                        ) {
                            if (config.connectionState == ApiConnectionState.TESTING) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = accents.secondaryGlow
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("PINGING...", style = MaterialTheme.typography.labelMedium, color = HudWhite)
                            } else {
                                Icon(Icons.Filled.NetworkCheck, contentDescription = null, tint = accents.secondaryGlow, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("TEST LINK", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                            }
                        }

                        if (config.hasPrimaryKey || config.hasSecondarySecret) {
                            IconButton(
                                onClick = {
                                    primaryDraft = ""
                                    secondaryDraft = ""
                                    revealedPrimary = null
                                    revealedSecondary = null
                                    onClearSecrets()
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("clear_secret_${provider.name}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Wipe ${provider.displayName} secrets",
                                    tint = StatusError
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
