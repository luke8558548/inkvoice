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
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.text.style.TextAlign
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
    val imgFile = beat.imagePath?.let { File(it) }?.takeIf { it.exists() }
    val borderColor = if (isActive) InkAmber else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(if (isActive) 2.5.dp else 1.5.dp, borderColor, RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF171321),
        shadowElevation = if (isActive) 8.dp else 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF1E1A30), Color(0xFF2B1D3B), Color(0xFF14111D))
                    )
                )
                .clickable {
                    if (imgFile != null && onOpenTheater != null) {
                        onOpenTheater()
                    } else if (!isGenerating) {
                        onGenerateArt()
                    }
                }
        ) {
            if (imgFile != null) {
                AsyncImage(
                    model = imgFile,
                    contentDescription = beat.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                // Clean, inviting illustrated-book placeholder (no raw AI prompts)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            color = InkAmber,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Drawing scene…",
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = InkAmber,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = beat.title,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Tap to illustrate this moment",
                            color = InkAmber.copy(alpha = 0.9f),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            // Classic Comic Narrator Caption Box (top-left)
            if (beat.caption.isNotBlank()) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .fillMaxWidth(0.76f),
                    color = ComicYellow.copy(alpha = 0.94f),
                    border = BorderStroke(1.5.dp, ComicInk),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = beat.caption.uppercase(),
                        color = ComicInk,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        letterSpacing = 0.4.sp,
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
                        .rotate(5f),
                    color = InkCoral,
                    border = BorderStroke(2.dp, ComicInk),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = beat.soundEffect.uppercase(),
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        fontSize = 11.sp,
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
                    color = Color.White.copy(alpha = 0.95f),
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

            // Subtle regenerate button only when art exists
            if (imgFile != null && !isGenerating) {
                IconButton(
                    onClick = onGenerateArt,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ComicInk.copy(alpha = 0.65f))
                ) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = "Redraw scene",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}
