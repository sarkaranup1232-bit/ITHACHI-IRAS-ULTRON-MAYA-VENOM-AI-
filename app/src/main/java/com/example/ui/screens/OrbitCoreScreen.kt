package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwipeDown
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.AgentEmotion
import com.example.core.HudSound
import com.example.core.InstalledAppEntry
import com.example.core.SearchIntelCard
import com.example.ui.AiCoreState
import com.example.ui.OrbitUiState
import com.example.ui.components.AgentEmotionStrip
import com.example.ui.components.HudGlassCard
import com.example.ui.components.MayaAbhimanBanner
import com.example.ui.components.NeonGearButton
import com.example.ui.components.OrbitCoreHud
import com.example.ui.components.PhoneControlAndAppsSection
import com.example.ui.components.SearchIntelCardRow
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun OrbitCoreScreen(
    uiState: OrbitUiState,
    isListening: Boolean,
    isSpeaking: Boolean,
    floatingOrbActive: Boolean,
    partialTranscript: String,
    audioLevel: Float,
    voiceBackendLabel: String,
    whatsAppAlertCount: Int,
    onSelectMode: (CoreVisualMode) -> Unit,
    onMicClick: () -> Unit,
    onToggleLiveMode: () -> Unit,
    onStopAllClick: () -> Unit,
    onBoostClick: () -> Unit,
    onPickImageForIris: () -> Unit,
    onStartRoboticGuide: () -> Unit,
    onItachiShieldFocus: () -> Unit,
    onItachiScamAudit: () -> Unit,
    onOpenUltronRoutines: () -> Unit,
    onScanVenomCache: () -> Unit,
    onOpenVenomMacros: () -> Unit,
    onSummarizeWhatsApp: () -> Unit,
    onGenerateDailyBrief: () -> Unit,
    onReadScreenNow: () -> Unit,
    onScrollScreenDown: () -> Unit,
    onToggleDryRun: (Boolean) -> Unit,
    onWeatherClick: () -> Unit,
    onTorchClick: () -> Unit,
    onToggleFloatingOrb: () -> Unit,
    onLockScreenClick: () -> Unit,
    onToggleMuteClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAgentDeck: () -> Unit,
    onReplaySpeech: () -> Unit,
    onStopSpeech: () -> Unit,
    onSelectEmotion: (AgentEmotion?) -> Unit,
    onPacifyMaya: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onSaveSearchCard: (SearchIntelCard) -> Unit,
    onStepRoboticGuide: (Int) -> Unit,
    onDismissRoboticGuide: () -> Unit,
    onSendCommand: (String) -> Unit,
    onOpenComms: () -> Unit,
    onTogglePause: () -> Unit = {},
    onToggleDnd: () -> Unit = {},
    onToggleRinger: () -> Unit = {},
    onAdjustVolume: (Int) -> Unit = {},
    onCycleBrightness: () -> Unit = {},
    onOpenWifi: () -> Unit = {},
    onOpenBluetooth: () -> Unit = {},
    onOpenAlarm: () -> Unit = {},
    onOpenCamera: () -> Unit = {},
    onScreenshot: () -> Unit = {},
    onOpenSystemSettings: () -> Unit = {},
    onLaunchApp: (InstalledAppEntry) -> Unit = {},
    onSpeakPhoneInsights: () -> Unit = {},
    onRefreshPhoneInsights: () -> Unit = {},
    onGrantUsageAccess: () -> Unit = {},
    onPlayHudSound: (HudSound) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val accents = LocalHudAccents.current
    val mode = uiState.settings.visualMode
    val activeMoodState = uiState.activeMoodState
    var commandText by rememberSaveable { mutableStateOf("") }
    val scrollState = rememberScrollState()
    val inputBringIntoView = remember { BringIntoViewRequester() }
    val coroutineScope = rememberCoroutineScope()
    val isThinking = uiState.aiState is AiCoreState.Loading || uiState.aiState is AiCoreState.Streaming

    val sectionTransition = rememberInfiniteTransition(label = "section_anims")
    val headerPulse by sectionTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (mode) {
                    CoreVisualMode.VENOM -> 950
                    CoreVisualMode.ULTRON -> 1400
                    CoreVisualMode.IRIS -> 1800
                    CoreVisualMode.MAYA -> 2600
                    CoreVisualMode.ITACHI -> 2100
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "header_pulse"
    )

    val (statusLabel, statusColor) = when {
        uiState.isCorePaused -> "PAUSED" to StatusAmber
        uiState.isWakeChimeActive -> "WAKE CHIME" to StatusEmerald
        uiState.aiState is AiCoreState.Error -> "ERROR" to StatusError
        isListening -> "LISTENING" to accents.primaryGlow
        isThinking -> uiState.activeRoutingPath to StatusAmber
        isSpeaking -> "SPEAKING" to StatusEmerald
        uiState.isLiveModeActive -> "LIVE %02d:%02d".format(
            uiState.liveSecondsRemaining / 60,
            uiState.liveSecondsRemaining % 60
        ) to accents.secondaryGlow
        activeMoodState.emotion != AgentEmotion.CALM -> "${activeMoodState.emotion.shortBadge} MOOD" to accents.primaryGlow
        else -> mode.hudBadgeLabel to accents.primaryGlow
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // SECTION 1: Per-Agent Signature Animated Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AnimatedContent(
                        targetState = mode,
                        transitionSpec = {
                            (fadeIn(tween(260)) + slideInHorizontally { -24 }).togetherWith(fadeOut(tween(180)))
                        },
                        label = "header_title_anim"
                    ) { targetMode ->
                        Text(
                            text = when (targetMode) {
                                CoreVisualMode.ITACHI -> "ITACHI • SHINOBI"
                                CoreVisualMode.ULTRON -> "ULTRON • MATRIX"
                                CoreVisualMode.IRIS -> "IRIS • HOLO INTEL"
                                CoreVisualMode.MAYA -> "MAYA • AURORA HUB"
                                CoreVisualMode.VENOM -> "VENOM • SYMBIOTE"
                            },
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.4.sp
                            ).neonGlow(targetMode.primaryGlow, blur = 18f, alpha = 0.85f),
                            color = HudWhite,
                            maxLines = 1
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = accents.primaryGlow.copy(alpha = 0.55f + headerPulse * 0.45f),
                            modifier = Modifier.size(7.dp)
                        ) {}
                        Text(
                            text = "${mode.roleTitle} • ${voiceBackendLabel.substringBefore(" (")}",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.5.sp)
                                .neonGlow(accents.secondaryGlow, blur = 10f, alpha = 0.6f),
                            color = accents.secondaryGlow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    StatusBadge(
                        label = statusLabel,
                        activeColor = statusColor,
                        pulsing = !uiState.isCorePaused && (uiState.isWakeChimeActive || isListening || isThinking || isSpeaking || uiState.isLiveModeActive || mode == CoreVisualMode.VENOM)
                    )
                    IconButton(
                        onClick = onTogglePause,
                        modifier = Modifier.testTag("orb_pause_button")
                    ) {
                        Icon(
                            imageVector = if (uiState.isCorePaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                            contentDescription = if (uiState.isCorePaused) "Resume core" else "Pause core",
                            tint = if (uiState.isCorePaused) StatusAmber else accents.secondaryGlow
                        )
                    }
                    IconButton(
                        onClick = onToggleMuteClick,
                        modifier = Modifier.testTag("sound_mute_button")
                    ) {
                        Icon(
                            imageVector = if (uiState.settings.soundEnabled) {
                                Icons.AutoMirrored.Filled.VolumeUp
                            } else {
                                Icons.AutoMirrored.Filled.VolumeOff
                            },
                            contentDescription = "Toggle sound FX",
                            tint = if (uiState.settings.soundEnabled) accents.primaryGlow else HudMuted
                        )
                    }
                    NeonGearButton(onClick = onOpenSettings)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Animated Agent Accent Underline Divider
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
            ) {
                val w = size.width
                val sweep = headerPulse * w
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(
                            accents.primaryGlow.copy(alpha = 0.12f),
                            accents.primaryGlow.copy(alpha = 0.85f),
                            accents.secondaryGlow,
                            accents.primaryGlow.copy(alpha = 0.12f)
                        ),
                        startX = (sweep - w * 0.45f),
                        endX = (sweep + w * 0.45f)
                    ),
                    start = Offset(0f, size.height / 2f),
                    end = Offset(w, size.height / 2f),
                    strokeWidth = if (mode == CoreVisualMode.VENOM) 4.2f else 2.6f
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // SECTION 2: Distinct Per-Agent Animated 5-Agent Selector Dock
        Surface(
            shape = accents.cardShape,
            color = accents.cardColor.copy(alpha = 0.88f),
            border = BorderStroke(
                1.35.dp,
                Brush.linearGradient(listOf(accents.primaryGlow.copy(alpha = 0.85f), accents.secondaryGlow.copy(alpha = 0.72f)))
            ),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                CoreVisualMode.entries.forEach { item ->
                    val selected = item == mode
                    val itemScale by animateFloatAsState(
                        targetValue = if (selected) 1.03f else 0.96f,
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
                        label = "dock_scale_${item.name}"
                    )
                    val floatOffset by animateDpAsState(
                        targetValue = if (selected && item == CoreVisualMode.MAYA) (-2).dp else 0.dp,
                        animationSpec = tween(350, easing = FastOutSlowInEasing),
                        label = "dock_offset_${item.name}"
                    )
                    val previewPainter = if (LocalInspectionMode.current) painterResource(item.orbDrawable) else null
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .scale(itemScale)
                            .offset(y = floatOffset)
                            .clip(item.dockItemShape)
                            .background(
                                if (selected) item.primaryGlow.copy(alpha = 0.24f)
                                else ObsidianVoid.copy(alpha = 0.48f)
                            )
                            .border(
                                width = if (selected) 1.5.dp else 0.7.dp,
                                color = if (selected) item.primaryGlow else item.primaryGlow.copy(alpha = 0.22f),
                                shape = item.dockItemShape
                            )
                            .clickable { onSelectMode(item) }
                            .padding(vertical = 6.dp, horizontal = 2.dp)
                            .testTag("mode_pill_${item.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (selected) 36.dp else 30.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = if (selected) 2.2.dp else 1.dp,
                                        color = if (selected) item.secondaryGlow else item.primaryGlow.copy(alpha = 0.5f),
                                        shape = CircleShape
                                    )
                            ) {
                                AsyncImage(
                                    model = item.orbDrawable,
                                    contentDescription = "${item.displayName} agent avatar",
                                    placeholder = previewPainter,
                                    error = previewPainter,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Text(
                                text = item.displayName,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    letterSpacing = 0.4.sp
                                ).neonGlow(
                                    glowColor = if (selected) item.primaryGlow else Color.Transparent,
                                    blur = 10f,
                                    alpha = 0.85f
                                ),
                                color = if (selected) HudWhite else HudSilver,
                                maxLines = 1
                            )
                            Text(
                                text = if (item.isFemaleVoice) "♀ ${item.geminiVoiceName}" else item.geminiVoiceName,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp),
                                color = if (selected) item.secondaryGlow else HudMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Luminous Weather + Agent & GitHub Repo Hub Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onWeatherClick,
                shape = accents.buttonShape,
                color = accents.cardColor.copy(alpha = 0.84f),
                border = BorderStroke(1.25.dp, accents.secondaryGlow.copy(alpha = 0.78f)),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("weather_pill_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.WbSunny,
                        contentDescription = "Live weather status",
                        tint = accents.secondaryGlow,
                        modifier = Modifier.size(16.dp)
                    )
                    val weatherText = if (uiState.weather.isLoaded) {
                        "${uiState.weather.tempC}°C • ${uiState.weather.locationLabel}"
                    } else {
                        "Weather Sync…"
                    }
                    Text(
                        text = weatherText,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                            .neonGlow(accents.secondaryGlow, blur = 10f, alpha = 0.6f),
                        color = HudWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                onClick = onOpenAgentDeck,
                shape = accents.buttonShape,
                color = accents.primaryGlow.copy(alpha = 0.22f),
                border = BorderStroke(1.dp, accents.primaryGlow.copy(alpha = 0.85f)),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("agent_hub_pill_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Hub,
                        contentDescription = "Open Roamies and open-skydive Agent Hub",
                        tint = accents.primaryGlow,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "AGENT HUB",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        ).neonGlow(accents.primaryGlow, blur = 10f, alpha = 0.8f),
                        color = HudWhite,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // SECTION 3: Per-Agent Orbital Centerpiece
        OrbitCoreHud(
            mode = mode,
            isListening = isListening,
            isThinking = isThinking,
            isSpeaking = isSpeaking,
            isBoosted = uiState.isBoosted,
            isDeepPath = uiState.activeRoutingPath == "DEEP PATH",
            isWakeChime = uiState.isWakeChimeActive,
            isPaused = uiState.isCorePaused,
            isError = uiState.aiState is AiCoreState.Error,
            reducedMotion = uiState.settings.reducedMotionEnabled,
            waveformStrokeDp = uiState.settings.waveformStrokeDp,
            waveformSpeed = uiState.settings.waveformSpeed,
            audioLevel = audioLevel,
            onCoreClick = onMicClick,
            modifier = Modifier
                .fillMaxWidth()
                .height((uiState.settings.waveformSizeDp + 80f).coerceIn(220f, 380f).dp)
        )

        Spacer(modifier = Modifier.height(4.dp))

        // Emotion & Mood Toggle Strip (Auto + Calm / Happy / Angry / Sad / Abhiman)
        AgentEmotionStrip(
            mode = mode,
            moodState = activeMoodState,
            onSelectEmotion = onSelectEmotion,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
        )

        Spacer(modifier = Modifier.height(6.dp))

        // MAYA Abhiman / Forgiveness Banner (Casual Hold + Urgent Bypass Indicator)
        MayaAbhimanBanner(
            mode = mode,
            moodState = activeMoodState,
            onPacifyMaya = onPacifyMaya,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))

        // Blank-First / Zero Pre-Text: render transmission card strictly on demand
        val showTransmissionCard = isListening || isThinking || isSpeaking ||
            uiState.aiState is AiCoreState.Error || uiState.lastAiReply.isNotBlank()
        AnimatedVisibility(visible = showTransmissionCard) {
            HudGlassCard(
                highlightBorder = isListening || isSpeaking || uiState.aiState is AiCoreState.Streaming,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .clickable(onClick = onOpenComms)
                    .testTag("ai_response_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isListening) "VOICE INPUT • CALL ANY AGENT" else "${mode.displayName} • $voiceBackendLabel",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ).neonGlow(accents.secondaryGlow, blur = 12f, alpha = 0.7f),
                            color = accents.secondaryGlow
                        )
                        IconButton(
                            onClick = { if (isSpeaking) onStopSpeech() else onReplaySpeech() },
                            modifier = Modifier.testTag("tts_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (isSpeaking) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Speak or stop voice",
                                tint = accents.primaryGlow,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    val text = when {
                        isListening && partialTranscript.isNotBlank() -> partialTranscript
                        isListening -> "…"
                        uiState.aiState is AiCoreState.Error -> uiState.aiState.message
                        uiState.aiState is AiCoreState.Loading -> "Processing on ${uiState.activeRoutingPath}…"
                        else -> uiState.lastAiReply
                    }
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 23.sp),
                        color = if (uiState.aiState is AiCoreState.Error && !isListening) StatusError else HudWhite,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        AnimatedVisibility(visible = uiState.roboticGuide.isActive) {
            val activeStep = uiState.roboticGuide.activeStep
            if (activeStep != null) {
                HudGlassCard(
                    highlightBorder = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .padding(top = 6.dp)
                        .testTag("active_robotic_guide_card")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.Radar, contentDescription = null, tint = accents.primaryGlow, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "ROBOTIC GUIDE • STEP ${uiState.roboticGuide.currentIndex + 1}/${uiState.roboticGuide.steps.size}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = accents.secondaryGlow
                                )
                            }
                            IconButton(
                                onClick = onDismissRoboticGuide,
                                modifier = Modifier.testTag("dismiss_robotic_guide_button")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Close robotic guide", tint = HudSilver)
                            }
                        }
                        Text(
                            text = "${activeStep.targetLabel}: ${activeStep.instruction}",
                            style = MaterialTheme.typography.bodySmall,
                            color = HudWhite,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onStepRoboticGuide(-1) },
                                enabled = uiState.roboticGuide.currentIndex > 0,
                                shape = accents.buttonShape,
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Filled.SkipPrevious, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("PREV", maxLines = 1)
                            }
                            Button(
                                onClick = { onStepRoboticGuide(1) },
                                enabled = uiState.roboticGuide.currentIndex < uiState.roboticGuide.steps.lastIndex,
                                shape = accents.buttonShape,
                                colors = ButtonDefaults.buttonColors(containerColor = accents.primaryGlow, contentColor = ObsidianVoid),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("NEXT STEP", fontWeight = FontWeight.Bold, maxLines = 1)
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(Icons.Filled.SkipNext, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        if (uiState.latestSearchCards.isNotEmpty()) {
            SearchIntelCardRow(
                cards = uiState.latestSearchCards,
                onOpenUrl = onOpenUrl,
                onSaveCardToMemory = onSaveSearchCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .padding(top = 6.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // SECTION 4: Unique Per-Agent Signature Control Deck (Distinct UI + Distinct Entrance Animation per Agent!)
        AnimatedContent(
            targetState = mode,
            transitionSpec = {
                when (targetState) {
                    CoreVisualMode.VENOM -> (scaleIn(tween(240), initialScale = 0.90f) + fadeIn(tween(220)))
                        .togetherWith(fadeOut(tween(160)))
                    CoreVisualMode.ULTRON -> (slideInHorizontally(tween(260)) { it / 3 } + fadeIn(tween(240)))
                        .togetherWith(slideOutHorizontally(tween(180)) { -it / 4 } + fadeOut(tween(160)))
                    CoreVisualMode.IRIS -> (fadeIn(tween(300)) + scaleIn(tween(300), initialScale = 0.95f))
                        .togetherWith(fadeOut(tween(180)))
                    CoreVisualMode.MAYA -> (slideInVertically(tween(340)) { it / 3 } + fadeIn(tween(300)))
                        .togetherWith(fadeOut(tween(200)))
                    CoreVisualMode.ITACHI -> (slideInHorizontally(tween(280)) { -it / 3 } + fadeIn(tween(240)))
                        .togetherWith(fadeOut(tween(180)))
                }
            },
            label = "agent_signature_deck",
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
        ) { activeMode ->
            val grantedPerms = uiState.permissions.count { it.isGranted }
            val totalPerms = uiState.permissions.size.coerceAtLeast(1)

            HudGlassCard(
                highlightBorder = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("agent_signature_panel")
            ) {
                when (activeMode) {
                    CoreVisualMode.ITACHI -> {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "SHARINGAN OBSERVER & SHIELD",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = activeMode.secondaryGlow
                                )
                                StatusBadge(
                                    label = "$grantedPerms/$totalPerms ARMED",
                                    activeColor = if (grantedPerms >= 5) StatusEmerald else StatusAmber
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onItachiShieldFocus,
                                    shape = activeMode.buttonShape,
                                    border = BorderStroke(1.dp, activeMode.primaryGlow.copy(alpha = 0.78f)),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Timer, contentDescription = null, tint = activeMode.primaryGlow, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        if (uiState.isFocusActive) "FOCUS %02d:%02d".format(uiState.focusSecondsRemaining / 60, uiState.focusSecondsRemaining % 60)
                                        else "FOCUS SHIELD",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = HudWhite,
                                        maxLines = 1
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onToggleDryRun(!uiState.settings.dryRunEnabled) },
                                    shape = activeMode.buttonShape,
                                    border = BorderStroke(1.dp, if (uiState.settings.dryRunEnabled) StatusAmber else activeMode.borderColor),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Shield, contentDescription = null, tint = if (uiState.settings.dryRunEnabled) StatusAmber else HudSilver, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        if (uiState.settings.dryRunEnabled) "DRY-RUN ON" else "DRY-RUN AUDIT",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (uiState.settings.dryRunEnabled) StatusAmber else HudSilver,
                                        maxLines = 1
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = onItachiScamAudit,
                                shape = activeMode.buttonShape,
                                border = BorderStroke(1.dp, activeMode.secondaryGlow.copy(alpha = 0.85f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("itachi_scam_audit_button")
                            ) {
                                Icon(Icons.Filled.Security, contentDescription = null, tint = activeMode.secondaryGlow, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("SCAM & PERMISSION FORENSIC AUDIT", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite, maxLines = 1)
                            }
                        }
                    }

                    CoreVisualMode.ULTRON -> {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "TACTICAL ROUTER • ${uiState.settings.autonomyMode.label.uppercase()}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = activeMode.secondaryGlow
                                )
                                StatusBadge(
                                    label = "RAM ${uiState.telemetry.ramPercent}%",
                                    activeColor = activeMode.primaryGlow
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onBoostClick,
                                    shape = activeMode.buttonShape,
                                    border = BorderStroke(1.dp, activeMode.primaryGlow.copy(alpha = 0.85f)),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Bolt, contentDescription = null, tint = activeMode.primaryGlow, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("SHATTER BOOST", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onOpenUltronRoutines,
                                    shape = activeMode.buttonShape,
                                    border = BorderStroke(1.dp, activeMode.secondaryGlow.copy(alpha = 0.85f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("ultron_routines_button")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = activeMode.secondaryGlow, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("ROUTINES", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite, maxLines = 1)
                                }
                            }
                        }
                    }

                    CoreVisualMode.IRIS -> {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "LIVE GOOGLE SEARCH & VISION",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = activeMode.secondaryGlow
                                )
                                StatusBadge(
                                    label = if (uiState.weather.isLoaded) "HUM ${uiState.weather.humidityPercent}% • WIND ${uiState.weather.windKmh}" else "SCANNER READY",
                                    activeColor = activeMode.primaryGlow
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onPickImageForIris,
                                    shape = activeMode.buttonShape,
                                    border = BorderStroke(1.dp, activeMode.primaryGlow.copy(alpha = 0.85f)),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, tint = activeMode.primaryGlow, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("ANNOTATE IMAGE", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onStartRoboticGuide,
                                    shape = activeMode.buttonShape,
                                    border = BorderStroke(1.dp, activeMode.secondaryGlow.copy(alpha = 0.85f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("iris_robotic_guide_button")
                                ) {
                                    Icon(Icons.Filled.Radar, contentDescription = null, tint = activeMode.secondaryGlow, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("ROBOTIC GUIDE", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite, maxLines = 1)
                                }
                            }
                        }
                    }

                    CoreVisualMode.MAYA -> {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = activeMode.primaryGlow, modifier = Modifier.size(16.dp))
                                    Text(
                                        "MAYA BENGALI VOICE & BRIEF",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = activeMode.secondaryGlow
                                    )
                                }
                                StatusBadge(
                                    label = if (whatsAppAlertCount > 0) "$whatsAppAlertCount WA ALERTS" else "FEMALE VOICE ♀",
                                    activeColor = if (whatsAppAlertCount > 0) StatusEmerald else activeMode.primaryGlow
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onSummarizeWhatsApp,
                                    shape = activeMode.buttonShape,
                                    border = BorderStroke(1.dp, activeMode.primaryGlow.copy(alpha = 0.85f)),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Notifications, contentDescription = null, tint = activeMode.primaryGlow, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("WHATSAPP BRIEF", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onGenerateDailyBrief,
                                    shape = activeMode.buttonShape,
                                    border = BorderStroke(1.dp, activeMode.secondaryGlow.copy(alpha = 0.85f)),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = activeMode.secondaryGlow, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("CREATOR BRIEF", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite, maxLines = 1)
                                }
                            }
                        }
                    }

                    CoreVisualMode.VENOM -> {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Filled.Speed, contentDescription = null, tint = activeMode.primaryGlow, modifier = Modifier.size(16.dp))
                                    Text(
                                        "SYMBIOTE MACRO & OVERDRIVE",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = activeMode.secondaryGlow
                                    )
                                }
                                StatusBadge(
                                    label = "RAM ${uiState.telemetry.ramPercent}% • ${String.format(java.util.Locale.US, "%.1f°C", uiState.telemetry.batteryTempC)}",
                                    activeColor = if (uiState.telemetry.batteryTempC >= 42f) StatusError else activeMode.primaryGlow,
                                    pulsing = true
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onReadScreenNow,
                                    shape = activeMode.buttonShape,
                                    border = BorderStroke(1.dp, activeMode.primaryGlow.copy(alpha = 0.85f)),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Visibility, contentDescription = null, tint = activeMode.primaryGlow, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("READ SCREEN", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onScrollScreenDown,
                                    shape = activeMode.buttonShape,
                                    border = BorderStroke(1.dp, activeMode.secondaryGlow.copy(alpha = 0.85f)),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Filled.SwipeDown, contentDescription = null, tint = activeMode.secondaryGlow, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("SCROLL MACRO", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite, maxLines = 1)
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onScanVenomCache,
                                    shape = activeMode.buttonShape,
                                    border = BorderStroke(1.dp, activeMode.primaryGlow.copy(alpha = 0.78f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("venom_cache_scan_button")
                                ) {
                                    Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = activeMode.primaryGlow, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("CACHE SCAN", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onOpenVenomMacros,
                                    shape = activeMode.buttonShape,
                                    border = BorderStroke(1.dp, activeMode.secondaryGlow.copy(alpha = 0.78f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("venom_macros_button")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = activeMode.secondaryGlow, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("MACRO SUITE", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // SECTION 5: Primary Core Trigger + Quick Hardware Strip (using agent's distinct buttonShape)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = when (mode) {
                    CoreVisualMode.ULTRON -> onBoostClick
                    CoreVisualMode.IRIS -> onPickImageForIris
                    CoreVisualMode.ITACHI -> onItachiShieldFocus
                    CoreVisualMode.MAYA -> onSummarizeWhatsApp
                    CoreVisualMode.VENOM -> onBoostClick
                },
                shape = accents.buttonShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accents.primaryGlow,
                    contentColor = ObsidianVoid
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("mode_primary_trigger")
            ) {
                Icon(
                    imageVector = when (mode) {
                        CoreVisualMode.ULTRON -> Icons.Filled.Bolt
                        CoreVisualMode.IRIS -> Icons.Filled.AddPhotoAlternate
                        CoreVisualMode.ITACHI -> Icons.Filled.Timer
                        CoreVisualMode.MAYA -> Icons.Filled.Notifications
                        CoreVisualMode.VENOM -> Icons.Filled.Whatshot
                    },
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when (mode) {
                        CoreVisualMode.ULTRON -> "SHATTER BOOST"
                        CoreVisualMode.IRIS -> "SCAN & VISION"
                        CoreVisualMode.ITACHI -> if (uiState.isFocusActive) {
                            "FOCUS %02d:%02d".format(uiState.focusSecondsRemaining / 60, uiState.focusSecondsRemaining % 60)
                        } else "SHIELD & FOCUS"
                        CoreVisualMode.MAYA -> if (whatsAppAlertCount > 0) "WHATSAPP ($whatsAppAlertCount)" else "WHATSAPP"
                        CoreVisualMode.VENOM -> "SYMBIOTE OVERDRIVE"
                    },
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
            }

            QuickCoreSquareButton(
                icon = Icons.Filled.BubbleChart,
                contentDescription = "Toggle floating mini-orb",
                active = floatingOrbActive,
                activeColor = accents.primaryGlow,
                onClick = onToggleFloatingOrb,
                testTag = "quick_floating_orb_button"
            )
            QuickCoreSquareButton(
                icon = Icons.Filled.FlashlightOn,
                contentDescription = "Toggle flashlight",
                active = uiState.isTorchOn,
                activeColor = accents.secondaryGlow,
                onClick = onTorchClick,
                testTag = "quick_torch_button"
            )
            QuickCoreSquareButton(
                icon = Icons.Filled.Lock,
                contentDescription = "Lock phone screen",
                active = false,
                activeColor = StatusAmber,
                onClick = onLockScreenClick,
                testTag = "quick_lock_button"
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Live Mode + Permanent Stop All
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onToggleLiveMode,
                shape = accents.buttonShape,
                border = BorderStroke(1.dp, if (uiState.isLiveModeActive) StatusEmerald else accents.cardBorder),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("live_mode_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Mic,
                    contentDescription = null,
                    tint = if (uiState.isLiveModeActive) StatusEmerald else accents.primaryGlow,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (uiState.isLiveModeActive) "LIVE ON" else "LIVE MODE",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (uiState.isLiveModeActive) StatusEmerald else HudWhite
                )
            }
            OutlinedButton(
                onClick = onStopAllClick,
                shape = accents.buttonShape,
                border = BorderStroke(1.dp, StatusError.copy(alpha = 0.65f)),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("stop_automation_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = null,
                    tint = StatusError,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "STOP ALL",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = StatusError
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // SECTION 5B: Interactive Phone Control Hub & Animated Installed Apps + Usage Telemetry
        PhoneControlAndAppsSection(
            telemetry = uiState.telemetry,
            insights = uiState.deviceInsights,
            installedApps = uiState.installedApps,
            isTorchOn = uiState.isTorchOn,
            isDndOn = uiState.isDndOn,
            ringerModeLabel = uiState.ringerModeLabel,
            mediaVolumePercent = uiState.mediaVolumePercent,
            brightnessPercent = uiState.brightnessPercent,
            onToggleTorch = onTorchClick,
            onToggleDnd = onToggleDnd,
            onToggleRinger = onToggleRinger,
            onAdjustVolume = onAdjustVolume,
            onCycleBrightness = onCycleBrightness,
            onOpenWifi = onOpenWifi,
            onOpenBluetooth = onOpenBluetooth,
            onOpenAlarm = onOpenAlarm,
            onOpenCamera = onOpenCamera,
            onScreenshot = onScreenshot,
            onLockScreen = onLockScreenClick,
            onOpenSystemSettings = onOpenSystemSettings,
            onLaunchApp = onLaunchApp,
            onSpeakInsights = onSpeakPhoneInsights,
            onRefreshInsights = onRefreshPhoneInsights,
            onGrantUsageAccess = onGrantUsageAccess,
            onPlayHudSound = onPlayHudSound,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        // SECTION 6: Floating Multiline Command Input + Voice FAB
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .bringIntoViewRequester(inputBringIntoView),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = commandText,
                onValueChange = { commandText = it },
                placeholder = {
                    Text(
                        when (mode) {
                            CoreVisualMode.ITACHI -> "Ask ITACHI audit or summon any core…"
                            CoreVisualMode.ULTRON -> "Send ULTRON directive or phone task…"
                            CoreVisualMode.IRIS -> "Ask IRIS or run live Google Search…"
                            CoreVisualMode.MAYA -> "Talk to MAYA in English, Bengali, or Hindi…"
                            CoreVisualMode.VENOM -> "Give VENOM a macro, boost, or screen task…"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = HudMuted
                    )
                },
                singleLine = false,
                minLines = 1,
                maxLines = 4,
                shape = accents.buttonShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accents.primaryGlow,
                    unfocusedBorderColor = accents.cardBorder,
                    focusedContainerColor = ObsidianCard.copy(alpha = 0.94f),
                    unfocusedContainerColor = ObsidianCard.copy(alpha = 0.78f),
                    focusedTextColor = HudWhite,
                    unfocusedTextColor = HudWhite,
                    cursorColor = accents.primaryGlow
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (commandText.isNotBlank()) {
                            onSendCommand(commandText)
                            commandText = ""
                        }
                    }
                ),
                modifier = Modifier
                    .weight(1f)
                    .onFocusEvent { state ->
                        if (state.isFocused) {
                            coroutineScope.launch {
                                delay(220L)
                                inputBringIntoView.bringIntoView()
                                scrollState.animateScrollTo(scrollState.maxValue)
                            }
                        }
                    }
                    .testTag("command_text_input")
            )

            Surface(
                onClick = {
                    if (commandText.isNotBlank()) {
                        onSendCommand(commandText)
                        commandText = ""
                    } else onMicClick()
                },
                shape = if (mode == CoreVisualMode.MAYA || mode == CoreVisualMode.IRIS) CircleShape else accents.buttonShape,
                color = if (isListening) StatusError else accents.primaryGlow,
                modifier = Modifier
                    .size(52.dp)
                    .testTag("command_action_fab")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when {
                            commandText.isNotBlank() -> Icons.AutoMirrored.Filled.Send
                            isListening -> Icons.Filled.Stop
                            else -> Icons.Filled.Mic
                        },
                        contentDescription = "Voice or send command",
                        tint = if (isListening) HudWhite else ObsidianVoid,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        AnimatedVisibility(visible = uiState.statusNotice != null) {
            uiState.statusNotice?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    color = accents.secondaryGlow,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
    }
}

@Composable
private fun QuickCoreSquareButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val accents = LocalHudAccents.current
    Surface(
        onClick = onClick,
        shape = accents.buttonShape,
        color = if (active) activeColor.copy(alpha = 0.24f) else ObsidianCard.copy(alpha = 0.85f),
        border = BorderStroke(1.2.dp, if (active) activeColor else accents.cardBorder),
        modifier = Modifier
            .size(50.dp)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) activeColor else HudSilver,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
