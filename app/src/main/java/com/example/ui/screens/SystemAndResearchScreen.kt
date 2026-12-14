package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.hardware.HardwareSnapshot
import com.example.data.ChanakyaSettings
import com.example.operator.TermuxBridge
import com.example.service.ChanakyaAccessibilityService
import com.example.ui.BenchmarkSummary
import com.example.ui.theme.AlertRose
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.ElectricCobalt
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateCardElevated
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VerifiedEmerald
import com.example.ui.theme.ChanakyaThemePreset

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SystemAndResearchScreen(
    hardware: HardwareSnapshot,
    settings: ChanakyaSettings,
    voiceModelLabel: String,
    benchmarkSummary: BenchmarkSummary?,
    onRefreshHardware: () -> Unit,
    onRunBenchmark: () -> Unit,
    onStageTermuxGoal: (String) -> Unit,
    onOpenTermux: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    onToggleVoiceService: (Boolean) -> Unit,
    onSelectGreeting: (String) -> Unit,
    onSelectTheme: (ChanakyaThemePreset) -> Unit,
    onSelectSpeechLang: (String) -> Unit,
    onToggleCloudEscalation: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var termuxGoalInput by remember { mutableStateOf("Termux mein python server chalao") }
    var voiceServiceActive by remember { mutableStateOf(false) }
    val termuxInstalled = remember(context) { TermuxBridge.isTermuxInstalled(context) }
    val accessibilityOn = ChanakyaAccessibilityService.isServiceEnabled()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("system_lazy_list"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateCard),
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Image(
                        painter = painterResource(id = R.drawable.img_chanakya_banner_1797266953788),
                        contentDescription = "Chanakya XTRAY Architecture Banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(126.dp)
                            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    )
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("XTRAY Systems, Termux & Diagnostics", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Text("Adaptive Hardware Engine • Permission Bridges • NLU Benchmarks", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }
            }
        }

        // Hardware Profiler Card (Snapdragon 680 / 4 GB RAM Protection)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateCardElevated),
                border = BorderStroke(1.dp, ElectricCobalt.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Memory, contentDescription = "Hardware Profiler", tint = ElectricCobalt)
                        Spacer(Modifier.width(8.dp))
                        Text("Hardware-Adaptive Profile", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Text("Device: ${hardware.deviceModel} (${hardware.socHardware})", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Text("RAM: ${hardware.availableRamMb} MB free / ${hardware.totalPhysicalRamMb} MB physical • ${hardware.cpuCores} cores (${hardware.primaryAbi})", style = MaterialTheme.typography.labelSmall, color = CyanTelemetry)
                    Text("ISA Flags: NEON=${hardware.hasNeon} • DotProd=${hardware.hasDotProd} • FP16=${hardware.hasFp16} • I8MM=${hardware.hasI8mm}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text("Thermal: ${hardware.thermalStatusLabel} • Tier: ${hardware.tier.displayName}", style = MaterialTheme.typography.labelSmall, color = VerifiedEmerald)
                    hardware.warnings.forEach { warn ->
                        Text("• $warn", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    OutlinedButton(
                        onClick = onRefreshHardware,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("refresh_hardware_button")
                    ) {
                        Text("Re-inspect CPU & RAM")
                    }
                }
            }
        }

        // Termux RUN_COMMAND Bridge
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateCard),
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Terminal, contentDescription = "Termux", tint = CyanTelemetry)
                        Spacer(Modifier.width(8.dp))
                        Text("Termux RUN_COMMAND Bridge", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Text(
                        text = if (termuxInstalled) {
                            "Termux detected. Set allow-external-apps=true in ~/.termux/termux.properties."
                        } else {
                            "Termux not installed yet. Workflows still preview safely before dispatch."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (termuxInstalled) VerifiedEmerald else TextSecondary
                    )
                    OutlinedTextField(
                        value = termuxGoalInput,
                        onValueChange = { termuxGoalInput = it },
                        label = { Text("Natural-Language Dev Goal") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("termux_goal_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onStageTermuxGoal(termuxGoalInput) },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCobalt),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("stage_termux_button")
                        ) {
                            Text("Preview Plan")
                        }
                        OutlinedButton(
                            onClick = onOpenTermux,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("open_termux_button")
                        ) {
                            Text("Open Termux")
                        }
                    }
                }
            }
        }

        // System Permissions & Background Services
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateCard),
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Security, contentDescription = "Permissions", tint = RoyalViolet)
                        Spacer(Modifier.width(8.dp))
                        Text("Permissions & Operator Bridges", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Persistent Voice Foreground Guard", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                            Text("Keeps call-recovery & mic listener alive on Android 15.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                        Switch(
                            checked = voiceServiceActive,
                            onCheckedChange = {
                                voiceServiceActive = it
                                onToggleVoiceService(it)
                            },
                            modifier = Modifier.testTag("toggle_voice_fg_service")
                        )
                    }
                    Text(
                        text = "Accessibility Operator: ${if (accessibilityOn) "ACTIVE" else "INACTIVE"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (accessibilityOn) VerifiedEmerald else AlertRose
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onOpenAccessibilitySettings,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Accessibility")
                        }
                        OutlinedButton(
                            onClick = onOpenUsageAccessSettings,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Usage Access")
                        }
                    }
                }
            }
        }

        // Personality, Greetings, Theme & Speech
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateCard),
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Build, contentDescription = "Customization", tint = ElectricCobalt)
                        Spacer(Modifier.width(8.dp))
                        Text("Personality, Voice & Theme", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Text("Voice Engine: $voiceModelLabel", style = MaterialTheme.typography.labelSmall, color = CyanTelemetry)

                    Text("Greeting Preset", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    ChanakyaSettings.PRESET_GREETINGS.forEach { greet ->
                        FilterChip(
                            selected = settings.selectedGreeting == greet,
                            onClick = { onSelectGreeting(greet) },
                            label = { Text(greet) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Text("Theme Preset", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChanakyaThemePreset.entries.forEach { preset ->
                            FilterChip(
                                selected = settings.themePreset == preset,
                                onClick = { onSelectTheme(preset) },
                                label = { Text(preset.label) }
                            )
                        }
                    }

                    Text("Speech Recognition Locale", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("HINGLISH_AUTO" to "Hinglish", "HI_IN" to "Hindi", "EN_IN" to "English-IN").forEach { (code, label) ->
                            FilterChip(
                                selected = settings.speechLanguageMode == code,
                                onClick = { onSelectSpeechLang(code) },
                                label = { Text(label) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Optional Cloud AI Escalation", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                            Text("Currently uses transparent offline fallback (Firebase declined).", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                        Switch(
                            checked = settings.cloudEscalationAllowed,
                            onCheckedChange = onToggleCloudEscalation,
                            modifier = Modifier.testTag("toggle_cloud_escalation")
                        )
                    }
                }
            }
        }

        // Live In-App NLU Benchmark & Research Catalog Summary
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateCardElevated),
                border = BorderStroke(1.dp, RoyalViolet.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Speed, contentDescription = "Benchmark", tint = RoyalViolet)
                        Spacer(Modifier.width(8.dp))
                        Text("Semantic NLU Self-Benchmark & Ecosystem", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Text(
                        text = "Architecture enforces Apache-2.0/MIT clean licensing (Sherpa-ONNX, Shruti, Vani-TTS, Soniqo, LiteRT-LM) and avoids GPL-3.0 binary linking.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Button(
                        onClick = onRunBenchmark,
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("run_benchmark_button")
                    ) {
                        Text("Run Live Hinglish Intent Benchmark")
                    }
                    if (benchmarkSummary != null) {
                        Text(
                            text = "Verified: ${benchmarkSummary.passed}/${benchmarkSummary.totalTested} (${"%.1f".format(benchmarkSummary.accuracyPercent)}%) • Avg ${"%.2f".format(benchmarkSummary.avgLatencyMs)} ms/cmd",
                            style = MaterialTheme.typography.labelSmall,
                            color = VerifiedEmerald
                        )
                    }
                }
            }
        }
    }
}
