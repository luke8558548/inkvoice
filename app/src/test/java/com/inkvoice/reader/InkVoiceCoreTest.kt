package com.inkvoice.reader

import com.inkvoice.reader.ai.GeminiApiClient
import com.inkvoice.reader.data.FreeCatalogClient
import com.inkvoice.reader.model.ComicDensity
import com.inkvoice.reader.model.StoryBible
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class InkVoiceCoreTest {

    @Test
    fun testFreeCatalogSearchAndEpubDownloadAndOfflineDirectorAndFreeComicArt() = runBlocking {
        val catalog = FreeCatalogClient()
        val gemini = GeminiApiClient()

        // 1. Live search Project Gutenberg OPDS catalog (70,000+ free books)
        val popular = catalog.fetchPopular()
        assertTrue("Expected popular books from Gutenberg OPDS", popular.size >= 5)

        val searchResults = catalog.search("sherlock")
        assertTrue("Expected Sherlock search results", searchResults.isNotEmpty())
        val target = searchResults.first()
        println("Found catalog book: ${target.title} by ${target.author} (id=${target.gutenbergId})")

        // 2. Download & parse real EPUB into chapters and paragraphs
        val tempDir = Files.createTempDirectory("inkvoice_test").toFile()
        try {
            val book = catalog.downloadAndImport(target, tempDir)
            println("Parsed EPUB: '${book.title}' by '${book.author}', chapters=${book.chapters.size}")
            assertTrue("Expected at least 1 chapter", book.chapters.isNotEmpty())
            val firstReadableChapter = book.chapters.firstOrNull { it.paragraphs.size >= 3 }
                ?: book.chapters.first()
            assertTrue("Expected paragraphs in chapter", firstReadableChapter.paragraphs.isNotEmpty())

            // 3. Offline key-scene detector (works with zero API key)
            val directed = gemini.directChapterOffline(
                bookTitle = book.title,
                chapter = firstReadableChapter,
                existingBible = StoryBible(),
                density = ComicDensity.KEY_MOMENTS
            )
            assertTrue("Expected comic beats from chapter", directed.direction.comicBeats.isNotEmpty())
            val firstBeat = directed.direction.comicBeats.first()
            println("Directed beat: ${firstBeat.title} -> ${firstBeat.caption}")

            // 4. Free zero-membership comic art generation
            val outImg = File(tempDir, "panel.png")
            val generated = gemini.generateComicPanel(
                apiKey = "",
                beat = firstBeat,
                artStyle = "Graphic novel illustration, bold ink linework",
                visualTone = "Atmospheric Victorian mystery",
                outputFile = outImg
            )
            println("Generated comic panel: ${generated.absolutePath} (${generated.length()} bytes)")
            assertTrue("Expected generated comic image > 5KB", generated.exists() && generated.length() > 5_000)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
