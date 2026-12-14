package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.hardware.HardwareSnapshot
import com.example.data.ChanakyaSettings
import com.example.data.ConversationTurnEntity
import com.example.ui.OrbPhase
import com.example.ui.PendingConfirmation
import com.example.ui.components.IntelligenceOrb
import com.example.ui.theme.AlertRose
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.ElectricCobalt
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateCardElevated
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VerifiedEmerald

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OrbConsoleScreen(
    orbPhase: OrbPhase,
    rmsAmplitude: Float,
    settings: ChanakyaSettings,
    hardware: HardwareSnapshot,
    turns: List<ConversationTurnEntity>,
    partialTranscript: String,
    statusMessage: String,
    cloudNotice: String?,
    continuousSecondsRemaining: Int,
    pendingConfirmation: PendingConfirmation?,
    onOrbClick: () -> Unit,
    onStopClick: () -> Unit,
    onSubmitCommand: (String) -> Unit,
    onConfirmPlan: () -> Unit,
    onDismissPlan: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inputCommand by remember { mutableStateOf("") }
    var orbExpanded by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(turns.size) {
        if (turns.isNotEmpty()) {
            listState.animateScrollToItem(turns.lastIndex)
        }
    }

    val sampleCommands = remember {
        listOf(
            "YouTube kholo",
            "Volume thoda badhao",
            "Padhai shuru kar",
            "Termux mein python server chalao",
            "Yaad rakhna kal Physics mock test hai",
            "Aaj ki padhai ki report dikhao"
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        // Brand & Hardware Headroom Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "CHANAKYA",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
                Text(
                    text = "POWERED BY XTRAY",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCobalt
                )
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SlateCard,
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier
                    .clickable { orbExpanded = !orbExpanded }
                    .minimumInteractiveComponentSize()
                    .testTag("hardware_status_chip")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = "Offline Hardware Tier",
                        tint = VerifiedEmerald,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (continuousSecondsRemaining > 0) {
                            "Follow-up ${continuousSecondsRemaining}s"
                        } else {
                            "${hardware.availableRamMb} MB Free"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (continuousSecondsRemaining > 0) CyanTelemetry else TextSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Scrollable Intelligence Workspace
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    IntelligenceOrb(
                        phase = orbPhase,
                        rmsAmplitude = rmsAmplitude,
                        expanded = orbExpanded,
                        onClick = onOrbClick
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = settings.selectedGreeting,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    if (partialTranscript.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SlateCardElevated,
                            border = BorderStroke(1.dp, CyanTelemetry.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "Live: $partialTranscript",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CyanTelemetry,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    } else if (statusMessage.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (cloudNotice != null) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SlateCardElevated),
                        border = BorderStroke(1.dp, RoyalViolet.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth().testTag("cloud_ai_notice_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = "Cloud AI Notice",
                                tint = RoyalViolet
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = cloudNotice,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            // Explicit Action Plan & Confirmation Card for Sensitive / Termux Actions
            if (pendingConfirmation != null) {
                item {
                    AnimatedVisibility(visible = true) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SlateCardElevated),
                            border = BorderStroke(1.dp, ElectricCobalt),
                            modifier = Modifier.fillMaxWidth().testTag("action_confirmation_card")
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Terminal,
                                        contentDescription = "Action Plan Confirmation",
                                        tint = ElectricCobalt
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (pendingConfirmation.termuxPlan != null) {
                                            "Termux Safe Execution Preview"
                                        } else {
                                            "Confirm Action Plan"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                if (pendingConfirmation.termuxPlan != null) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.background,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "$ ${pendingConfirmation.termuxPlan.previewCommand}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CyanTelemetry,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Risk: ${pendingConfirmation.termuxPlan.riskLevel.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                } else {
                                    pendingConfirmation.analysis.planSteps.forEach { step ->
                                        Text(
                                            text = "${step.stepIndex}. ${step.description}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = onDismissPlan,
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("cancel_plan_button")
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = null, tint = AlertRose)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Cancel", color = AlertRose)
                                    }
                                    Button(
                                        onClick = onConfirmPlan,
                                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCobalt),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("confirm_plan_button")
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Approve & Run")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (turns.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SlateCard),
                        border = BorderStroke(1.dp, SubtleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Try Natural Hinglish / Hindi / English Commands",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Say \"Chanakya\" or tap a quick command below. Follow-up commands work without repeating the wake word.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                sampleCommands.forEachIndexed { idx, cmd ->
                                    AssistChip(
                                        onClick = { onSubmitCommand(cmd) },
                                        label = { Text(cmd, style = MaterialTheme.typography.bodyMedium) },
                                        colors = AssistChipDefaults.assistChipColors(
                                            containerColor = SlateCardElevated,
                                            labelColor = TextPrimary
                                        ),
                                        modifier = Modifier.testTag("sample_cmd_chip_$idx")
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                items(turns, key = { it.id }) { turn ->
                    val isUser = turn.role == "USER"
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isUser) SlateCardElevated else SlateCard
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (isUser) ElectricCobalt.copy(alpha = 0.4f) else SubtleBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isUser) "YOU" else "CHANAKYA",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isUser) CyanTelemetry else RoyalViolet
                                )
                                if (turn.intentName.isNotBlank()) {
                                    Text(
                                        text = "${turn.intentName} • ${(turn.confidence * 100).toInt()}% • ${turn.verifiedOutcome}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = turn.message,
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Bottom Voice + Hinglish Command Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalIconButton(
                onClick = if (orbPhase == OrbPhase.LISTENING || orbPhase == OrbPhase.SPEAKING) onStopClick else onOrbClick,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = if (orbPhase == OrbPhase.LISTENING) AlertRose else ElectricCobalt,
                    contentColor = TextPrimary
                ),
                modifier = Modifier.size(50.dp).testTag("mic_toggle_button")
            ) {
                Icon(
                    imageVector = if (orbPhase == OrbPhase.LISTENING || orbPhase == OrbPhase.SPEAKING) {
                        Icons.Default.Stop
                    } else {
                        Icons.Default.Mic
                    },
                    contentDescription = "Toggle Microphone Listening"
                )
            }

            OutlinedTextField(
                value = inputCommand,
                onValueChange = { inputCommand = it },
                placeholder = {
                    Text(
                        "Type Hinglish / Hindi / English...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    if (inputCommand.isNotBlank()) {
                        onSubmitCommand(inputCommand)
                        inputCommand = ""
                    }
                }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricCobalt,
                    unfocusedBorderColor = SubtleBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f).testTag("command_input_field")
            )

            FilledTonalIconButton(
                onClick = {
                    if (inputCommand.isNotBlank()) {
                        onSubmitCommand(inputCommand)
                        inputCommand = ""
                    }
                },
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = RoyalViolet,
                    contentColor = TextPrimary
                ),
                modifier = Modifier.size(50.dp).testTag("send_command_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send Command"
                )
            }
        }
    }
}
