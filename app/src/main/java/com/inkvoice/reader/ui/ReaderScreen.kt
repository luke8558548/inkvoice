package com.inkvoice.reader.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AssistChip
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inkvoice.reader.model.ComicBeat
import com.inkvoice.reader.model.ViewMode
import com.inkvoice.reader.ui.theme.InkAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    state: InkVoiceUiState,
    viewModel: InkVoiceViewModel
) {
    val book = state.activeBook ?: return
    val chapter = state.activeChapter ?: return

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = { viewModel.closeBook() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Library")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = book.title,
                            style = MaterialTheme.typography.titleMedium,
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
                },
                actions = {
                    IconButton(onClick = { viewModel.setShowChapters(true) }) {
                        Icon(Icons.Default.List, contentDescription = "Chapters")
                    }
                    IconButton(onClick = { viewModel.setShowStoryBible(true) }) {
                        Icon(Icons.Default.People, contentDescription = "Story Bible")
                    }
                    IconButton(onClick = { viewModel.setShowSettings(true) }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            NarrationPlaybackBar(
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
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Mode Switcher Bar: Reader vs Comic Theater
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
                    SegmentedButton(
                        selected = state.viewMode == ViewMode.READER,
                        onClick = { viewModel.setViewMode(ViewMode.READER) },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        icon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    ) {
                        Text("Reader", fontWeight = FontWeight.SemiBold)
                    }
                    SegmentedButton(
                        selected = state.viewMode == ViewMode.THEATER,
                        onClick = { viewModel.setViewMode(ViewMode.THEATER) },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        icon = { Icon(Icons.Default.Movie, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    ) {
                        Text("Comic Theater", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (state.isDirectingChapter || state.isSynthesizingAudio) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = InkAmber
                )
            }

            // Status / Error Banner
            AnimatedVisibility(visible = state.errorMessage != null || state.statusMessage != null) {
                val isError = state.errorMessage != null
                Surface(
                    color = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.errorMessage ?: state.statusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.dismissBanner() }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Adaptive Content Area: Split-screen on Galaxy Tab (>= 720dp), single-column on Samsung Phone
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val isTabletSplit = maxWidth >= 720.dp

                when {
                    state.viewMode == ViewMode.THEATER -> {
                        ComicTheaterView(
                            state = state,
                            isWideScreen = isTabletSplit,
                            onSelectBeat = { viewModel.jumpToComicBeat(it) },
                            onGenerateArt = { viewModel.generateComicArt(it) },
                            onDirectChapter = { viewModel.directCurrentChapter(autoIllustrate = true) }
                        )
                    }
                    isTabletSplit -> {
                        // Galaxy Tab Split-Pane: Left = Ebook Reader, Right = Live Pinned Comic Stage
                        Row(modifier = Modifier.fillMaxSize()) {
                            EbookParagraphList(
                                state = state,
                                showInlineComics = false,
                                onSelectParagraph = { viewModel.selectParagraph(it, startPlayback = true) },
                                onGenerateArt = { viewModel.generateComicArt(it) },
                                onOpenTheater = { viewModel.setViewMode(ViewMode.THEATER) },
                                modifier = Modifier.weight(1.15f).fillMaxHeight()
                            )
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                            )
                            TabletComicSidePane(
                                state = state,
                                onSelectBeat = { viewModel.jumpToComicBeat(it) },
                                onGenerateArt = { viewModel.generateComicArt(it) },
                                onDirectChapter = { viewModel.directCurrentChapter(autoIllustrate = true) },
                                onOpenTheater = { viewModel.setViewMode(ViewMode.THEATER) },
                                modifier = Modifier.weight(0.85f).fillMaxHeight()
                            )
                        }
                    }
                    else -> {
                        // Samsung Phone: Reader with inline comic panels at key story moments
                        EbookParagraphList(
                            state = state,
                            showInlineComics = true,
                            onSelectParagraph = { viewModel.selectParagraph(it, startPlayback = true) },
                            onGenerateArt = { viewModel.generateComicArt(it) },
                            onOpenTheater = { viewModel.setViewMode(ViewMode.THEATER) },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }

    // Chapters Bottom Sheet
    if (state.showChaptersSheet) {
        ModalBottomSheet(onDismissRequest = { viewModel.setShowChapters(false) }) {
            Text(
                text = "Chapters",
                style = MaterialTheme.typography.titleLarge,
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
                            text = "${idx + 1}. ${ch.title}",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) InkAmber else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${ch.paragraphs.size} ¶",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    // Story Bible Bottom Sheet (Cross-chapter Character & Location Continuity)
    if (state.showStoryBibleSheet) {
        ModalBottomSheet(onDismissRequest = { viewModel.setShowStoryBible(false) }) {
            LazyColumn(
                contentPadding = PaddingValues(20.dp, 8.dp, 20.dp, 36.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text(
                        text = "Story Bible (Visual Continuity)",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Characters and locations are tracked across chapters so comic panels stay visually consistent.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (book.storyBible.characters.isEmpty() && book.storyBible.locations.isEmpty()) {
                    item {
                        Text(
                            text = "Tap “Direct Chapter” to extract characters, settings, and key comic moments from this book.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                }
                if (book.storyBible.characters.isNotEmpty()) {
                    item {
                        Text("Characters", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = InkAmber)
                    }
                    items(book.storyBible.characters) { c ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(c.name, fontWeight = FontWeight.Bold)
                                if (c.aliases.isNotEmpty()) {
                                    Text(
                                        "Aliases: ${c.aliases.joinToString()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = InkAmber
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(c.visualDescription, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                if (book.storyBible.locations.isNotEmpty()) {
                    item {
                        Text("Locations", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = InkAmber)
                    }
                    items(book.storyBible.locations) { loc ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(loc.name, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                Text(loc.visualDescription, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EbookParagraphList(
    state: InkVoiceUiState,
    showInlineComics: Boolean,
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
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
    ) {
        itemsIndexed(chapter.paragraphs) { idx, paragraph ->
            val isCurrent = idx == state.paragraphIndex
            val cue = state.direction?.paragraphStyles?.get(idx)

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isCurrent) InkAmber.copy(alpha = 0.14f) else Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectParagraph(idx) }
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    if (isCurrent && !cue.isNullOrBlank()) {
                        Text(
                            text = "🎙 $cue",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkAmber,
                            fontStyle = FontStyle.Italic,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                    Text(
                        text = paragraph,
                        fontSize = state.settings.fontSizeSp.sp,
                        lineHeight = (state.settings.fontSizeSp * 1.55f).sp,
                        color = if (isCurrent) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.86f),
                        fontWeight = if (isCurrent) FontWeight.Medium else FontWeight.Normal
                    )
                }
            }

            if (showInlineComics) {
                beatsByParagraph[idx]?.forEach { beat ->
                    Spacer(Modifier.height(6.dp))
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
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun TabletComicSidePane(
    state: InkVoiceUiState,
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
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Live Comic Stage",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
            AssistChip(
                onClick = onDirectChapter,
                label = { Text(if (beats.isEmpty()) "Direct Chapter" else "Refresh Scenes") },
                leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
        }

        if (activeBeat != null) {
            ComicPanelCard(
                beat = activeBeat,
                isGenerating = activeBeat.id in state.generatingBeatIds,
                isActive = true,
                onGenerateArt = { onGenerateArt(activeBeat) },
                onOpenTheater = onOpenTheater
            )

            Text(
                text = "Chapter Key Moments (${beats.size})",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(beats, key = { it.id }) { beat ->
                    val selected = beat.id == activeBeat.id
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) InkAmber.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectBeat(beat) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = beat.title,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) InkAmber else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = beat.caption,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "¶${beat.anchorParagraphIndex + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = InkAmber, modifier = Modifier.size(40.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("No comic scenes directed yet", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = onDirectChapter,
                        colors = ButtonDefaults.buttonColors(containerColor = InkAmber, contentColor = Color(0xFF1A1200))
                    ) {
                        Text("Find & Illustrate Key Scenes", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ComicTheaterView(
    state: InkVoiceUiState,
    isWideScreen: Boolean,
    onSelectBeat: (ComicBeat) -> Unit,
    onGenerateArt: (ComicBeat) -> Unit,
    onDirectChapter: () -> Unit
) {
    val beats = state.direction?.comicBeats.orEmpty()
    val activeBeat = state.activeComicBeat
    val currentText = state.activeChapter?.paragraphs?.getOrNull(state.paragraphIndex).orEmpty()

    if (activeBeat == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp)
            ) {
                Icon(Icons.Default.Movie, contentDescription = null, tint = InkAmber, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(12.dp))
                Text("Comic Theater Ready", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Let Gemini scan this chapter to build your Story Bible and illustrate its key dramatic moments.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onDirectChapter,
                    colors = ButtonDefaults.buttonColors(containerColor = InkAmber, contentColor = Color(0xFF1A1200))
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Direct & Illustrate Chapter", fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = if (isWideScreen) 64.dp else 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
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

        item {
            ComicPanelCard(
                beat = activeBeat,
                isGenerating = activeBeat.id in state.generatingBeatIds,
                isActive = true,
                onGenerateArt = { onGenerateArt(activeBeat) }
            )
        }

        // Live synced narration transcript card beneath the comic panel
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "NOW READING • ¶${state.paragraphIndex + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = InkAmber
                        )
                        state.direction?.paragraphStyles?.get(state.paragraphIndex)?.let { cue ->
                            Text(
                                text = cue,
                                style = MaterialTheme.typography.labelSmall,
                                fontStyle = FontStyle.Italic,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = currentText,
                        fontSize = (state.settings.fontSizeSp).sp,
                        lineHeight = (state.settings.fontSizeSp * 1.5f).sp
                    )
                }
            }
        }
    }
}

@Composable
private fun NarrationPlaybackBar(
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
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp
    ) {
        Column {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(3.dp),
                color = InkAmber
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Speed & Voice Pill
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.clickable { onCycleSpeed() }
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text(
                            text = "${"%.2f".format(state.settings.playbackSpeed).trimEnd('0').trimEnd('.')}x",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = InkAmber
                        )
                        Text(
                            text = if (state.settings.geminiApiKey.isNotBlank()) state.settings.activeVoice else "Device TTS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                // Core Transport Controls
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(onClick = onPrev) {
                        Icon(Icons.Default.SkipPrevious, contentDescription = "Previous paragraph")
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
                                    modifier = Modifier.size(24.dp)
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
                        Icon(Icons.Default.SkipNext, contentDescription = "Next paragraph")
                    }
                }

                // Direct & Illustrate Chapter Trigger
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.clickable(enabled = !state.isDirectingChapter) { onDirectChapter() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = "Illustrate Chapter",
                            tint = InkAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Comics",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
