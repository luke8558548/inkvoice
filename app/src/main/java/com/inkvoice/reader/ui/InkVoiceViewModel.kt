package com.inkvoice.reader.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.inkvoice.reader.ai.GeminiApiClient
import com.inkvoice.reader.audio.NarrationController
import com.inkvoice.reader.data.BookRepository
import com.inkvoice.reader.data.CatalogBook
import com.inkvoice.reader.data.FreeCatalogClient
import com.inkvoice.reader.data.SettingsStore
import com.inkvoice.reader.model.Book
import com.inkvoice.reader.model.Chapter
import com.inkvoice.reader.model.ChapterDirection
import com.inkvoice.reader.model.ComicBeat
import com.inkvoice.reader.model.ReaderSettings
import com.inkvoice.reader.model.ReaderTheme
import com.inkvoice.reader.model.ViewMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class FolderBookItem(
    val uriString: String,
    val name: String,
    val sizeBytes: Long
)

data class InkVoiceUiState(
    val library: List<Book> = emptyList(),
    val activeBook: Book? = null,
    val chapterIndex: Int = 0,
    val paragraphIndex: Int = 0,
    val viewMode: ViewMode = ViewMode.READER,
    val direction: ChapterDirection? = null,
    val settings: ReaderSettings = ReaderSettings(),
    val isPlaying: Boolean = false,
    val isSynthesizingAudio: Boolean = false,
    val isDirectingChapter: Boolean = false,
    val generatingBeatIds: Set<String> = emptySet(),
    val isImporting: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val showSettings: Boolean = false,
    val showChaptersSheet: Boolean = false,
    val showStoryBibleSheet: Boolean = false,
    val catalogBooks: List<CatalogBook> = emptyList(),
    val catalogQuery: String = "",
    val isLoadingCatalog: Boolean = false,
    val downloadingCatalogId: String? = null,
    val catalogError: String? = null,
    val linkedFolderBooks: List<FolderBookItem> = emptyList(),
    val isScanningFolder: Boolean = false
) {
    val activeChapter: Chapter?
        get() = activeBook?.chapters?.getOrNull(chapterIndex)

    val activeComicBeat: ComicBeat?
        get() {
            val beats = direction?.comicBeats.orEmpty()
            if (beats.isEmpty()) return null
            return beats.lastOrNull { it.anchorParagraphIndex <= paragraphIndex } ?: beats.first()
        }
}

class InkVoiceViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = BookRepository(application)
    private val settingsStore = SettingsStore(application)
    private val gemini = GeminiApiClient()
    private val catalog = FreeCatalogClient()

    private val _uiState = MutableStateFlow(
        InkVoiceUiState(
            library = repo.loadLibrary(),
            settings = settingsStore.load()
        )
    )
    val uiState: StateFlow<InkVoiceUiState> = _uiState.asStateFlow()

    private var playJob: Job? = null
    private var prefetchJob: Job? = null
    private var artPreloadJob: Job? = null

    private val narrationController = NarrationController(
        context = application,
        onParagraphFinished = {
            viewModelScope.launch { advanceToNextParagraphAndPlay() }
        },
        onIsPlayingChanged = { playing ->
            _uiState.update { it.copy(isPlaying = playing) }
        },
        onError = { msg ->
            _uiState.update { it.copy(errorMessage = msg, isPlaying = false, isSynthesizingAudio = false) }
        }
    )

    fun importDocument(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true, errorMessage = null) }
            runCatching {
                withContext(Dispatchers.IO) { repo.importBook(uri) }
            }.onSuccess { imported ->
                _uiState.update {
                    it.copy(
                        library = repo.loadLibrary(),
                        isImporting = false,
                        statusMessage = "Imported \"${imported.title}\" (${imported.chapters.size} chapters)"
                    )
                }
                openBook(imported)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isImporting = false,
                        errorMessage = "Import failed: ${err.message}"
                    )
                }
            }
        }
    }

    fun deleteBook(bookId: String) {
        if (_uiState.value.activeBook?.id == bookId) {
            closeBook()
        }
        repo.deleteBook(bookId)
        _uiState.update { it.copy(library = repo.loadLibrary()) }
    }

    fun openBook(book: Book) {
        narrationController.stopAll()
        artPreloadJob?.cancel()
        val chIdx = book.lastChapterIndex.coerceIn(0, (book.chapters.size - 1).coerceAtLeast(0))
        val pIdx = book.lastParagraphIndex.coerceAtLeast(0)
        val cachedDirection = repo.loadChapterDirection(book.id, chIdx)

        _uiState.update {
            it.copy(
                activeBook = book,
                chapterIndex = chIdx,
                paragraphIndex = pIdx,
                direction = cachedDirection,
                isPlaying = false,
                errorMessage = null
            )
        }

        if (cachedDirection == null && _uiState.value.settings.autoGenerateComics) {
            directCurrentChapter(autoIllustrate = true)
        } else if (cachedDirection != null && _uiState.value.settings.autoGenerateComics) {
            preloadMissingComicArt(cachedDirection.comicBeats)
        }
    }

    fun closeBook() {
        playJob?.cancel()
        prefetchJob?.cancel()
        artPreloadJob?.cancel()
        narrationController.stopAll()
        persistProgress()
        _uiState.update {
            it.copy(
                activeBook = null,
                direction = null,
                isPlaying = false,
                isSynthesizingAudio = false,
                library = repo.loadLibrary()
            )
        }
    }

    fun selectChapter(index: Int) {
        val book = _uiState.value.activeBook ?: return
        if (index !in book.chapters.indices) return
        playJob?.cancel()
        prefetchJob?.cancel()
        artPreloadJob?.cancel()
        narrationController.stopAll()

        val cachedDirection = repo.loadChapterDirection(book.id, index)
        _uiState.update {
            it.copy(
                chapterIndex = index,
                paragraphIndex = 0,
                direction = cachedDirection,
                showChaptersSheet = false,
                isPlaying = false
            )
        }
        persistProgress()

        if (cachedDirection == null && _uiState.value.settings.autoGenerateComics) {
            directCurrentChapter(autoIllustrate = true)
        } else if (cachedDirection != null && _uiState.value.settings.autoGenerateComics) {
            preloadMissingComicArt(cachedDirection.comicBeats)
        }
    }

    fun selectParagraph(index: Int, startPlayback: Boolean = false) {
        val chapter = _uiState.value.activeChapter ?: return
        val clamped = index.coerceIn(0, (chapter.paragraphs.size - 1).coerceAtLeast(0))
        _uiState.update { it.copy(paragraphIndex = clamped) }
        persistProgress()
        if (startPlayback || _uiState.value.isPlaying) {
            playParagraph(clamped)
        }
    }

    fun setViewMode(mode: ViewMode) {
        _uiState.update { it.copy(viewMode = mode) }
    }

    fun togglePlayPause() {
        val state = _uiState.value
        if (state.isPlaying) {
            playJob?.cancel()
            narrationController.pause()
        } else {
            playParagraph(state.paragraphIndex)
        }
    }

    fun previousParagraph() {
        val prev = (_uiState.value.paragraphIndex - 1).coerceAtLeast(0)
        selectParagraph(prev, startPlayback = _uiState.value.isPlaying)
    }

    fun nextParagraph() {
        val chapter = _uiState.value.activeChapter ?: return
        val next = (_uiState.value.paragraphIndex + 1).coerceAtMost((chapter.paragraphs.size - 1).coerceAtLeast(0))
        selectParagraph(next, startPlayback = _uiState.value.isPlaying)
    }

    fun jumpToComicBeat(beat: ComicBeat) {
        selectParagraph(beat.anchorParagraphIndex, startPlayback = _uiState.value.isPlaying)
    }

    private fun playParagraph(paragraphIdx: Int) {
        val state = _uiState.value
        val book = state.activeBook ?: return
        val chapter = state.activeChapter ?: return
        val text = chapter.paragraphs.getOrNull(paragraphIdx) ?: return

        playJob?.cancel()
        playJob = viewModelScope.launch {
            try {
                _uiState.update { it.copy(paragraphIndex = paragraphIdx, errorMessage = null) }
                persistProgress()

                val settings = _uiState.value.settings
                if (settings.geminiApiKey.isBlank()) {
                    _uiState.update {
                        it.copy(
                            isSynthesizingAudio = false,
                            statusMessage = "Using device voice (add Gemini API key in Settings for expressive AI narration & comics)"
                        )
                    }
                    narrationController.speakWithSystemTts(text, settings.playbackSpeed)
                    return@launch
                }

                val voice = settings.activeVoice
                val cacheFile = repo.getAudioCacheFile(book.id, chapter.index, paragraphIdx, voice)
                val styleCue = buildStyleDirection(settings.narrationStyle, _uiState.value.direction?.paragraphStyles?.get(paragraphIdx))

                if (!cacheFile.exists() || cacheFile.length() == 0L) {
                    _uiState.update { it.copy(isSynthesizingAudio = true) }
                    val result = runCatching {
                        gemini.synthesizeSpeech(
                            apiKey = settings.geminiApiKey,
                            text = text,
                            voice = voice,
                            styleDirection = styleCue,
                            outputFile = cacheFile
                        )
                    }
                    _uiState.update { it.copy(isSynthesizingAudio = false) }
                    if (result.isFailure) {
                        _uiState.update {
                            it.copy(errorMessage = "TTS error: ${result.exceptionOrNull()?.message}")
                        }
                        return@launch
                    }
                }

                val artworkPath = _uiState.value.activeComicBeat?.imagePath ?: book.coverPath
                narrationController.playAudioFile(
                    audioFile = cacheFile,
                    bookTitle = book.title,
                    chapterTitle = chapter.title,
                    author = book.author,
                    artworkPath = artworkPath,
                    speed = settings.playbackSpeed
                )

                // Look-ahead prefetch next 2 paragraphs so transitions stay smooth
                prefetchUpcomingParagraphs(book, chapter, paragraphIdx + 1)
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        isSynthesizingAudio = false,
                        isPlaying = false,
                        errorMessage = "Playback failed: ${t.message ?: t.javaClass.simpleName}"
                    )
                }
            }
        }
    }

    private fun prefetchUpcomingParagraphs(book: Book, chapter: Chapter, startIdx: Int) {
        val settings = _uiState.value.settings
        if (settings.geminiApiKey.isBlank()) return
        prefetchJob?.cancel()
        prefetchJob = viewModelScope.launch(Dispatchers.IO) {
            val voice = settings.activeVoice
            for (idx in startIdx..(startIdx + 1)) {
                val text = chapter.paragraphs.getOrNull(idx) ?: break
                val cacheFile = repo.getAudioCacheFile(book.id, chapter.index, idx, voice)
                if (!cacheFile.exists() || cacheFile.length() == 0L) {
                    val cue = buildStyleDirection(
                        settings.narrationStyle,
                        _uiState.value.direction?.paragraphStyles?.get(idx)
                    )
                    runCatching {
                        gemini.synthesizeSpeech(
                            apiKey = settings.geminiApiKey,
                            text = text,
                            voice = voice,
                            styleDirection = cue,
                            outputFile = cacheFile
                        )
                    }
                }
            }
        }
    }

    private fun advanceToNextParagraphAndPlay() {
        val state = _uiState.value
        val book = state.activeBook ?: return
        val chapter = state.activeChapter ?: return
        val nextIdx = state.paragraphIndex + 1
        if (nextIdx < chapter.paragraphs.size) {
            playParagraph(nextIdx)
        } else if (state.chapterIndex + 1 < book.chapters.size) {
            selectChapter(state.chapterIndex + 1)
            playParagraph(0)
        } else {
            _uiState.update { it.copy(isPlaying = false, statusMessage = "Finished book!") }
        }
    }

    fun directCurrentChapter(autoIllustrate: Boolean = true) {
        val state = _uiState.value
        val book = state.activeBook ?: return
        val chapter = state.activeChapter ?: return
        val settings = state.settings

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isDirectingChapter = true,
                    errorMessage = null,
                    statusMessage = "Finding key comic moments…"
                )
            }
            val directedResult = if (settings.geminiApiKey.isNotBlank()) {
                runCatching {
                    gemini.directChapter(
                        apiKey = settings.geminiApiKey,
                        bookTitle = book.title,
                        chapter = chapter,
                        existingBible = book.storyBible,
                        density = settings.comicDensity
                    )
                }.recoverCatching {
                    gemini.directChapterOffline(book.title, chapter, book.storyBible, settings.comicDensity)
                }
            } else {
                runCatching {
                    gemini.directChapterOffline(book.title, chapter, book.storyBible, settings.comicDensity)
                }
            }

            directedResult.onSuccess { directed ->
                val updatedBook = book.copy(storyBible = directed.updatedBible)
                repo.updateBook(updatedBook)
                repo.saveChapterDirection(updatedBook.id, directed.direction)

                _uiState.update {
                    it.copy(
                        activeBook = updatedBook,
                        library = repo.loadLibrary(),
                        direction = directed.direction,
                        isDirectingChapter = false,
                        statusMessage = "Found ${directed.direction.comicBeats.size} comic moments!"
                    )
                }

                if (autoIllustrate) {
                    preloadMissingComicArt(directed.direction.comicBeats)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isDirectingChapter = false,
                        errorMessage = "Could not prepare scenes: ${err.message}"
                    )
                }
            }
        }
    }

    private fun preloadMissingComicArt(beats: List<ComicBeat>) {
        val missing = beats.filter { beat ->
            val file = beat.imagePath?.let { java.io.File(it) }
            file == null || !file.exists() || file.length() < 1024
        }
        if (missing.isEmpty()) return

        artPreloadJob?.cancel()
        artPreloadJob = viewModelScope.launch {
            for (beat in missing) {
                generateComicArtSync(beat)
            }
        }
    }

    fun generateComicArt(beat: ComicBeat) {
        viewModelScope.launch {
            generateComicArtSync(beat)
        }
    }

    private suspend fun generateComicArtSync(beat: ComicBeat) {
        val state = _uiState.value
        val book = state.activeBook ?: return
        val settings = state.settings
        if (beat.id in state.generatingBeatIds) return

        _uiState.update { it.copy(generatingBeatIds = it.generatingBeatIds + beat.id, errorMessage = null) }
        val outFile = repo.getComicImageFile(book.id, beat.id)
        runCatching {
            gemini.generateComicPanel(
                apiKey = settings.geminiApiKey,
                beat = beat,
                artStyle = settings.artStyle,
                visualTone = book.storyBible.visualTone,
                outputFile = outFile
            )
        }.onSuccess { file ->
            val currentDir = _uiState.value.direction ?: return@onSuccess
            val updatedBeats = currentDir.comicBeats.map {
                if (it.id == beat.id) it.copy(imagePath = file.absolutePath) else it
            }
            val updatedDir = currentDir.copy(comicBeats = updatedBeats)
            repo.saveChapterDirection(book.id, updatedDir)
            _uiState.update {
                it.copy(
                    direction = updatedDir,
                    generatingBeatIds = it.generatingBeatIds - beat.id
                )
            }
        }.onFailure { err ->
            _uiState.update {
                it.copy(
                    generatingBeatIds = it.generatingBeatIds - beat.id,
                    errorMessage = "Illustration failed: ${err.message}"
                )
            }
        }
    }

    fun updateSettings(newSettings: ReaderSettings) {
        settingsStore.save(newSettings)
        narrationController.setSpeed(newSettings.playbackSpeed)
        _uiState.update { it.copy(settings = newSettings) }
    }

    fun toggleDayNightMode() {
        val current = _uiState.value.settings
        val nextTheme = if (current.readerTheme == ReaderTheme.DARK) ReaderTheme.LIGHT else ReaderTheme.DARK
        updateSettings(current.copy(readerTheme = nextTheme))
    }

    fun loadFreeCatalog(query: String = "") {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    catalogQuery = query,
                    isLoadingCatalog = true,
                    catalogError = null
                )
            }
            runCatching {
                if (query.isBlank()) catalog.fetchPopular() else catalog.search(query)
            }.onSuccess { list ->
                _uiState.update {
                    it.copy(
                        catalogBooks = list,
                        isLoadingCatalog = false
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingCatalog = false,
                        catalogError = "Couldn't load free books: ${err.message}"
                    )
                }
            }
        }
    }

    fun downloadCatalogBook(book: CatalogBook) {
        if (_uiState.value.downloadingCatalogId != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(downloadingCatalogId = book.gutenbergId, catalogError = null) }
            runCatching {
                val downloaded = catalog.downloadAndImport(book, repo.booksDir)
                withContext(Dispatchers.IO) { repo.addBook(downloaded) }
                downloaded
            }.onSuccess { imported ->
                _uiState.update {
                    it.copy(
                        library = repo.loadLibrary(),
                        downloadingCatalogId = null,
                        statusMessage = "Downloaded \"${imported.title}\""
                    )
                }
                openBook(imported)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        downloadingCatalogId = null,
                        catalogError = "Download failed: ${err.message}"
                    )
                }
            }
        }
    }

    fun linkFolder(treeUri: Uri) {
        val app = getApplication<Application>()
        runCatching {
            app.contentResolver.takePersistableUriPermission(
                treeUri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val updated = _uiState.value.settings.copy(linkedFolderUri = treeUri.toString())
        updateSettings(updated)
        refreshLinkedFolder()
    }

    fun refreshLinkedFolder() {
        val uriStr = _uiState.value.settings.linkedFolderUri
        if (uriStr.isBlank()) {
            _uiState.update { it.copy(linkedFolderBooks = emptyList(), isScanningFolder = false) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningFolder = true) }
            val found = withContext(Dispatchers.IO) {
                runCatching {
                    val app = getApplication<Application>()
                    val treeUri = Uri.parse(uriStr)
                    val docId = android.provider.DocumentsContract.getTreeDocumentId(treeUri)
                    val childrenUri = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
                    val projection = arrayOf(
                        android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        android.provider.DocumentsContract.Document.COLUMN_SIZE
                    )
                    val list = mutableListOf<FolderBookItem>()
                    app.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                        while (cursor.moveToNext()) {
                            val childId = cursor.getString(0) ?: continue
                            val name = cursor.getString(1) ?: continue
                            val size = cursor.getLong(2)
                            val lower = name.lowercase()
                            if (lower.endsWith(".epub") || lower.endsWith(".pdf") || lower.endsWith(".txt")) {
                                val docUri = android.provider.DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                                list.add(FolderBookItem(docUri.toString(), name, size))
                            }
                        }
                    }
                    list.sortedBy { it.name.lowercase() }
                }.getOrDefault(emptyList())
            }
            _uiState.update { it.copy(linkedFolderBooks = found, isScanningFolder = false) }
        }
    }

    fun setShowSettings(show: Boolean) = _uiState.update { it.copy(showSettings = show) }
    fun setShowChapters(show: Boolean) = _uiState.update { it.copy(showChaptersSheet = show) }
    fun setShowStoryBible(show: Boolean) = _uiState.update { it.copy(showStoryBibleSheet = show) }
    fun dismissBanner() = _uiState.update { it.copy(errorMessage = null, statusMessage = null) }

    private fun buildStyleDirection(baseStyle: String, paragraphCue: String?): String {
        return if (paragraphCue.isNullOrBlank()) {
            baseStyle
        } else {
            "$baseStyle. For this moment, deliver with: $paragraphCue"
        }
    }

    private fun persistProgress() {
        val state = _uiState.value
        val book = state.activeBook ?: return
        val updated = book.copy(
            lastChapterIndex = state.chapterIndex,
            lastParagraphIndex = state.paragraphIndex
        )
        repo.updateBook(updated)
        _uiState.update { it.copy(activeBook = updated) }
    }

    override fun onCleared() {
        playJob?.cancel()
        prefetchJob?.cancel()
        narrationController.release()
        super.onCleared()
    }
}
