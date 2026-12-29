package com.inkvoice.reader.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inkvoice.reader.model.ComicBeat
import com.inkvoice.reader.model.ViewMode
import com.inkvoice.reader.ui.theme.InkAmber

/**
 * Kindle-inspired distraction-free Reader & Comic Theater.
 * - Tap the page to show/hide top & bottom controls.
 * - Clean serif typography with generous reading margins.
 * - On Galaxy Tab (>= 720dp), displays a classic two-page book spread: text left, live comic right.
 * - On Samsung Phone, displays inline comic moments + one-tap full-screen Comic Theater.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    state: InkVoiceUiState,
    viewModel: InkVoiceViewModel
) {
    val book = state.activeBook ?: return
    val chapter = state.activeChapter ?: return
    var showControls by remember { mutableStateOf(true) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Main Distraction-Free Reading / Comic Surface
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            val isTabletSpread = maxWidth >= 720.dp

            when {
                state.viewMode == ViewMode.THEATER -> {
                    ComicTheaterView(
                        state = state,
                        isWideScreen = isTabletSpread,
                        onToggleControls = { showControls = !showControls },
                        onSelectBeat = { viewModel.jumpToComicBeat(it) },
                        onGenerateArt = { viewModel.generateComicArt(it) },
                        onDirectChapter = { viewModel.directCurrentChapter(autoIllustrate = true) }
                    )
                }
                isTabletSpread -> {
                    // Galaxy Tab: Two-page spread (Book Page on left, Illustrated Comic Page on right)
                    Row(modifier = Modifier.fillMaxSize()) {
                        KindlePageList(
                            state = state,
                            showInlineComics = false,
                            onTapPage = { showControls = !showControls },
                            onSelectParagraph = { viewModel.selectParagraph(it, startPlayback = state.isPlaying) },
                            onGenerateArt = { viewModel.generateComicArt(it) },
                            onOpenTheater = { viewModel.setViewMode(ViewMode.THEATER) },
                            modifier = Modifier.weight(1.1f).fillMaxHeight()
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        )
                        TabletIllustratedPage(
                            state = state,
                            onTapBackground = { showControls = !showControls },
                            onSelectBeat = { viewModel.jumpToComicBeat(it) },
                            onGenerateArt = { viewModel.generateComicArt(it) },
                            onDirectChapter = { viewModel.directCurrentChapter(autoIllustrate = true) },
                            onOpenTheater = { viewModel.setViewMode(ViewMode.THEATER) },
                            modifier = Modifier.weight(0.9f).fillMaxHeight()
                        )
                    }
                }
                else -> {
                    // Samsung Phone: Full-bleed Kindle reading page with inline comic illustrations
                    KindlePageList(
                        state = state,
                        showInlineComics = true,
                        onTapPage = { showControls = !showControls },
                        onSelectParagraph = { viewModel.selectParagraph(it, startPlayback = state.isPlaying) },
                        onGenerateArt = { viewModel.generateComicArt(it) },
                        onOpenTheater = { viewModel.setViewMode(ViewMode.THEATER) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // Subtle loading indicator at very top when AI is working
        if (state.isDirectingChapter || state.isSynthesizingAudio) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(3.dp)
                    .align(Alignment.TopCenter),
                color = InkAmber
            )
        }

        // Kindle-style Top Overlay Bar (fades in/out on page tap)
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                shadowElevation = 6.dp
            ) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { viewModel.closeBook() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Library")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = book.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = chapter.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        // One-tap Day (Sun) / Night (Moon) toggle
                        val isNight = state.settings.readerTheme == com.inkvoice.reader.model.ReaderTheme.DARK
                        IconButton(onClick = { viewModel.toggleDayNightMode() }) {
                            Icon(
                                imageVector = if (isNight) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = if (isNight) "Switch to Day Mode" else "Switch to Night Mode",
                                tint = InkAmber
                            )
                        }
                        // Comic Theater / Book Mode toggle
                        IconButton(
                            onClick = {
                                val nextMode = if (state.viewMode == ViewMode.READER) ViewMode.THEATER else ViewMode.READER
                                viewModel.setViewMode(nextMode)
                            }
                        ) {
                            Icon(
                                imageVector = if (state.viewMode == ViewMode.READER) Icons.Default.Movie else Icons.AutoMirrored.Filled.MenuBook,
                                contentDescription = if (state.viewMode == ViewMode.READER) "Comic Theater" else "Reader Mode",
                                tint = if (state.viewMode == ViewMode.THEATER) InkAmber else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        // Chapters list
                        IconButton(onClick = { viewModel.setShowChapters(true) }) {
                            Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Chapters")
                        }
                        // Kindle-style "Aa" Settings button
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .clickable { viewModel.setShowSettings(true) }
                        ) {
                            Text(
                                text = "Aa",
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Error / Status Banner tucked cleanly inside top bar
                    if (state.errorMessage != null || state.statusMessage != null) {
                        val isError = state.errorMessage != null
                        Surface(
                            color = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = state.errorMessage ?: state.statusMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { viewModel.dismissBanner() }, modifier = Modifier.size(26.dp)) {
                                    Icon(Icons.Default.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Mini Floating Play/Pause Pill when HUD is hidden (so you can pause with 1 thumb)
        AnimatedVisibility(
            visible = !showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(20.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = InkAmber.copy(alpha = 0.92f),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .size(48.dp)
                    .clickable { viewModel.togglePlayPause() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (state.isSynthesizingAudio) {
                        CircularProgressIndicator(
                            color = Color(0xFF1A1200),
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (state.isPlaying) "Pause" else "Play",
                            tint = Color(0xFF1A1200),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }

        // Kindle-style Bottom Narration Dock (fades in/out on page tap)
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            KindleNarrationDock(
                state = state,
                onTogglePlay = { viewModel.togglePlayPause() },
                onPrev = { viewModel.previousParagraph() },
                onNext = { viewModel.nextParagraph() },
                onDirectChapter = { viewModel.directCurrentChapter(autoIllustrate = true) },
                onCycleSpeed = {
                    val speeds = listOf(0.85f, 1.0f, 1.15f, 1.3f, 1.5f)
                    val idx = speeds.indexOfFirst { kotlin.math.abs(it - state.settings.playbackSpeed) < 0.05f }
                    val next = speeds[(idx + 1) % speeds.size]
                    viewModel.updateSettings(state.settings.copy(playbackSpeed = next))
                }
            )
        }
    }

    // Chapters Bottom Sheet
    if (state.showChaptersSheet) {
        ModalBottomSheet(onDismissRequest = { viewModel.setShowChapters(false) }) {
            Text(
                text = "Chapters",
                style = MaterialTheme.typography.titleLarge,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
            LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
                itemsIndexed(book.chapters) { idx, ch ->
                    val selected = idx == state.chapterIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.selectChapter(idx) }
                            .background(if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = ch.title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) InkAmber else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KindlePageList(
    state: InkVoiceUiState,
    showInlineComics: Boolean,
    onTapPage: () -> Unit,
    onSelectParagraph: (Int) -> Unit,
    onGenerateArt: (ComicBeat) -> Unit,
    onOpenTheater: () -> Unit,
    modifier: Modifier = Modifier
) {
    val chapter = state.activeChapter ?: return
    val beatsByParagraph = state.direction?.comicBeats.orEmpty().groupBy { it.anchorParagraphIndex }
    val listState = rememberLazyListState()

    LaunchedEffect(state.paragraphIndex, state.chapterIndex) {
        if (state.paragraphIndex in chapter.paragraphs.indices) {
            listState.animateScrollToItem(state.paragraphIndex)
        }
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 72.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.clickable(
            indication = null,
            interactionSource = remember { MutableInteractionSource() }
        ) { onTapPage() }
    ) {
        item {
            Text(
                text = chapter.title,
                style = MaterialTheme.typography.headlineSmall,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        itemsIndexed(chapter.paragraphs) { idx, paragraph ->
            val isCurrent = idx == state.paragraphIndex && (state.isPlaying || state.isSynthesizingAudio)

            Text(
                text = paragraph,
                fontFamily = FontFamily.Serif,
                fontSize = state.settings.fontSizeSp.sp,
                lineHeight = (state.settings.fontSizeSp * 1.62f).sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = if (isCurrent) 1f else 0.9f),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (isCurrent) InkAmber.copy(alpha = 0.16f) else Color.Transparent,
                        RoundedCornerShape(8.dp)
                    )
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) {
                        if (idx != state.paragraphIndex) {
                            onSelectParagraph(idx)
                        } else {
                            onTapPage()
                        }
                    }
                    .padding(horizontal = if (isCurrent) 8.dp else 0.dp, vertical = if (isCurrent) 6.dp else 0.dp)
            )

            if (showInlineComics) {
                beatsByParagraph[idx]?.forEach { beat ->
                    Spacer(Modifier.height(4.dp))
                    ComicPanelCard(
                        beat = beat,
                        isGenerating = beat.id in state.generatingBeatIds,
                        isActive = state.activeComicBeat?.id == beat.id,
                        onGenerateArt = { onGenerateArt(beat) },
                        onOpenTheater = onOpenTheater
                    )
                }
            }
        }

        item { Spacer(Modifier.height(80.dp)) }
    }
}

@Composable
private fun TabletIllustratedPage(
    state: InkVoiceUiState,
    onTapBackground: () -> Unit,
    onSelectBeat: (ComicBeat) -> Unit,
    onGenerateArt: (ComicBeat) -> Unit,
    onDirectChapter: () -> Unit,
    onOpenTheater: () -> Unit,
    modifier: Modifier = Modifier
) {
    val beats = state.direction?.comicBeats.orEmpty()
    val activeBeat = state.activeComicBeat

    Column(
        modifier = modifier
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onTapBackground() }
            .padding(horizontal = 24.dp, vertical = 72.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (activeBeat != null) {
            ComicPanelCard(
                beat = activeBeat,
                isGenerating = activeBeat.id in state.generatingBeatIds,
                isActive = true,
                onGenerateArt = { onGenerateArt(activeBeat) },
                onOpenTheater = onOpenTheater
            )
            if (beats.size > 1) {
                Spacer(Modifier.height(14.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(beats, key = { it.id }) { beat ->
                        FilterChip(
                            selected = beat.id == activeBeat.id,
                            onClick = { onSelectBeat(beat) },
                            label = { Text(beat.title) }
                        )
                    }
                }
            }
        } else {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = InkAmber, modifier = Modifier.size(36.dp))
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Illustrate this chapter's key moments",
                style = MaterialTheme.typography.titleMedium,
                fontFamily = FontFamily.Serif
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onDirectChapter,
                colors = ButtonDefaults.buttonColors(containerColor = InkAmber, contentColor = Color(0xFF1A1200))
            ) {
                Text("Create Comic Scenes", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ComicTheaterView(
    state: InkVoiceUiState,
    isWideScreen: Boolean,
    onToggleControls: () -> Unit,
    onSelectBeat: (ComicBeat) -> Unit,
    onGenerateArt: (ComicBeat) -> Unit,
    onDirectChapter: () -> Unit
) {
    val beats = state.direction?.comicBeats.orEmpty()
    val activeBeat = state.activeComicBeat
    val currentText = state.activeChapter?.paragraphs?.getOrNull(state.paragraphIndex).orEmpty()

    if (activeBeat == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { onToggleControls() },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(28.dp)) {
                Icon(Icons.Default.Movie, contentDescription = null, tint = InkAmber, modifier = Modifier.size(44.dp))
                Spacer(Modifier.height(12.dp))
                Text("Comic Theater", style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onDirectChapter,
                    colors = ButtonDefaults.buttonColors(containerColor = InkAmber, contentColor = Color(0xFF1A1200))
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Illustrate Key Scenes", fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(
            horizontal = if (isWideScreen) 72.dp else 18.dp,
            vertical = 76.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onToggleControls() }
    ) {
        if (beats.size > 1) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(beats, key = { it.id }) { beat ->
                        FilterChip(
                            selected = beat.id == activeBeat.id,
                            onClick = { onSelectBeat(beat) },
                            label = { Text(beat.title) }
                        )
                    }
                }
            }
        }

        item {
            ComicPanelCard(
                beat = activeBeat,
                isGenerating = activeBeat.id in state.generatingBeatIds,
                isActive = true,
                onGenerateArt = { onGenerateArt(activeBeat) }
            )
        }

        item {
            Text(
                text = currentText,
                fontFamily = FontFamily.Serif,
                fontSize = state.settings.fontSizeSp.sp,
                lineHeight = (state.settings.fontSizeSp * 1.55f).sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.92f),
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

@Composable
private fun KindleNarrationDock(
    state: InkVoiceUiState,
    onTogglePlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onDirectChapter: () -> Unit,
    onCycleSpeed: () -> Unit
) {
    val totalParas = state.activeChapter?.paragraphs?.size?.coerceAtLeast(1) ?: 1
    val progress = ((state.paragraphIndex + 1).toFloat() / totalParas.toFloat()).coerceIn(0f, 1f)

    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shadowElevation = 8.dp
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(2.5.dp),
                color = InkAmber,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Speed Pill
                Text(
                    text = "${"%.2f".format(state.settings.playbackSpeed).trimEnd('0').trimEnd('.')}x",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clickable { onCycleSpeed() }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )

                // Clean Play/Pause + Skip Controls
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IconButton(onClick = onPrev) {
                        Icon(Icons.Default.SkipPrevious, contentDescription = "Previous")
                    }
                    Surface(
                        shape = CircleShape,
                        color = InkAmber,
                        modifier = Modifier
                            .size(50.dp)
                            .clickable { onTogglePlay() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (state.isSynthesizingAudio) {
                                CircularProgressIndicator(
                                    color = Color(0xFF1A1200),
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                                    tint = Color(0xFF1A1200),
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                    IconButton(onClick = onNext) {
                        Icon(Icons.Default.SkipNext, contentDescription = "Next")
                    }
                }

                // One-tap Illustrate Scenes button
                IconButton(
                    onClick = onDirectChapter,
                    enabled = !state.isDirectingChapter
                ) {
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = "Illustrate Chapter",
                        tint = InkAmber
                    )
                }
            }
        }
    }
}
