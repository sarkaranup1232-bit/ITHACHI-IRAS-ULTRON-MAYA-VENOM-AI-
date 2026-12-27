package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.AgentEmotion
import com.example.ui.AiCoreState
import com.example.ui.OrbitViewModel
import com.example.ui.theme.CoreVisualMode
import com.example.ui.theme.CrimsonOrbitTheme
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
 * Shared translucent Liquid-Glass Floating Assistant HUD used identically by both:
 * 1) Native Android [com.example.service.MousomiVoiceInteractionSession] (zero Activity launch)
 * 2) Fallback / Orb-triggered [com.example.AssistantOverlayActivity]
 *
 * Calm idle launch contract:
 * - No automatic voice capture and no automatic keyboard pop-up on open.
 * - Full-screen 360° Neon Border Light + hovering Orbit centerpiece over the live Home Page.
 * - Tapping empty backdrop space immediately closes back to the untouched Home Page.
 */
@Composable
fun FloatingAssistantOverlayContent(
    viewModel: OrbitViewModel,
    entered: Boolean,
    onMicToggle: () -> Unit,
    onDismiss: () -> Unit,
    onExpandToFullHud: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()

    val clipboard = LocalClipboardManager.current
    var draftText by rememberSaveable { mutableStateOf("") }
    var backdropTapCount by remember { mutableIntStateOf(0) }

    // Reset 5-tap dismiss counter after 2.2s of inactivity
    LaunchedEffect(backdropTapCount) {
        if (backdropTapCount in 1..4) {
            delay(2200L)
            backdropTapCount = 0
        }
    }

    val mode = uiState.settings.visualMode
    val currentAiState = uiState.aiState
    val isThinking = currentAiState is AiCoreState.Loading || currentAiState is AiCoreState.Streaming
    val showResponseCard = isListening || isThinking || isSpeaking ||
        currentAiState is AiCoreState.Error || uiState.lastAiReply.isNotBlank()
    val showMayaApology = mode == CoreVisualMode.MAYA &&
        (uiState.activeMoodState.requiresApology ||
            uiState.activeEmotion == AgentEmotion.ABHIMAN ||
            uiState.activeEmotion == AgentEmotion.ANGRY)

    CrimsonOrbitTheme(
        mode = mode,
        emotion = uiState.activeEmotion
    ) {
        val accents = LocalHudAccents.current
        val isActiveGlow = isListening || isThinking || isSpeaking || uiState.isBoosted

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.04f),
                            accents.deepTint.copy(alpha = 0.08f),
                            Color.Black.copy(alpha = 0.24f)
                        )
                    )
                )
        ) {
            // 5-tap empty backdrop dismiss (prevents accidental 1-tap close while viewing background app)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            val next = backdropTapCount + 1
                            if (next >= 5) {
                                backdropTapCount = 0
                                onDismiss()
                            } else {
                                backdropTapCount = next
                            }
                        }
                    )
                    .testTag("assistant_overlay_backdrop")
            )

            // Subtle countdown badge during 5-tap dismiss sequence
            AnimatedVisibility(
                visible = backdropTapCount in 1..4,
                enter = fadeIn(tween(120)),
                exit = fadeOut(tween(180)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 74.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = ObsidianVoid.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, accents.primaryGlow.copy(alpha = 0.85f))
                ) {
                    Text(
                        text = "বন্ধ করতে আরও ${5 - backdropTapCount} বার ট্যাপ করুন • Tap ${5 - backdropTapCount}× to close",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = HudWhite,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            // Full-screen continuous 360° neon edge light around the phone perimeter
            NeonBorderLightOverlay(
                enabled = true,
                isActive = isActiveGlow
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Liquid-Glass Status & Control Capsule
                AnimatedVisibility(
                    visible = entered,
                    enter = fadeIn(tween(220)) + slideInVertically(tween(240)) { -it / 2 },
                    exit = fadeOut(tween(140)) + slideOutVertically(tween(160)) { -it / 2 }
                ) {
                    LiquidGlassPill(
                        borderGlow = accents.primaryGlow,
                        secondaryGlow = accents.secondaryGlow,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isListening -> StatusEmerald
                                                isThinking -> StatusAmber
                                                isSpeaking -> accents.secondaryGlow
                                                else -> accents.primaryGlow
                                            }
                                        )
                                )
                                Column {
                                    Text(
                                        text = "${mode.displayName} • ${mode.roleTitle}",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.8.sp
                                        ).neonGlow(accents.primaryGlow, blur = 12f, alpha = 0.72f),
                                        color = HudWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = when {
                                            isListening -> "Listening… tap orbit to stop"
                                            isThinking -> "Processing on ${uiState.activeRoutingPath}…"
                                            isSpeaking -> "Speaking • tap stop to pause"
                                            uiState.activeEmotion != AgentEmotion.CALM -> "${uiState.activeEmotion.shortBadge} MOOD • Home Overlay"
                                            else -> "Tap orbit to speak or chat below"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = accents.secondaryGlow,
                                        maxLines = 1
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { viewModel.toggleSoundMute() },
                                    modifier = Modifier.testTag("overlay_sound_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (uiState.settings.soundEnabled) {
                                            Icons.AutoMirrored.Filled.VolumeUp
                                        } else {
                                            Icons.AutoMirrored.Filled.VolumeOff
                                        },
                                        contentDescription = "Toggle voice sound",
                                        tint = if (uiState.settings.soundEnabled) accents.primaryGlow else HudMuted,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onExpandToFullHud,
                                    modifier = Modifier.testTag("overlay_expand_hud")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.OpenInFull,
                                        contentDescription = "Open full app HUD",
                                        tint = HudWhite,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.testTag("overlay_close_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Close floating assistant",
                                        tint = HudSilver,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Open transparent breathing space revealing the live Home Page around the Orbit
                Spacer(modifier = Modifier.weight(1f))

                // Center Floating Orbit Core
                AnimatedVisibility(
                    visible = entered,
                    enter = fadeIn(tween(240)) + scaleIn(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        initialScale = 0.72f
                    ),
                    exit = fadeOut(tween(140))
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(236.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onMicToggle
                            )
                            .testTag("overlay_orbit_center")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(214.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(
                                            accents.primaryGlow.copy(alpha = if (isActiveGlow) 0.30f else 0.17f),
                                            accents.deepTint.copy(alpha = 0.11f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        OrbitCoreHud(
                            mode = mode,
                            isListening = isListening,
                            isThinking = isThinking,
                            isSpeaking = isSpeaking,
                            isBoosted = uiState.isBoosted,
                            isDeepPath = uiState.activeRoutingPath == "DEEP PATH",
                            reducedMotion = uiState.settings.reducedMotionEnabled,
                            audioLevel = audioLevel,
                            onCoreClick = onMicToggle,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(0.6f))

                // On-Demand Liquid-Glass Response Card (Blank-First)
                AnimatedVisibility(
                    visible = showResponseCard,
                    enter = fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 2 },
                    exit = fadeOut(tween(150)) + slideOutVertically(tween(170)) { it / 2 }
                ) {
                    val displayBody = when {
                        isListening && partialTranscript.isNotBlank() -> partialTranscript
                        isListening -> "…"
                        currentAiState is AiCoreState.Error -> currentAiState.message
                        currentAiState is AiCoreState.Loading -> "Thinking…"
                        else -> uiState.lastAiReply
                    }

                    LiquidGlassPill(
                        borderGlow = if (currentAiState is AiCoreState.Error && !isListening) StatusError else accents.primaryGlow,
                        secondaryGlow = accents.secondaryGlow,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .padding(bottom = 10.dp)
                            .testTag("overlay_response_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (isThinking) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(13.dp),
                                            strokeWidth = 2.dp,
                                            color = accents.secondaryGlow
                                        )
                                    }
                                    Text(
                                        text = if (isListening) "VOICE INPUT" else "${mode.displayName} RESPONSE",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.9.sp
                                        ),
                                        color = accents.secondaryGlow
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (showMayaApology) {
                                        Surface(
                                            onClick = { viewModel.pacifyMaya() },
                                            shape = CircleShape,
                                            color = accents.primaryGlow.copy(alpha = 0.25f),
                                            border = BorderStroke(1.dp, accents.secondaryGlow),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .padding(vertical = 8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Filled.Favorite, contentDescription = null, tint = accents.secondaryGlow, modifier = Modifier.size(13.dp))
                                                Text("SORRY", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                                            }
                                        }
                                    }
                                    if (uiState.lastAiReply.isNotBlank() && !isListening) {
                                        IconButton(
                                            onClick = { if (isSpeaking) viewModel.stopSpeech() else viewModel.replayLastSpeech() }
                                        ) {
                                            Icon(
                                                imageVector = if (isSpeaking) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                                contentDescription = "Speak or stop reply",
                                                tint = accents.primaryGlow,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(uiState.lastAiReply))
                                                viewModel.showNotice("Copied.")
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ContentCopy,
                                                contentDescription = "Copy reply",
                                                tint = HudSilver,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 170.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Text(
                                    text = displayBody,
                                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                                    color = if (currentAiState is AiCoreState.Error && !isListening) StatusError else HudWhite
                                )
                            }

                            if (uiState.latestSearchCards.isNotEmpty() && !isListening) {
                                SearchIntelCardRow(
                                    cards = uiState.latestSearchCards,
                                    onOpenUrl = { url -> viewModel.openExternalUrl(url) },
                                    onSaveCardToMemory = { card -> viewModel.saveSearchCardToIrisMemory(card) }
                                )
                            }
                        }
                    }
                }

                // 5-Agent Instant Switcher Dock (ITACHI | ULTRON | IRIS | MAYA | VENOM)
                AnimatedVisibility(
                    visible = entered,
                    enter = fadeIn(tween(240)) + slideInVertically(tween(260)) { it / 2 },
                    exit = fadeOut(tween(140)) + slideOutVertically(tween(160)) { it / 2 }
                ) {
                    LiquidGlassPill(
                        borderGlow = accents.primaryGlow.copy(alpha = 0.72f),
                        secondaryGlow = accents.secondaryGlow.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .padding(bottom = 10.dp)
                            .testTag("overlay_agent_switcher")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            CoreVisualMode.entries.forEach { agent ->
                                val selected = agent == mode
                                val scale by animateFloatAsState(
                                    targetValue = if (selected) 1.04f else 0.96f,
                                    animationSpec = spring(dampingRatio = 0.6f, stiffness = 420f),
                                    label = "overlay_agent_scale_${agent.name}"
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .scale(scale)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            if (selected) agent.primaryGlow.copy(alpha = 0.28f)
                                            else Color.White.copy(alpha = 0.05f)
                                        )
                                        .border(
                                            width = if (selected) 1.4.dp else 0.6.dp,
                                            color = if (selected) agent.primaryGlow else Color.White.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .clickable {
                                            if (agent != mode) {
                                                viewModel.setVisualMode(
                                                    mode = agent,
                                                    triggerShatter = false,
                                                    speakActivation = true
                                                )
                                            }
                                        }
                                        .heightIn(min = 48.dp)
                                        .padding(vertical = 5.dp, horizontal = 2.dp)
                                        .testTag("overlay_agent_${agent.name.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .border(
                                                    width = if (selected) 1.8.dp else 0.8.dp,
                                                    color = if (selected) agent.secondaryGlow else agent.primaryGlow.copy(alpha = 0.5f),
                                                    shape = CircleShape
                                                )
                                        ) {
                                            AsyncImage(
                                                model = agent.orbDrawable,
                                                contentDescription = "${agent.displayName} avatar",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Text(
                                            text = agent.displayName,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 8.5.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                letterSpacing = 0.3.sp
                                            ),
                                            color = if (selected) HudWhite else HudSilver,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Floating Liquid-Glass Neon Chat & Voice Pill (NO auto-focus on launch)
                AnimatedVisibility(
                    visible = entered,
                    enter = fadeIn(tween(260)) + slideInVertically(tween(280)) { it },
                    exit = fadeOut(tween(140)) + slideOutVertically(tween(160)) { it }
                ) {
                    LiquidGlassPill(
                        borderGlow = accents.primaryGlow,
                        secondaryGlow = accents.secondaryGlow,
                        shape = RoundedCornerShape(30.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .testTag("overlay_chat_bar")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    viewModel.startRoboticScreenGuide()
                                    onDismiss()
                                },
                                modifier = Modifier.testTag("overlay_guide_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Radar,
                                    contentDescription = "Launch robotic screen guide",
                                    tint = accents.secondaryGlow,
                                    modifier = Modifier.size(21.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (draftText.isEmpty()) {
                                    Text(
                                        text = when (mode) {
                                            CoreVisualMode.MAYA -> "মায়াকে বলুন বা লিখুন…"
                                            CoreVisualMode.IRIS -> "Ask IRIS or search live…"
                                            CoreVisualMode.ULTRON -> "ULTRON directive…"
                                            CoreVisualMode.ITACHI -> "ITACHI audit / query…"
                                            CoreVisualMode.VENOM -> "VENOM task or macro…"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = HudSilver.copy(alpha = 0.72f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = draftText,
                                    onValueChange = { draftText = it },
                                    singleLine = false,
                                    maxLines = 3,
                                    textStyle = TextStyle(
                                        color = HudWhite,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    cursorBrush = SolidColor(accents.primaryGlow),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                    keyboardActions = KeyboardActions(
                                        onSend = {
                                            if (draftText.isNotBlank()) {
                                                viewModel.sendCommand(draftText.trim())
                                                draftText = ""
                                            }
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("overlay_chat_input")
                                )
                            }

                            Surface(
                                onClick = {
                                    if (draftText.isNotBlank()) {
                                        viewModel.sendCommand(draftText.trim())
                                        draftText = ""
                                    } else {
                                        onMicToggle()
                                    }
                                },
                                shape = CircleShape,
                                color = if (isListening) StatusError else accents.primaryGlow,
                                border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .size(50.dp)
                                    .testTag("overlay_mic_send_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = when {
                                            draftText.isNotBlank() -> Icons.AutoMirrored.Filled.Send
                                            isListening -> Icons.Filled.Stop
                                            else -> Icons.Filled.Mic
                                        },
                                        contentDescription = if (draftText.isNotBlank()) "Send message" else "Toggle voice mic",
                                        tint = if (isListening) HudWhite else ObsidianVoid,
                                        modifier = Modifier.size(21.dp)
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

@Composable
fun LiquidGlassPill(
    borderGlow: Color,
    secondaryGlow: Color,
    shape: Shape,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        shape = shape,
        color = Color(0xFF070C18).copy(alpha = 0.42f),
        border = BorderStroke(
            width = 1.35.dp,
            brush = Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.36f),
                    borderGlow.copy(alpha = 0.85f),
                    secondaryGlow.copy(alpha = 0.62f),
                    Color.White.copy(alpha = 0.22f)
                )
            )
        ),
        shadowElevation = 6.dp,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.background(
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.11f),
                        Color.Transparent,
                        borderGlow.copy(alpha = 0.06f)
                    )
                )
            )
        ) {
            content()
        }
    }
}
