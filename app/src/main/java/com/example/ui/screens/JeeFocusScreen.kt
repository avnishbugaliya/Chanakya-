package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChanakyaSettings
import com.example.data.DistractionEventEntity
import com.example.focus.JeeDailySummary
import com.example.focus.JeeMentorContent
import com.example.ui.theme.AlertRose
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.ElectricCobalt
import com.example.ui.theme.KrishnaSaffron
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateCardElevated
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VerifiedEmerald

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JeeFocusScreen(
    settings: ChanakyaSettings,
    selectedSubject: String,
    selectedMinutes: Int,
    remainingSeconds: Int,
    isRunning: Boolean,
    dailySummary: JeeDailySummary,
    distractionEvents: List<DistractionEventEntity>,
    lastShieldNotice: String,
    onSelectSubject: (String) -> Unit,
    onSelectDuration: (Int) -> Unit,
    onStartFocus: () -> Unit,
    onStopFocus: () -> Unit,
    onToggleReelsShield: (Boolean) -> Unit,
    onToggleAdultFilter: (Boolean) -> Unit,
    onToggleKrishnaOverlay: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var quoteIndex by remember { mutableIntStateOf(0) }
    val minsDisplay = if (isRunning) remainingSeconds / 60 else selectedMinutes
    val secsDisplay = if (isRunning) remainingSeconds % 60 else 0
    val goalProgress = (dailySummary.totalMinutesToday.toFloat() / settings.dailyJeeGoalMinutes.coerceAtLeast(1)).coerceIn(0f, 1f)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("jee_lazy_list"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.School,
                    contentDescription = "JEE Mentor",
                    tint = KrishnaSaffron
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "JEE Mentor & Focus Shield",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Emergency calls & core utilities always stay unlocked",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }

        // Optional Krishna Motivational Card
        if (settings.krishnaFocusOverlayEnabled) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateCard),
                    border = BorderStroke(1.dp, KrishnaSaffron.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().testTag("krishna_overlay_card")
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(138.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_krishna_focus_1797266955730),
                                contentDescription = "Krishna Focus Illustration",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                            )
                        }
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Sankalpa • Focus Guidance",
                                style = MaterialTheme.typography.labelSmall,
                                color = KrishnaSaffron
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = JeeMentorContent.krishnaQuotes[quoteIndex % JeeMentorContent.krishnaQuotes.size],
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { quoteIndex++ },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("next_quote_button")
                            ) {
                                Text("Next Motivational Cue")
                            }
                        }
                    }
                }
            }
        }

        // Focus Pomodoro Cockpit
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateCardElevated),
                border = BorderStroke(1.dp, if (isRunning) KrishnaSaffron else SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "%02d:%02d".format(minsDisplay, secsDisplay),
                        style = MaterialTheme.typography.displaySmall,
                        color = if (isRunning) KrishnaSaffron else ElectricCobalt
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isRunning) "Deep Focus Active • $selectedSubject" else "Choose Subject & Sprint Duration",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        JeeMentorContent.subjects.forEach { subj ->
                            FilterChip(
                                selected = selectedSubject == subj,
                                onClick = { if (!isRunning) onSelectSubject(subj) },
                                label = { Text(subj) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricCobalt,
                                    selectedLabelColor = TextPrimary
                                ),
                                modifier = Modifier.testTag("jee_subject_$subj")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(25, 45, 60).forEach { mins ->
                            FilterChip(
                                selected = selectedMinutes == mins,
                                onClick = { if (!isRunning) onSelectDuration(mins) },
                                label = { Text("${mins}m") },
                                modifier = Modifier.testTag("jee_duration_$mins")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    if (isRunning) {
                        Button(
                            onClick = onStopFocus,
                            colors = ButtonDefaults.buttonColors(containerColor = AlertRose),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("stop_focus_button")
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Pause & Log Session")
                        }
                    } else {
                        Button(
                            onClick = onStartFocus,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCobalt),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("start_focus_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Start JEE Focus Session")
                        }
                    }
                }
            }
        }

        // Distraction Guardrails
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateCard),
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Shield, contentDescription = "Shield Settings", tint = CyanTelemetry)
                        Spacer(Modifier.width(8.dp))
                        Text("Adaptive Distraction Guardrails", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }

                    ShieldToggleRow(
                        title = "Reels & Shorts Surgical Blocker",
                        subtitle = "Blocks YouTube Shorts, IG Reels & Spotlight while preserving DMs & lectures.",
                        checked = settings.reelsShortsShieldEnabled,
                        onCheckedChange = onToggleReelsShield,
                        tag = "toggle_reels_shield"
                    )

                    ShieldToggleRow(
                        title = "Adult-Content Guardrail",
                        subtitle = "Filters adult domains & explicit queries with Biology/JEE allowlist.",
                        checked = settings.adultFilterEnabled,
                        onCheckedChange = onToggleAdultFilter,
                        tag = "toggle_adult_filter"
                    )

                    ShieldToggleRow(
                        title = "Krishna Motivational Overlay",
                        subtitle = "Displays serene Gita focus art & sankalpa prompts during study.",
                        checked = settings.krishnaFocusOverlayEnabled,
                        onCheckedChange = onToggleKrishnaOverlay,
                        tag = "toggle_krishna_overlay"
                    )

                    if (lastShieldNotice.isNotBlank()) {
                        Text(
                            text = "Last Shield Trigger: $lastShieldNotice",
                            style = MaterialTheme.typography.labelSmall,
                            color = AlertRose
                        )
                    }
                }
            }
        }

        // Daily Study Progress Report
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateCard),
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Daily Study Report", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${dailySummary.totalMinutesToday} / ${settings.dailyJeeGoalMinutes} min goal (${dailySummary.completedSessionsCount} sessions)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VerifiedEmerald
                    )
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { goalProgress },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        color = VerifiedEmerald,
                        trackColor = SlateCardElevated
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = dailySummary.weakAreaSuggestion,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }

        if (distractionEvents.isNotEmpty()) {
            item {
                Text(
                    text = "Recent Guardrail Interventions",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }
            items(distractionEvents.take(8), key = { it.id }) { evt ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateCard),
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Block,
                            contentDescription = "Blocked Distraction",
                            tint = AlertRose,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(evt.category, style = MaterialTheme.typography.labelSmall, color = AlertRose)
                            Text(evt.reason, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Text(evt.packageName, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShieldToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}
