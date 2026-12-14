package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.JeeFocusScreen
import com.example.ui.screens.MemoryAndOcrScreen
import com.example.ui.screens.OrbConsoleScreen
import com.example.ui.screens.SystemAndResearchScreen
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.ChanakyaTheme
import com.example.ui.theme.ObsidianSurface

enum class ChanakyaDestination(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    ORB("Orb", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_orb"),
    JEE("JEE Focus", Icons.Filled.School, Icons.Outlined.School, "nav_jee"),
    MEMORY("Memory", Icons.Filled.Psychology, Icons.Outlined.Psychology, "nav_memory"),
    SYSTEM("System", Icons.Filled.Tune, Icons.Outlined.Tune, "nav_system")
}

@Composable
fun ChanakyaApp(
    viewModel: ChanakyaViewModel = viewModel()
) {
    val context = LocalContext.current
    var currentTab by rememberSaveable { mutableStateOf(ChanakyaDestination.ORB) }

    // Return to Orb console cleanly when back pressed on secondary screens
    BackHandler(enabled = currentTab != ChanakyaDestination.ORB) {
        currentTab = ChanakyaDestination.ORB
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val micOk = results[Manifest.permission.RECORD_AUDIO] == true
        viewModel.onMicrophonePermissionUpdated(micOk)
    }

    LaunchedEffect(Unit) {
        val micGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.onMicrophonePermissionUpdated(micGranted)

        val missing = mutableListOf<String>()
        if (!micGranted) missing.add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            missing.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val orbPhase by viewModel.orbPhase.collectAsStateWithLifecycle()
    val vad by viewModel.vadTelemetry.collectAsStateWithLifecycle()
    val turns by viewModel.conversationTurns.collectAsStateWithLifecycle()
    val partial by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val cloudNotice by viewModel.cloudNotice.collectAsStateWithLifecycle()
    val continuousSec by viewModel.continuousSecondsRemaining.collectAsStateWithLifecycle()
    val pendingConfirm by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val hardware by viewModel.hardwareSnapshot.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val routines by viewModel.routines.collectAsStateWithLifecycle()
    val lastOcr by viewModel.lastOcrResult.collectAsStateWithLifecycle()
    val studySessions by viewModel.studySessions.collectAsStateWithLifecycle()
    val distractionEvents by viewModel.distractionEvents.collectAsStateWithLifecycle()
    val screenCtx by viewModel.accessibilityContext.collectAsStateWithLifecycle()
    val focusSubject by viewModel.focusSubject.collectAsStateWithLifecycle()
    val focusDuration by viewModel.focusTotalMinutes.collectAsStateWithLifecycle()
    val focusRemaining by viewModel.focusRemainingSeconds.collectAsStateWithLifecycle()
    val isFocusRunning by viewModel.isFocusRunning.collectAsStateWithLifecycle()
    val voiceLabel by viewModel.voiceModelLabel.collectAsStateWithLifecycle()
    val benchmarkSummary by viewModel.benchmarkSummary.collectAsStateWithLifecycle()

    ChanakyaTheme(preset = settings.themePreset) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = AmoledBlack,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(containerColor = ObsidianSurface) {
                            ChanakyaDestination.entries.forEach { dest ->
                                val selected = currentTab == dest
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = dest },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag(dest.tag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(containerColor = ObsidianSurface) {
                            ChanakyaDestination.entries.forEach { dest ->
                                val selected = currentTab == dest
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = dest },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag(dest.tag)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(modifier = Modifier.fillMaxSize().widthIn(max = 900.dp)) {
                            when (currentTab) {
                                ChanakyaDestination.ORB -> OrbConsoleScreen(
                                    orbPhase = orbPhase,
                                    rmsAmplitude = vad.rmsAmplitude,
                                    settings = settings,
                                    hardware = hardware,
                                    turns = turns,
                                    partialTranscript = partial,
                                    statusMessage = statusMsg,
                                    cloudNotice = cloudNotice,
                                    continuousSecondsRemaining = continuousSec,
                                    pendingConfirmation = pendingConfirm,
                                    onOrbClick = {
                                        val micOk = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (!micOk) {
                                            permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                                        } else {
                                            viewModel.toggleListening()
                                        }
                                    },
                                    onStopClick = viewModel::stopSpeakingOrCancel,
                                    onSubmitCommand = viewModel::submitCommandText,
                                    onConfirmPlan = viewModel::confirmPendingPlan,
                                    onDismissPlan = viewModel::dismissPendingPlan
                                )

                                ChanakyaDestination.JEE -> JeeFocusScreen(
                                    settings = settings,
                                    selectedSubject = focusSubject,
                                    selectedMinutes = focusDuration,
                                    remainingSeconds = focusRemaining,
                                    isRunning = isFocusRunning,
                                    dailySummary = viewModel.computeDailyJeeSummary(studySessions),
                                    distractionEvents = distractionEvents,
                                    lastShieldNotice = screenCtx.lastShieldNotice,
                                    onSelectSubject = viewModel::selectFocusSubject,
                                    onSelectDuration = viewModel::selectFocusDuration,
                                    onStartFocus = { viewModel.startJeeFocusSession() },
                                    onStopFocus = { viewModel.stopJeeFocusSession(completed = false) },
                                    onToggleReelsShield = viewModel::toggleReelsShield,
                                    onToggleAdultFilter = viewModel::toggleAdultFilter,
                                    onToggleKrishnaOverlay = viewModel::toggleKrishnaOverlay
                                )

                                ChanakyaDestination.MEMORY -> MemoryAndOcrScreen(
                                    memories = memories,
                                    searchResults = searchResults,
                                    routines = routines,
                                    lastOcrResult = lastOcr,
                                    onSearchQuery = viewModel::searchMemories,
                                    onSaveMemory = viewModel::saveManualMemory,
                                    onDeleteMemory = viewModel::deleteMemory,
                                    onRunOcrImage = viewModel::runOfflineOcrOnImage,
                                    onRunRoutine = viewModel::runRoutine,
                                    onCreateRoutine = viewModel::createRoutine
                                )

                                ChanakyaDestination.SYSTEM -> SystemAndResearchScreen(
                                    hardware = hardware,
                                    settings = settings,
                                    voiceModelLabel = voiceLabel,
                                    benchmarkSummary = benchmarkSummary,
                                    onRefreshHardware = viewModel::refreshHardwareSnapshot,
                                    onRunBenchmark = viewModel::runInAppNluBenchmark,
                                    onStageTermuxGoal = viewModel::previewAndStageTermuxGoal,
                                    onOpenTermux = viewModel::openTermuxDirectly,
                                    onOpenAccessibilitySettings = viewModel::openAccessibilitySettings,
                                    onOpenUsageAccessSettings = viewModel::openUsageAccessSettings,
                                    onToggleVoiceService = viewModel::toggleVoiceService,
                                    onSelectGreeting = viewModel::updateGreeting,
                                    onSelectTheme = viewModel::updateThemePreset,
                                    onSelectSpeechLang = viewModel::setSpeechLanguageMode,
                                    onToggleCloudEscalation = viewModel::toggleCloudEscalation
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
