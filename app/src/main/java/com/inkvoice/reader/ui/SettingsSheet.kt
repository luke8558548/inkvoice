package com.inkvoice.reader.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.inkvoice.reader.model.ComicDensity
import com.inkvoice.reader.model.ReaderSettings
import com.inkvoice.reader.model.ReaderTheme
import com.inkvoice.reader.model.VoicePresets
import com.inkvoice.reader.ui.theme.InkAmber

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    settings: ReaderSettings,
    onDismiss: () -> Unit,
    onSave: (ReaderSettings) -> Unit
) {
    var draft by remember(settings) { mutableStateOf(settings) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(
            contentPadding = PaddingValues(20.dp, 4.dp, 20.dp, 40.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = "InkVoice Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            // Gemini API Key
            item {
                Text("Gemini API Key", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = InkAmber)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = draft.geminiApiKey,
                    onValueChange = { draft = draft.copy(geminiApiKey = it) },
                    label = { Text("Google AI Studio API Key") },
                    placeholder = { Text("AIza...") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Powers expressive narration (gemini-3.8-flash-tts), Story Bible (gemini-helium), and comic art (gemini-nano-banana-2.1). Stored locally on your device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            // Narrator Voice
            item {
                Text("Narrator Voice", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = InkAmber)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VoicePresets.all.forEach { voice ->
                        FilterChip(
                            selected = draft.voiceName == voice.id && draft.customVoiceId.isBlank(),
                            onClick = { draft = draft.copy(voiceName = voice.id, customVoiceId = "") },
                            label = { Text("${voice.label} · ${voice.vibe}") }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = draft.customVoiceId,
                    onValueChange = { draft = draft.copy(customVoiceId = it) },
                    label = { Text("Optional Custom Voice Design / Cloned ID (voice_...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Expressive Narration Style
            item {
                Text("Narration Expression Style", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = InkAmber)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VoicePresets.narrationStyles.forEach { (label, prompt) ->
                        FilterChip(
                            selected = draft.narrationStyle == prompt,
                            onClick = { draft = draft.copy(narrationStyle = prompt) },
                            label = { Text(label) }
                        )
                    }
                }
            }

            // Comic Art Style
            item {
                Text("Comic Art Style", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = InkAmber)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VoicePresets.artStyles.forEach { (label, prompt) ->
                        FilterChip(
                            selected = draft.artStyle == prompt,
                            onClick = { draft = draft.copy(artStyle = prompt) },
                            label = { Text(label) }
                        )
                    }
                }
            }

            // Comic Density
            item {
                Text("Comic Scene Frequency", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = InkAmber)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ComicDensity.entries.forEach { density ->
                        FilterChip(
                            selected = draft.comicDensity == density,
                            onClick = { draft = draft.copy(comicDensity = density) },
                            label = { Text(density.label) }
                        )
                    }
                }
            }

            // Theme & Typography
            item {
                Text("Reading Theme & Font Size", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = InkAmber)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ReaderTheme.entries.forEach { theme ->
                        FilterChip(
                            selected = draft.readerTheme == theme,
                            onClick = { draft = draft.copy(readerTheme = theme) },
                            label = { Text(theme.name.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Text size: ${draft.fontSizeSp.toInt()}sp", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = draft.fontSizeSp,
                    onValueChange = { draft = draft.copy(fontSizeSp = it) },
                    valueRange = 14f..26f
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-direct new chapters", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Automatically detect key comic moments when opening a chapter.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = draft.autoGenerateComics,
                        onCheckedChange = { draft = draft.copy(autoGenerateComics = it) }
                    )
                }
            }

            item {
                Button(
                    onClick = {
                        onSave(draft)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text("Save Settings", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
