package com.inkvoice.reader.data

import android.content.Context
import android.net.Uri
import com.inkvoice.reader.epub.EpubParser
import com.inkvoice.reader.model.Book
import com.inkvoice.reader.model.Chapter
import com.inkvoice.reader.model.ChapterDirection
import com.inkvoice.reader.model.CharacterProfile
import com.inkvoice.reader.model.ComicBeat
import com.inkvoice.reader.model.LocationProfile
import com.inkvoice.reader.model.StoryBible
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class BookRepository(private val context: Context) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val booksDir: File
        get() = File(context.filesDir, "books").apply { mkdirs() }

    private val libraryIndexFile: File
        get() = File(context.filesDir, "library.json")

    fun loadLibrary(): List<Book> {
        if (!libraryIndexFile.exists()) {
            val sample = createSampleBook()
            saveLibrary(listOf(sample))
            saveChapterDirection(sample.id, createSampleDirection())
            return listOf(sample)
        }
        return runCatching {
            json.decodeFromString<List<Book>>(libraryIndexFile.readText())
        }.getOrElse { emptyList() }
    }

    fun saveLibrary(books: List<Book>) {
        libraryIndexFile.writeText(json.encodeToString(books))
    }

    fun importBook(uri: Uri): Book {
        val imported = EpubParser.importDocument(context, uri, booksDir)
        addBook(imported)
        return imported
    }

    fun addBook(book: Book) {
        val current = loadLibrary().toMutableList()
        current.add(0, book)
        saveLibrary(current)
    }

    fun updateBook(updated: Book) {
        val current = loadLibrary().map { if (it.id == updated.id) updated else it }
        saveLibrary(current)
    }

    fun deleteBook(bookId: String) {
        val current = loadLibrary().filterNot { it.id == bookId }
        saveLibrary(current)
        File(booksDir, bookId).deleteRecursively()
    }

    fun getDirectionFile(bookId: String, chapterIndex: Int): File {
        val dir = File(booksDir, "$bookId/directions").apply { mkdirs() }
        return File(dir, "ch_${chapterIndex}.json")
    }

    fun loadChapterDirection(bookId: String, chapterIndex: Int): ChapterDirection? {
        val file = getDirectionFile(bookId, chapterIndex)
        if (!file.exists()) return null
        val loaded = runCatching {
            json.decodeFromString<ChapterDirection>(file.readText())
        }.getOrNull() ?: return null

        if (bookId == "sample-lighthouse" && chapterIndex == 0) {
            var changed = false
            val hydrated = loaded.comicBeats.mapIndexed { idx, beat ->
                val existing = beat.imagePath?.let { File(it) }?.takeIf { it.exists() && it.length() > 1024 }
                if (existing != null) {
                    beat
                } else {
                    val assetName = "sample-beat-${idx + 1}"
                    val extracted = extractBundledSampleArt(bookId, assetName, beat.id)
                    if (extracted != null) {
                        changed = true
                        beat.copy(imagePath = extracted.absolutePath)
                    } else beat
                }
            }
            if (changed) {
                val updated = loaded.copy(comicBeats = hydrated)
                saveChapterDirection(bookId, updated)
                return updated
            }
        }
        return loaded
    }

    private fun extractBundledSampleArt(bookId: String, assetBaseName: String, targetBeatId: String): File? {
        return runCatching {
            val assetPath = "sample_comics/$assetBaseName.jpg"
            val outFile = getComicImageFile(bookId, targetBeatId)
            context.assets.open(assetPath).use { input ->
                outFile.outputStream().use { output -> input.copyTo(output) }
            }
            outFile.takeIf { it.exists() && it.length() > 1024 }
        }.getOrNull()
    }

    fun saveChapterDirection(bookId: String, direction: ChapterDirection) {
        getDirectionFile(bookId, direction.chapterIndex).writeText(json.encodeToString(direction))
    }

    fun getComicImageFile(bookId: String, beatId: String): File {
        val dir = File(booksDir, "$bookId/comics").apply { mkdirs() }
        return File(dir, "$beatId.png")
    }

    fun getAudioCacheFile(bookId: String, chapterIndex: Int, paragraphIndex: Int, voiceKey: String): File {
        val safeVoice = voiceKey.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val dir = File(booksDir, "$bookId/audio/$safeVoice/ch_$chapterIndex").apply { mkdirs() }
        return File(dir, "p_$paragraphIndex.wav")
    }

    private fun createSampleBook(): Book {
        return Book(
            id = "sample-lighthouse",
            title = "The Lighthouse at Storm's Edge",
            author = "InkVoice Interactive Sample",
            isSample = true,
            storyBible = StoryBible(
                characters = listOf(
                    CharacterProfile(
                        name = "Mara Vance",
                        aliases = listOf("Mara", "the keeper"),
                        visualDescription = "Young woman in her late twenties with wind-whipped auburn hair, weathered yellow oilskin coat, holding a brass storm lantern",
                        voiceHint = "resolute, slightly breathless"
                    ),
                    CharacterProfile(
                        name = "Captain Orin",
                        aliases = listOf("Orin", "the captain"),
                        visualDescription = "Grizzled sea captain with a silver-streaked beard, navy wool peacoat, sharp storm-gray eyes",
                        voiceHint = "gravelly, urgent"
                    )
                ),
                locations = listOf(
                    LocationProfile(
                        name = "Blackrock Lighthouse",
                        visualDescription = "Jagged obsidian sea-stack topped by a towering stone lighthouse, hammered by towering midnight-blue waves and forks of lightning"
                    )
                ),
                visualTone = "Atmospheric maritime graphic novel with deep indigo storms and warm amber lantern glow"
            ),
            chapters = listOf(
                Chapter(
                    index = 0,
                    title = "Chapter 1: The Seventh Bell",
                    paragraphs = listOf(
                        "Rain hammered the lantern-room glass like a thousand impatient fists. Below the cliffs of Blackrock, the Tasman Sea boiled white in the lightning flashes.",
                        "Mara Vance pressed her palm against the cold brass housing of the Fresnel lens. The clockwork mechanism groaned, slowed, and then—with a sharp metallic snap—stopped dead.",
                        "\"Not tonight,\" Mara whispered, her breath fogging the glass. \"Not with the Meridian still two miles off the shoals.\"",
                        "Out in the dark, a low horn answered from the fog—three long blasts of distress. A silhouette of masts pitched violently against a wall of black water.",
                        "Mara grabbed her yellow oilskin coat and threw open the iron hatch. The wind roared down the spiral stairwell, snatching at her lantern flame as she raced toward the generator room.",
                        "At the foot of the stairs stood Captain Orin, seawater streaming from his peacoat, holding a cracked bronze compass whose needle spun wildly toward the lighthouse tower.",
                        "\"You have to cut the beacon, Mara!\" Orin shouted over the thunder. \"Whatever is out there in the fog isn't the Meridian—it's following your light straight to shore!\""
                    )
                )
            )
        )
    }

    private fun createSampleDirection(): ChapterDirection {
        return ChapterDirection(
            chapterIndex = 0,
            paragraphStyles = mapOf(
                0 to "atmospheric, tense storytelling with rolling cadence",
                1 to "building suspense, sharp pause on the metallic snap",
                2 to "hushed, urgent whisper filled with dread",
                3 to "deep, ominous narration echoing distant foghorns",
                4 to "fast-paced, energetic action delivery",
                5 to "dramatic reveal, lowered mysterious tone",
                6 to "urgent, shouted warning over a howling storm"
            ),
            comicBeats = listOf(
                ComicBeat(
                    id = "sample-beat-1",
                    chapterIndex = 0,
                    anchorParagraphIndex = 1,
                    title = "The Lens Fails",
                    caption = "THE CLOCKWORK GROANED... AND SNAPPED DEAD.",
                    dialogue = "Not tonight... not with the Meridian still out there!",
                    soundEffect = "KRA-KAAK!",
                    visualPrompt = "Dramatic graphic novel comic panel: Mara Vance (young woman with wind-whipped auburn hair in weathered yellow oilskin coat) inside a glass lighthouse lantern room at night, hand pressed against a giant stalled brass Fresnel lens, lightning illuminating storm waves outside.",
                    narrationMood = "tense suspense"
                ),
                ComicBeat(
                    id = "sample-beat-2",
                    chapterIndex = 0,
                    anchorParagraphIndex = 3,
                    title = "Ghost in the Fog",
                    caption = "THREE LONG BLASTS ANSWERED FROM THE DARK.",
                    dialogue = "",
                    soundEffect = "BWOOOOOOM...",
                    visualPrompt = "Wide cinematic comic book panel: A towering silhouette of a dark ship pitching against massive midnight-blue storm waves in thick fog, lit by a sudden fork of white lightning, ominous maritime graphic novel art.",
                    narrationMood = "ominous awe"
                ),
                ComicBeat(
                    id = "sample-beat-3",
                    chapterIndex = 0,
                    anchorParagraphIndex = 6,
                    title = "Cut the Beacon!",
                    caption = "THE COMPASS NEEDLE SPUN WILDLY TOWARD THE TOWER.",
                    dialogue = "Whatever is out there isn't the Meridian—it's following your light!",
                    soundEffect = "THOOM!",
                    visualPrompt = "Dynamic two-shot comic book panel at the foot of a stone spiral lighthouse staircase: Grizzled Captain Orin drenched in seawater holding a glowing spinning bronze compass, shouting urgently up at Mara Vance in her yellow oilskin coat holding a warm amber brass lantern.",
                    narrationMood = "climactic shock"
                )
            )
        )
    }
}
