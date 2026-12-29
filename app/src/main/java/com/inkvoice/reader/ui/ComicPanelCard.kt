package com.inkvoice.reader.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.inkvoice.reader.model.ComicBeat
import com.inkvoice.reader.ui.theme.ComicInk
import com.inkvoice.reader.ui.theme.ComicYellow
import com.inkvoice.reader.ui.theme.InkAmber
import com.inkvoice.reader.ui.theme.InkCoral
import java.io.File

@Composable
fun ComicPanelCard(
    beat: ComicBeat,
    isGenerating: Boolean,
    isActive: Boolean,
    onGenerateArt: () -> Unit,
    onOpenTheater: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val borderColor = if (isActive) InkAmber else ComicInk
    val borderWidth = if (isActive) 3.dp else 2.dp

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(borderWidth, borderColor, RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF171321),
        shadowElevation = if (isActive) 10.dp else 4.dp
    ) {
        Column {
            // Comic Panel Artwork Frame
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF1E1A30), Color(0xFF2D1E3E), Color(0xFF14111D))
                        )
                    )
                    .clickable(enabled = onOpenTheater != null) { onOpenTheater?.invoke() }
            ) {
                val imgFile = beat.imagePath?.let { File(it) }?.takeIf { it.exists() }
                if (imgFile != null) {
                    AsyncImage(
                        model = imgFile,
                        contentDescription = beat.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    // Stylized storyboard placeholder before Gemini image generation
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (isGenerating) {
                            CircularProgressIndicator(
                                color = InkAmber,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "Inking comic panel…",
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = InkAmber,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = beat.title.uppercase(),
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = beat.visualPrompt,
                                color = Color(0xFFD0CAE0),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = onGenerateArt,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = InkAmber,
                                    contentColor = ComicInk
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Illustrate Scene", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Classic Comic Narrator Caption Box (top-left)
                if (beat.caption.isNotBlank()) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                            .fillMaxWidth(0.78f),
                        color = ComicYellow.copy(alpha = 0.95f),
                        border = BorderStroke(1.5.dp, ComicInk),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = beat.caption.uppercase(),
                            color = ComicInk,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            letterSpacing = 0.5.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }

                // Dynamic Comic SFX Badge (top-right)
                if (beat.soundEffect.isNotBlank()) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .rotate(6f),
                        color = InkCoral,
                        border = BorderStroke(2.dp, ComicInk),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = beat.soundEffect.uppercase(),
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontStyle = FontStyle.Italic,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                // Speech Bubble Overlay (bottom-left)
                if (beat.dialogue.isNotBlank()) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp)
                            .fillMaxWidth(0.84f),
                        color = Color.White.copy(alpha = 0.96f),
                        border = BorderStroke(2.dp, ComicInk),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            text = "“${beat.dialogue}”",
                            color = ComicInk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }

                // Action buttons overlay (bottom-right)
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (imgFile != null && !isGenerating) {
                        IconButton(
                            onClick = onGenerateArt,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(ComicInk.copy(alpha = 0.72f))
                        ) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = "Regenerate comic art",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    if (onOpenTheater != null) {
                        IconButton(
                            onClick = onOpenTheater,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(ComicInk.copy(alpha = 0.72f))
                        ) {
                            Icon(
                                Icons.Default.Fullscreen,
                                contentDescription = "Open Comic Theater",
                                tint = InkAmber,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Panel footer bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF14111D))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = beat.title,
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (beat.narrationMood.isNotBlank()) {
                    Text(
                        text = beat.narrationMood,
                        color = InkAmber,
                        style = MaterialTheme.typography.labelSmall,
                        fontStyle = FontStyle.Italic
                    )
                }
            }
        }
    }
}
