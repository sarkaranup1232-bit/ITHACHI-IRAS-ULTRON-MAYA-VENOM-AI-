package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.SentimentDissatisfied
import androidx.compose.material.icons.filled.SentimentVeryDissatisfied
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AgentEmotion
import com.example.core.AgentMoodState
import com.example.core.EmotionPaletteResolver
import com.example.ui.theme.CoreVisualMode
import com.example.ui.theme.HudMuted
import com.example.ui.theme.HudSilver
import com.example.ui.theme.HudWhite
import com.example.ui.theme.LocalHudAccents
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.neonGlow

@Composable
fun AgentEmotionStrip(
    mode: CoreVisualMode,
    moodState: AgentMoodState,
    onSelectEmotion: (AgentEmotion?) -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalHudAccents.current
    val activeEmotion = moodState.emotion
    val isManual = moodState.isManualLock

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(vertical = 2.dp)
    ) {
        item(key = "mood_auto") {
            val selected = !isManual
            Surface(
                onClick = { onSelectEmotion(null) },
                shape = accents.buttonShape,
                color = if (selected) accents.secondaryGlow.copy(alpha = 0.22f) else ObsidianCard.copy(alpha = 0.78f),
                border = BorderStroke(
                    width = if (selected) 1.35.dp else 0.9.dp,
                    color = if (selected) accents.secondaryGlow else accents.cardBorder.copy(alpha = 0.45f)
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("mood_chip_auto")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = "Auto emotion detection",
                        tint = if (selected) accents.secondaryGlow else HudMuted,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (selected) "AUTO • ${activeEmotion.shortBadge}" else "AUTO",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        ),
                        color = if (selected) HudWhite else HudSilver,
                        maxLines = 1
                    )
                }
            }
        }

        items(AgentEmotion.entries, key = { it.name }) { emotion ->
            val selected = isManual && activeEmotion == emotion
            val resolved = EmotionPaletteResolver.paletteFor(mode, emotion)
            val icon = when (emotion) {
                AgentEmotion.CALM -> Icons.Filled.Mood
                AgentEmotion.HAPPY -> Icons.Filled.Favorite
                AgentEmotion.ANGRY -> Icons.Filled.Whatshot
                AgentEmotion.SAD -> Icons.Filled.SentimentDissatisfied
                AgentEmotion.ABHIMAN -> Icons.Filled.SentimentVeryDissatisfied
            }
            val label = when {
                emotion == AgentEmotion.ABHIMAN && mode == CoreVisualMode.MAYA -> "ABHIMAN"
                emotion == AgentEmotion.ABHIMAN -> "DISTANT"
                else -> emotion.shortBadge
            }

            Surface(
                onClick = { onSelectEmotion(emotion) },
                shape = accents.buttonShape,
                color = if (selected) resolved.primary.copy(alpha = 0.28f) else ObsidianCard.copy(alpha = 0.72f),
                border = BorderStroke(
                    width = if (selected) 1.4.dp else 0.9.dp,
                    color = if (selected) resolved.primary else resolved.primary.copy(alpha = 0.34f)
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("mood_chip_${emotion.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = emotion.labelEn,
                        tint = if (selected) resolved.primary else resolved.primary.copy(alpha = 0.75f),
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp
                        ).neonGlow(if (selected) resolved.primary else HudWhite.copy(alpha = 0f), blur = 8f),
                        color = if (selected) HudWhite else HudSilver,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun MayaAbhimanBanner(
    mode: CoreVisualMode,
    moodState: AgentMoodState,
    onPacifyMaya: () -> Unit,
    modifier: Modifier = Modifier
) {
    val showBanner = mode == CoreVisualMode.MAYA &&
        (moodState.requiresApology ||
            moodState.emotion == AgentEmotion.ABHIMAN ||
            moodState.emotion == AgentEmotion.ANGRY)

    AnimatedVisibility(visible = showBanner, modifier = modifier) {
        val accents = LocalHudAccents.current
        HudGlassCard(
            highlightBorder = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("maya_abhiman_banner")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                        Icon(
                            imageVector = Icons.Filled.SentimentVeryDissatisfied,
                            contentDescription = "Maya Abhiman alert",
                            tint = accents.primaryGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "MAYA ${moodState.emotion.shortBadge} • APOLOGY REQUESTED",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = accents.secondaryGlow
                        )
                    }
                    StatusBadge(label = "URGENT BYPASS ON", activeColor = accents.primaryGlow)
                }

                val heldTask = moodState.pendingCasualCommand
                Text(
                    text = if (!heldTask.isNullOrBlank()) {
                        "Held casual request: \"$heldTask\" — say sorry to pacify Maya, or send any urgent command anytime."
                    } else {
                        "Maya is upset right now. Say \"Sorry\" nicely for casual requests (urgent/alarm/call tasks still run instantly)."
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                    color = HudWhite,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Button(
                    onClick = onPacifyMaya,
                    shape = accents.buttonShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accents.primaryGlow,
                        contentColor = ObsidianVoid
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pacify_maya_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "SAY SORRY & PACIFY MAYA • সরি বলুন",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }
            }
        }
    }
}
