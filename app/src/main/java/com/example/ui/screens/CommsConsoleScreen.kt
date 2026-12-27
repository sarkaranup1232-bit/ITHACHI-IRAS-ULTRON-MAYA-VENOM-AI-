package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.example.core.AgentEmotion
import com.example.core.GuideStep
import com.example.core.HudSound
import com.example.core.SearchIntelCard
import kotlinx.coroutines.delay
import com.example.service.CapturedNotification
import com.example.ui.CommsMessage
import com.example.ui.MessageSender
import com.example.ui.OrbitUiState
import com.example.ui.components.AgentEmotionStrip
import com.example.ui.components.HudGlassCard
import com.example.ui.components.MayaAbhimanBanner
import com.example.ui.components.RoboticReticleOverlayCanvas
import com.example.ui.components.SearchIntelCardRow
import com.example.ui.components.StatusBadge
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

@Composable
fun CommsConsoleScreen(
    uiState: OrbitUiState,
    notifications: List<CapturedNotification>,
    isListening: Boolean,
    onSendCommand: (String) -> Unit,
    onSpeakMessage: (String) -> Unit,
    onSelectEmotion: (AgentEmotion?) -> Unit,
    onPacifyMaya: () -> Unit,
    onCopiedNotice: () -> Unit,
    onMicClick: () -> Unit,
    onPickImageForIris: () -> Unit,
    onStartRoboticGuide: () -> Unit,
    onProjectGuideOnScreen: (List<GuideStep>) -> Unit,
    onStepVisualGuide: (GuideStep, Boolean) -> Unit = { _, _ -> },
    onPlayHudSound: (HudSound) -> Unit = {},
    onOpenUrl: (String) -> Unit,
    onSaveSearchCard: (SearchIntelCard) -> Unit,
    onSummarizeWhatsApp: () -> Unit,
    onClearComms: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalHudAccents.current
    val clipboard = LocalClipboardManager.current
    var draft by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    val starterPrompts = when (uiState.settings.visualMode) {
        com.example.ui.theme.CoreVisualMode.ITACHI -> listOf(
            "Run Itachi security audit",
            "Dry-run audit report",
            "Verify screen safety",
            "Activate Maya"
        )
        com.example.ui.theme.CoreVisualMode.ULTRON -> listOf(
            "Ultron route phone controls",
            "Trigger shatter boost",
            "Scan suspicious links",
            "Activate Venom"
        )
        com.example.ui.theme.CoreVisualMode.IRIS -> listOf(
            "Check today's live weather",
            "Free Fire official updates",
            "Verify if this link is real",
            "Activate Itachi"
        )
        com.example.ui.theme.CoreVisualMode.MAYA -> listOf(
            "Maya write a social caption",
            "Summarize WhatsApp alerts",
            "Fix screen share privacy",
            "Activate Ultron"
        )
        com.example.ui.theme.CoreVisualMode.VENOM -> listOf(
            "Run Venom overdrive",
            "Analyze device cache clutter",
            "Read active screen aloud",
            "Activate Maya"
        )
    }

    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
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
                            imageVector = Icons.Filled.Forum,
                            contentDescription = null,
                            tint = accents.primaryGlow,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = "ITACHI CONSOLE",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp
                        ).neonGlow(accents.primaryGlow, blur = 16f, alpha = 0.85f),
                        color = HudWhite
                    )
                    Text(
                        text = "ACTIVE CORE: ${uiState.settings.visualMode.displayName} • ${uiState.activeEmotion.shortBadge}",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp)
                            .neonGlow(accents.secondaryGlow, blur = 10f, alpha = 0.65f),
                        color = accents.secondaryGlow
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                StatusBadge(
                    label = uiState.activeRoutingPath,
                    activeColor = if (uiState.activeRoutingPath == "DEEP PATH") StatusAmber else accents.primaryGlow
                )
                if (uiState.messages.isNotEmpty()) {
                    IconButton(
                        onClick = onClearComms,
                        modifier = Modifier.testTag("clear_comms_button")
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear chat", tint = HudSilver)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        AgentEmotionStrip(
            mode = uiState.settings.visualMode,
            moodState = uiState.activeMoodState,
            onSelectEmotion = onSelectEmotion,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
        )

        MayaAbhimanBanner(
            mode = uiState.settings.visualMode,
            moodState = uiState.activeMoodState,
            onPacifyMaya = onPacifyMaya,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(top = 6.dp)
        )

        // Captured WhatsApp / Notification Banner
        val waCount = notifications.count { it.isWhatsApp }
        if (notifications.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                onClick = onSummarizeWhatsApp,
                shape = accents.cardShape,
                color = StatusEmerald.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, StatusEmerald.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.Notifications, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(18.dp))
                    Text(
                        text = if (waCount > 0) {
                            "$waCount WhatsApp alert(s) ready • Tap for MAYA summary"
                        } else {
                            "${notifications.size} app alert(s) captured • Tap to brief"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = HudWhite
                    )
                }
            }
        }

        if (uiState.messages.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                contentAlignment = Alignment.Center
            ) {
                HudGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = accents.primaryGlow.copy(alpha = 0.14f),
                            border = BorderStroke(1.2.dp, accents.primaryGlow.copy(alpha = 0.72f)),
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Forum,
                                    contentDescription = null,
                                    tint = accents.primaryGlow,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                        Text(
                            text = "UNIFIED NEURAL LINK READY",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.4.sp
                            ).neonGlow(accents.primaryGlow, blur = 14f, alpha = 0.78f),
                            color = HudWhite
                        )
                        Text(
                            text = "Speak or type in English, Bengali, or Hindi inside one unified ITACHI console — call Itachi, Ultron, Iris, Maya, or Venom anytime to switch cores instantly.",
                            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
                            color = HudSilver
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                items(uiState.messages, key = { it.id }) { msg ->
                    CommsBubble(
                        message = msg,
                        onSpeak = { onSpeakMessage(msg.text) },
                        onCopy = {
                            clipboard.setText(AnnotatedString(msg.text))
                            onCopiedNotice()
                        },
                        onOpenUrl = onOpenUrl,
                        onSaveSearchCard = onSaveSearchCard,
                        onProjectGuideOnScreen = {
                            onPlayHudSound(HudSound.SCIENTIFIC_OPEN)
                            onProjectGuideOnScreen(msg.guideSteps)
                        },
                        onStepVisualGuide = onStepVisualGuide,
                        onPlayHudSound = onPlayHudSound
                    )
                }
            }
        }

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 6.dp)
        ) {
            items(starterPrompts) { prompt ->
                Surface(
                    onClick = { onSendCommand(prompt) },
                    shape = accents.buttonShape,
                    color = accents.cardColor.copy(alpha = 0.86f),
                    border = BorderStroke(1.2.dp, accents.primaryGlow.copy(alpha = 0.68f)),
                    modifier = Modifier.height(48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = accents.secondaryGlow,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(prompt, style = MaterialTheme.typography.bodyMedium, color = HudSilver, maxLines = 1)
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(bottom = 12.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onPickImageForIris,
                modifier = Modifier.testTag("comms_pick_image_button")
            ) {
                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = "Scan image with IRIS", tint = accents.primaryGlow)
            }
            IconButton(
                onClick = onStartRoboticGuide,
                modifier = Modifier.testTag("comms_robotic_guide_button")
            ) {
                Icon(Icons.Filled.Radar, contentDescription = "Launch robotic floating arrow guide", tint = accents.secondaryGlow)
            }
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("Send directive to ${uiState.settings.visualMode.displayName}…", style = MaterialTheme.typography.bodyMedium, color = HudMuted) },
                singleLine = false,
                minLines = 1,
                maxLines = 4,
                shape = accents.buttonShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accents.primaryGlow,
                    unfocusedBorderColor = accents.cardBorder,
                    focusedContainerColor = ObsidianCard.copy(alpha = 0.94f),
                    unfocusedContainerColor = ObsidianCard.copy(alpha = 0.80f),
                    focusedTextColor = HudWhite,
                    unfocusedTextColor = HudWhite,
                    cursorColor = accents.primaryGlow
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (draft.isNotBlank()) {
                            onSendCommand(draft)
                            draft = ""
                        }
                    }
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("comms_text_input")
            )
            Surface(
                onClick = {
                    if (draft.isNotBlank()) {
                        onSendCommand(draft)
                        draft = ""
                    } else onMicClick()
                },
                shape = CircleShape,
                color = if (isListening) StatusError else accents.primaryGlow,
                modifier = Modifier
                    .size(52.dp)
                    .testTag("comms_action_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when {
                            draft.isNotBlank() -> Icons.AutoMirrored.Filled.Send
                            isListening -> Icons.Filled.Stop
                            else -> Icons.Filled.Mic
                        },
                        contentDescription = "Send or speak",
                        tint = if (isListening) HudWhite else ObsidianVoid,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CommsBubble(
    message: CommsMessage,
    onSpeak: () -> Unit,
    onCopy: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onSaveSearchCard: (SearchIntelCard) -> Unit,
    onProjectGuideOnScreen: () -> Unit,
    onStepVisualGuide: (GuideStep, Boolean) -> Unit,
    onPlayHudSound: (HudSound) -> Unit
) {
    val accents = LocalHudAccents.current
    if (message.sender == MessageSender.SYSTEM) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = CircleShape,
                color = accents.primaryGlow.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, accents.primaryGlow.copy(alpha = 0.68f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accents.primaryGlow,
                        modifier = Modifier.size(6.dp)
                    ) {}
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        ),
                        color = HudWhite
                    )
                }
            }
        }
        return
    }
    val isUser = message.sender == MessageSender.USER
    val accentColor = when {
        message.isError -> StatusError
        isUser -> accents.secondaryGlow
        else -> accents.primaryGlow
    }
    val borderColor = accentColor.copy(alpha = if (isUser) 0.75f else 0.58f)
    val bgBrush = if (isUser) {
        Brush.linearGradient(
            colors = listOf(
                accents.primaryGlow.copy(alpha = 0.30f),
                accents.cardColor.copy(alpha = 0.90f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                accents.cardColor.copy(alpha = 0.92f),
                accents.deepTint.copy(alpha = 0.86f)
            )
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
        ) {
            Surface(
                shape = accents.cardShape,
                color = androidx.compose.ui.graphics.Color.Transparent,
                border = BorderStroke(1.3.dp, borderColor),
                modifier = Modifier.widthIn(max = 336.dp)
            ) {
                Row(
                    modifier = Modifier
                        .background(bgBrush)
                        .height(IntrinsicSize.Min)
                ) {
                    if (!isUser) {
                        Box(
                            modifier = Modifier
                                .width(3.5.dp)
                                .fillMaxHeight()
                                .background(accentColor)
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = accentColor,
                                modifier = Modifier.size(6.dp)
                            ) {}
                            Text(
                                text = if (isUser) "YOU" else message.modeName,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp
                                ).neonGlow(accentColor, blur = 10f, alpha = 0.75f),
                                color = accentColor
                            )
                            Text(
                                text = "• ${message.timestamp}",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp),
                                color = HudMuted
                            )
                            if (message.isStreaming) {
                                Spacer(modifier = Modifier.width(2.dp))
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 1.8.dp,
                                    color = accents.primaryGlow
                                )
                            }
                        }

                        // Visual Robotic Guide Overlay on analyzed screenshot with scientific step audio tour
                        if (!isUser && message.attachedPreview != null && message.guideSteps.isNotEmpty()) {
                            var stepIdx by remember(message.id) { mutableIntStateOf(0) }
                            var autoPlayTour by remember(message.id) { mutableStateOf(false) }
                            val activeStep = message.guideSteps.getOrNull(stepIdx.coerceIn(0, message.guideSteps.lastIndex))

                            LaunchedEffect(autoPlayTour, message.id, message.guideSteps.size) {
                                if (autoPlayTour && message.guideSteps.size > 1) {
                                    onPlayHudSound(HudSound.SCIENTIFIC_OPEN)
                                    onStepVisualGuide(message.guideSteps[stepIdx.coerceIn(0, message.guideSteps.lastIndex)], true)
                                    while (autoPlayTour && stepIdx < message.guideSteps.lastIndex) {
                                        delay(2600L)
                                        if (!autoPlayTour) break
                                        stepIdx = (stepIdx + 1).coerceAtMost(message.guideSteps.lastIndex)
                                        onStepVisualGuide(message.guideSteps[stepIdx], true)
                                    }
                                    if (autoPlayTour) {
                                        delay(2200L)
                                        onPlayHudSound(HudSound.ROBOTIC_LOCK)
                                        autoPlayTour = false
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 10f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ObsidianVoid)
                            ) {
                                Image(
                                    bitmap = message.attachedPreview.asImageBitmap(),
                                    contentDescription = "IRIS robotic guided screenshot",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                                RoboticReticleOverlayCanvas(activeStep = activeStep)
                                activeStep?.let { step ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = ObsidianVoid.copy(alpha = 0.88f),
                                        border = BorderStroke(1.dp, accents.primaryGlow),
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(6.dp)
                                    ) {
                                        Text(
                                            text = "STEP ${step.stepNumber}/${message.guideSteps.size} • ${step.title}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = accents.primaryGlow,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            activeStep?.let { step ->
                                Text(
                                    text = step.instruction,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accents.secondaryGlow,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (message.guideSteps.size > 1) {
                                    OutlinedButton(
                                        onClick = {
                                            autoPlayTour = false
                                            val prev = if (stepIdx > 0) stepIdx - 1 else message.guideSteps.lastIndex
                                            stepIdx = prev
                                            onStepVisualGuide(message.guideSteps[prev], true)
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, accents.cardBorder),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous target", tint = HudWhite, modifier = Modifier.size(16.dp))
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            autoPlayTour = false
                                            val next = (stepIdx + 1) % message.guideSteps.size
                                            stepIdx = next
                                            onStepVisualGuide(message.guideSteps[next], true)
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, accents.secondaryGlow),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Filled.SkipNext, contentDescription = "Next target", tint = accents.secondaryGlow, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("NEXT", style = MaterialTheme.typography.labelSmall, color = HudWhite)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            if (!autoPlayTour && stepIdx >= message.guideSteps.lastIndex) {
                                                stepIdx = 0
                                            }
                                            autoPlayTour = !autoPlayTour
                                            if (!autoPlayTour) onPlayHudSound(HudSound.UI_TICK)
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, if (autoPlayTour) StatusEmerald else accents.secondaryGlow),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (autoPlayTour) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = if (autoPlayTour) "Pause step tour" else "Play step tour",
                                            tint = if (autoPlayTour) StatusEmerald else accents.secondaryGlow,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(if (autoPlayTour) "STOP" else "TOUR", style = MaterialTheme.typography.labelSmall, color = HudWhite)
                                    }
                                }
                                OutlinedButton(
                                    onClick = onProjectGuideOnScreen,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, accents.primaryGlow),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Radar, contentDescription = null, tint = accents.primaryGlow, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("FLOAT ARROWS", style = MaterialTheme.typography.labelSmall, color = HudWhite, maxLines = 1)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(7.dp))

                        Text(
                            text = if (message.text.isEmpty() && message.isStreaming) "Thinking…" else message.text,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 15.5.sp,
                                lineHeight = 23.5.sp,
                                letterSpacing = 0.2.sp
                            ),
                            color = if (message.isError) StatusError else HudWhite
                        )

                        if (!isUser && !message.isStreaming && message.text.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                IconButton(
                                    onClick = onSpeak,
                                    modifier = Modifier.testTag("bubble_speak_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Speak reply",
                                        tint = accents.secondaryGlow,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onCopy,
                                    modifier = Modifier.testTag("bubble_copy_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "Copy reply",
                                        tint = HudSilver,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (isUser) {
                        Box(
                            modifier = Modifier
                                .width(3.5.dp)
                                .fillMaxHeight()
                                .background(accentColor)
                        )
                    }
                }
            }
        }

        // Visual Google Search Intel Cards (Images + Bullet Points + Verified Sources)
        if (!isUser && message.searchCards.isNotEmpty()) {
            SearchIntelCardRow(
                cards = message.searchCards,
                onOpenUrl = onOpenUrl,
                onSaveCardToMemory = onSaveSearchCard
            )
        }
    }
}
