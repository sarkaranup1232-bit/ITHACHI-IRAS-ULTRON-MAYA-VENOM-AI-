package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwipeDown
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.CoreVisualMode
import com.example.ui.theme.HudSilver
import com.example.ui.theme.HudWhite
import com.example.ui.theme.LocalHudAccents
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.neonGlow

/**
 * Interactive visual guide & live control hub showcasing the two integrated GitHub
 * agent inspirations (KenKaiii/Roamies + Anil-matcha/open-skydive) with artwork
 * and live one-tap Android controls, plus the 5 distinct Core powers.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentDeckSheet(
    floatingOrbActive: Boolean,
    backgroundWakeEnabled: Boolean,
    dryRunEnabled: Boolean,
    accessibilityReady: Boolean,
    onToggleFloatingOrb: () -> Unit,
    onToggleBackgroundWake: () -> Unit,
    onToggleDryRun: () -> Unit,
    onReadScreenNow: () -> Unit,
    onScrollScreenDown: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onStartRoboticGuide: () -> Unit,
    onRunItachiAudit: () -> Unit,
    onOpenUltronRoutines: () -> Unit,
    onScanVenomCache: () -> Unit,
    onActivateCore: (CoreVisualMode) -> Unit,
    onDismiss: () -> Unit
) {
    val accents = LocalHudAccents.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val roamiesPreview = if (LocalInspectionMode.current) painterResource(R.drawable.img_roamies_agent_1798294937651) else null
    val skydivePreview = if (LocalInspectionMode.current) painterResource(R.drawable.img_skydive_agent_1798294936944) else null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianBase,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AGENT & REPO POWER HUB",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        ).neonGlow(accents.primaryGlow, blur = 14f, alpha = 0.85f),
                        color = HudWhite
                    )
                    Text(
                        text = "Roamies & open-skydive live phone automation engines",
                        style = MaterialTheme.typography.labelSmall,
                        color = accents.secondaryGlow
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("agent_deck_close_button")) {
                    Icon(Icons.Filled.Close, contentDescription = "Close power hub", tint = HudWhite)
                }
            }

            // Repo 1: KenKaiii/Roamies (Android Sidekick Adaptation)
            HudGlassCard(highlightBorder = floatingOrbActive, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(14.dp))
                    ) {
                        AsyncImage(
                            model = R.drawable.img_roamies_agent_1798294937651,
                            contentDescription = "Roamies floating orb sidekick diagram",
                            placeholder = roamiesPreview,
                            error = roamiesPreview,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                        ) {
                            StatusBadge(
                                label = if (floatingOrbActive) "ORB LIVE" else "ROAMIES ENGINE",
                                activeColor = if (floatingOrbActive) StatusEmerald else accents.secondaryGlow
                            )
                        }
                    }

                    Text(
                        text = "1. KenKaiii/Roamies → Floating Sidekick",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = HudWhite
                    )
                    Text(
                        text = "Floating sidekick orb and background voice wake across all apps: tap to launch the HUD, long-press to cycle cores (ITACHI -> ULTRON -> IRIS -> MAYA -> VENOM).",
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                        color = HudSilver
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onToggleFloatingOrb,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (floatingOrbActive) StatusEmerald else accents.primaryGlow,
                                contentColor = ObsidianVoid
                            ),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Filled.BubbleChart, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (floatingOrbActive) "ORB ON" else "DEPLOY ORB", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onToggleBackgroundWake,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (backgroundWakeEnabled) StatusEmerald else accents.secondaryGlow),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(
                                Icons.Filled.Mic,
                                contentDescription = null,
                                tint = if (backgroundWakeEnabled) StatusEmerald else accents.secondaryGlow,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (backgroundWakeEnabled) "WAKE ON" else "VOICE WAKE",
                                color = if (backgroundWakeEnabled) StatusEmerald else HudWhite,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Repo 2: Anil-matcha/open-skydive (Accessibility Agent Adaptation)
            HudGlassCard(highlightBorder = accessibilityReady, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(14.dp))
                    ) {
                        AsyncImage(
                            model = R.drawable.img_skydive_agent_1798294936944,
                            contentDescription = "open-skydive autonomous UI agent diagram",
                            placeholder = skydivePreview,
                            error = skydivePreview,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                        ) {
                            StatusBadge(
                                label = if (accessibilityReady) "CONTROL READY" else "OPEN-SKYDIVE",
                                activeColor = if (accessibilityReady) StatusEmerald else StatusAmber
                            )
                        }
                    }

                    Text(
                        text = "2. Anil-matcha/open-skydive → Screen Agent",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = HudWhite
                    )
                    Text(
                        text = "Observe -> Plan -> Safety Gate -> Act -> Verify loop! With your consent, reads active screens, triggers taps/scrolls, and verifies actions with Dry-Run safety mode.",
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                        color = HudSilver
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { if (accessibilityReady) onReadScreenNow() else onOpenAccessibility() },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accents.secondaryGlow,
                                contentColor = ObsidianVoid
                            ),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (accessibilityReady) "READ SCREEN" else "ENABLE A11Y", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onScrollScreenDown,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, accents.primaryGlow),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Filled.SwipeDown, contentDescription = null, tint = accents.primaryGlow, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("SCROLL DEMO", color = HudWhite, maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = onToggleDryRun,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (dryRunEnabled) StatusAmber else HudSilver.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = if (dryRunEnabled) StatusAmber else HudSilver, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (dryRunEnabled) "DRY-RUN SAFETY: ON (Preview Only)" else "DRY-RUN SAFETY: OFF (Live Actions)",
                            color = if (dryRunEnabled) StatusAmber else HudWhite
                        )
                    }
                }
            }

            // Quick Specialized Power Launchers across Agents
            Text(
                text = "SPECIALIZED AGENT POWER TOOLS",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                color = accents.primaryGlow
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onStartRoboticGuide()
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CoreVisualMode.IRIS.primaryGlow),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Filled.Radar, contentDescription = null, tint = CoreVisualMode.IRIS.primaryGlow, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("ROBOTIC GUIDE", color = HudWhite, maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onRunItachiAudit()
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CoreVisualMode.ITACHI.primaryGlow),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = CoreVisualMode.ITACHI.primaryGlow, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("ITACHI AUDIT", color = HudWhite, maxLines = 1)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenUltronRoutines()
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CoreVisualMode.ULTRON.primaryGlow),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Filled.Bolt, contentDescription = null, tint = CoreVisualMode.ULTRON.primaryGlow, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("ULTRON ROUTINES", color = HudWhite, maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onScanVenomCache()
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CoreVisualMode.VENOM.primaryGlow),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = CoreVisualMode.VENOM.primaryGlow, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("VENOM SWEEP", color = HudWhite, maxLines = 1)
                }
            }

            // 5 Core Powers Visual Summary
            Text(
                text = "ALL 5 CORES — DISTINCT POWERS",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                color = accents.secondaryGlow
            )

            CoreVisualMode.entries.forEach { core ->
                Surface(
                    onClick = {
                        onActivateCore(core)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianCard.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, core.primaryGlow.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(core.deepTint)
                        ) {
                            AsyncImage(
                                model = core.orbDrawable,
                                contentDescription = core.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(48.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${core.displayName} • ${if (core.isFemaleVoice) "♀ ${core.geminiVoiceName}" else core.geminiVoiceName}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = core.primaryGlow
                            )
                            Text(
                                text = when (core) {
                                    CoreVisualMode.VENOM -> "UI macro executor, Accessibility taps/scrolls & consent-gated junk cleanup"
                                    CoreVisualMode.MAYA -> "Live commander, Screen-Share Armor (5-stage), async alerts & memory hub"
                                    CoreVisualMode.ULTRON -> "Master router, priority scheduler, anti-scam shield & destructive gate"
                                    CoreVisualMode.IRIS -> "Real-time Google Search, domain credibility verifier & inbox decoder"
                                    CoreVisualMode.ITACHI -> "24/7 silent observer, dry-run delete auditor & infinite-loop guard"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = HudSilver
                            )
                        }
                        Icon(Icons.Filled.TouchApp, contentDescription = "Activate ${core.displayName}", tint = core.primaryGlow, modifier = Modifier.size(20.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
