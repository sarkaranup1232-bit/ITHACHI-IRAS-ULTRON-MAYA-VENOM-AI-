package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.HudSilver
import com.example.ui.theme.HudWhite
import com.example.ui.theme.LocalHudAccents
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald

data class PendingAutomation(
    val action: String,
    val argument: String,
    val modeName: String,
    val originalCommand: String,
    val title: String,
    val summary: String,
    val riskLabel: String
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SafetyApprovalDialog(
    pending: PendingAutomation,
    onApprove: () -> Unit,
    onCancel: () -> Unit
) {
    val accents = LocalHudAccents.current
    val stages = listOf("OBSERVE", "PLAN", "SAFETY CHECK", "APPROVAL", "EXECUTE", "VERIFY")

    Dialog(onDismissRequest = onCancel) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = ObsidianCard,
            border = BorderStroke(1.5.dp, StatusAmber.copy(alpha = 0.78f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = StatusAmber,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = "APPROVAL REQUIRED",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = StatusAmber
                        )
                        Text(
                            text = "${pending.modeName} • ${pending.riskLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = HudSilver
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    stages.forEachIndexed { index, stage ->
                        val current = index == 3
                        val done = index < 3
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = when {
                                current -> StatusAmber.copy(alpha = 0.22f)
                                done -> StatusEmerald.copy(alpha = 0.16f)
                                else -> ObsidianVoid.copy(alpha = 0.6f)
                            },
                            border = BorderStroke(
                                1.dp,
                                when {
                                    current -> StatusAmber
                                    done -> StatusEmerald.copy(alpha = 0.7f)
                                    else -> accents.cardBorder
                                }
                            )
                        ) {
                            Text(
                                text = stage,
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    current -> StatusAmber
                                    done -> StatusEmerald
                                    else -> HudSilver
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianVoid.copy(alpha = 0.68f),
                    border = BorderStroke(1.dp, accents.cardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = pending.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = HudWhite
                        )
                        Text(
                            text = pending.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = HudSilver
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("safety_cancel_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("STOP")
                    }
                    Button(
                        onClick = onApprove,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StatusEmerald,
                            contentColor = ObsidianVoid
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("safety_approve_button")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("APPROVE", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
