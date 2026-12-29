package com.inkvoice.reader.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inkvoice.reader.model.ReaderSettings
import com.inkvoice.reader.model.ReaderTheme
import com.inkvoice.reader.model.VoicePresets
import com.inkvoice.reader.ui.theme.InkAmber

/**
 * Kindle-style "Aa" appearance, voice, and comic settings sheet.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    settings: ReaderSettings,
    onDismiss: () -> Unit,
    onSave: (ReaderSettings) -> Unit
) {
    var draft by remember(settings) { mutableStateOf(settings) }

    ModalBottomSheet(onDismissRequest = {
        onSave(draft)
        onDismiss()
    }) {
        LazyColumn(
            contentPadding = PaddingValues(20.dp, 4.dp, 20.dp, 36.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Section 1: Kindle-style Page Theme (Sun / Sepia / Moon) & Font Size
            item {
                Text(
                    text = "Page & Font",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Day (Sun), Sepia (Warm), Night (Moon) theme buttons
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ThemeIconButton(
                            icon = Icons.Default.LightMode,
                            label = "Day",
                            bgColor = Color(0xFFFDFBF7),
                            iconTint = Color(0xFFF97316),
                            selected = draft.readerTheme == ReaderTheme.LIGHT,
                            onClick = { draft = draft.copy(readerTheme = ReaderTheme.LIGHT) }
                        )
                        ThemeIconButton(
                            icon = Icons.Default.WbTwilight,
                            label = "Warm",
                            bgColor = Color(0xFFFAF2E1),
                            iconTint = Color(0xFFD97706),
                            selected = draft.readerTheme == ReaderTheme.SEPIA,
                            onClick = { draft = draft.copy(readerTheme = ReaderTheme.SEPIA) }
                        )
                        ThemeIconButton(
                            icon = Icons.Default.DarkMode,
                            label = "Night",
                            bgColor = Color(0xFF161929),
                            iconTint = Color(0xFFFBBF24),
                            selected = draft.readerTheme == ReaderTheme.DARK,
                            onClick = { draft = draft.copy(readerTheme = ReaderTheme.DARK) }
                        )
                    }

                    // Simple Kindle A- / A+ font size buttons
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clickable {
                                draft = draft.copy(fontSizeSp = (draft.fontSizeSp - 2f).coerceAtLeast(14f))
                            }
                        ) {
                            Text(
                                text = "A-",
                                fontFamily = FontFamily.Serif,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clickable {
                                draft = draft.copy(fontSizeSp = (draft.fontSizeSp + 2f).coerceAtMost(28f))
                            }
                        ) {
                            Text(
                                text = "A+",
                                fontFamily = FontFamily.Serif,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            item { HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)) }

            // Section 2: Narrator Voice
            item {
                Text(
                    text = "Narrator Voice",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VoicePresets.all.forEach { voice ->
                        FilterChip(
                            selected = draft.voiceName == voice.id && draft.customVoiceId.isBlank(),
                            onClick = { draft = draft.copy(voiceName = voice.id, customVoiceId = "") },
                            label = { Text(voice.label) }
                        )
                    }
                }
            }

            // Section 3: Comic Style
            item {
                Text(
                    text = "Comic Style",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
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

            item { HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)) }

            // Section 4: Optional Gemini API Key
            item {
                Text(
                    text = "Optional: Expressive AI Voices",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = draft.geminiApiKey,
                    onValueChange = { draft = draft.copy(geminiApiKey = it) },
                    label = { Text("Gemini API Key (Optional)") },
                    placeholder = { Text("AIza...") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Comic illustrations work free for everyone! Add a Gemini key only if you want studio-grade AI narrator voices.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            item {
                Button(
                    onClick = {
                        onSave(draft)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ThemeIconButton(
    icon: ImageVector,
    label: String,
    bgColor: Color,
    iconTint: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            shape = CircleShape,
            color = bgColor,
            border = BorderStroke(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) InkAmber else Color.Gray.copy(alpha = 0.45f)
            ),
            modifier = Modifier
                .size(44.dp)
                .clickable(onClick = onClick)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) InkAmber else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
