package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.DecryptedMemory
import com.example.data.RoutineEntity
import com.example.operator.OcrScanResult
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

@Composable
fun MemoryAndOcrScreen(
    memories: List<DecryptedMemory>,
    searchResults: List<DecryptedMemory>,
    routines: List<RoutineEntity>,
    lastOcrResult: OcrScanResult?,
    onSearchQuery: (String) -> Unit,
    onSaveMemory: (title: String, content: String, category: String, isSensitive: Boolean) -> Unit,
    onDeleteMemory: (Long) -> Unit,
    onRunOcrImage: (Uri) -> Unit,
    onRunRoutine: (RoutineEntity) -> Unit,
    onCreateRoutine: (name: String, trigger: String, steps: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var newTitle by remember { mutableStateOf("") }
    var newContent by remember { mutableStateOf("") }
    var isSensitive by remember { mutableStateOf(false) }

    var routineName by remember { mutableStateOf("") }
    var routineTrigger by remember { mutableStateOf("") }

    // Google Play-compliant zero-permission Photo Picker
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> uri?.let(onRunOcrImage) }
    )

    val displayedMemories = if (searchQuery.isNotBlank()) searchResults else memories

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("memory_lazy_list"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Memory Vault & Offline OCR",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            Text(
                text = "Local Room FTS4 + Keystore AES-256-GCM + ML Kit Latin/Devanagari",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }

        // Semantic FTS Search
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        onSearchQuery(it)
                    },
                    placeholder = { Text("Search Hinglish/Hindi/English notes...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).testTag("memory_search_field")
                )
            }
        }

        // Bundled Offline ML Kit OCR Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateCardElevated),
                border = BorderStroke(1.dp, CyanTelemetry.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.DocumentScanner, contentDescription = "Offline OCR", tint = CyanTelemetry)
                        Spacer(Modifier.width(8.dp))
                        Text("Offline Document & Notes OCR", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Scan handwritten/printed JEE notes or screenshots in English & Hindi completely offline via Photo Picker.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCobalt),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ocr_pick_image_button")
                    ) {
                        Icon(Icons.Default.DocumentScanner, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Pick Image & Extract Text")
                    }
                    if (lastOcrResult != null && lastOcrResult.extractedText.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Extracted (${lastOcrResult.latinChars} Latin / ${lastOcrResult.devanagariChars} Devanagari chars):",
                            style = MaterialTheme.typography.labelSmall,
                            color = VerifiedEmerald
                        )
                        Text(
                            text = lastOcrResult.extractedText.take(260),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        // Add Long-Term Memory
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateCard),
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Save Long-Term Memory", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("Title (e.g., Electrostatics Formula)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("memory_title_input")
                    )
                    OutlinedTextField(
                        value = newContent,
                        onValueChange = { newContent = it },
                        label = { Text("Fact or Note") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("memory_content_input")
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = isSensitive,
                            onCheckedChange = { isSensitive = it },
                            modifier = Modifier.testTag("memory_encrypt_checkbox")
                        )
                        Icon(Icons.Default.Lock, contentDescription = "Encrypt", tint = RoyalViolet, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Encrypt with Android Keystore AES-256", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    Button(
                        onClick = {
                            onSaveMemory(newTitle, newContent, "FACT", isSensitive)
                            newTitle = ""
                            newContent = ""
                            isSensitive = false
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_memory_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Save Locally")
                    }
                }
            }
        }

        // Stored Memories List
        item {
            Text(
                text = "Stored Knowledge (${displayedMemories.size})",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
        }
        if (displayedMemories.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateCard),
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No matching memories yet. Say \"Chanakya yaad rakhna...\" or scan notes with Offline OCR.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(displayedMemories, key = { it.id }) { mem ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateCard),
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(mem.category, style = MaterialTheme.typography.labelSmall, color = CyanTelemetry)
                                if (mem.isSensitive) {
                                    Spacer(Modifier.width(6.dp))
                                    Icon(Icons.Default.Lock, contentDescription = "Encrypted", tint = RoyalViolet, modifier = Modifier.size(14.dp))
                                }
                            }
                            Text(mem.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Spacer(Modifier.height(2.dp))
                            Text(mem.content, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                        IconButton(onClick = { onDeleteMemory(mem.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Memory", tint = AlertRose)
                        }
                    }
                }
            }
        }

        // Routines Section
        item {
            Spacer(Modifier.height(4.dp))
            Text("Approved Voice Routines", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        items(routines, key = { it.id }) { routine ->
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateCardElevated),
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = RoyalViolet)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(routine.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("\"${routine.triggerPhrase}\" • ${routine.stepsSummary}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    OutlinedButton(
                        onClick = { onRunRoutine(routine) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Run Routine")
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateCard),
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Create Custom Routine", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    OutlinedTextField(
                        value = routineName,
                        onValueChange = { routineName = it },
                        label = { Text("Routine Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = routineTrigger,
                        onValueChange = { routineTrigger = it },
                        label = { Text("Voice Trigger (e.g., Revision mode lagao)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onCreateRoutine(routineName, routineTrigger, "User-approved custom workflow")
                            routineName = ""
                            routineTrigger = ""
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("Save Routine")
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("Raw mic recordings are never written to storage.", style = MaterialTheme.typography.labelSmall, color = TextMuted)
        }
    }
}
