package com.inkvoice.reader.data

import com.inkvoice.reader.epub.EpubParser
import com.inkvoice.reader.model.Book
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.StringReader
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit

data class CatalogBook(
    val gutenbergId: String,
    val title: String,
    val author: String,
    val coverUrl: String,
    val epubUrl: String
)

/**
 * Connects to Project Gutenberg's official OPDS catalog (70,000+ free public-domain ebooks).
 * Zero login, zero API key, direct EPUB3 downloads.
 */
class FreeCatalogClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun fetchPopular(): List<CatalogBook> = withContext(Dispatchers.IO) {
        val curated = listOf(
            catalogEntry("1661", "The Adventures of Sherlock Holmes", "Arthur Conan Doyle"),
            catalogEntry("345", "Dracula", "Bram Stoker"),
            catalogEntry("84", "Frankenstein", "Mary Shelley"),
            catalogEntry("64317", "The Great Gatsby", "F. Scott Fitzgerald"),
            catalogEntry("36", "The War of the Worlds", "H. G. Wells"),
            catalogEntry("164", "Twenty Thousand Leagues Under the Sea", "Jules Verne"),
            catalogEntry("1184", "The Count of Monte Cristo", "Alexandre Dumas"),
            catalogEntry("120", "Treasure Island", "Robert Louis Stevenson"),
            catalogEntry("11", "Alice's Adventures in Wonderland", "Lewis Carroll"),
            catalogEntry("62", "A Princess of Mars", "Edgar Rice Burroughs"),
            catalogEntry("1257", "The Three Musketeers", "Alexandre Dumas"),
            catalogEntry("35", "The Time Machine", "H. G. Wells"),
            catalogEntry("1727", "The Odyssey", "Homer"),
            catalogEntry("16", "Peter Pan", "J. M. Barrie")
        )
        val livePopular = runCatching {
            fetchFeed("https://www.gutenberg.org/ebooks/search.opds/?sort_order=downloads")
        }.getOrDefault(emptyList())
        val seen = curated.map { it.gutenbergId }.toSet()
        curated + livePopular.filterNot { it.gutenbergId in seen }
    }

    private fun catalogEntry(id: String, title: String, author: String) = CatalogBook(
        gutenbergId = id,
        title = title,
        author = author,
        coverUrl = "https://www.gutenberg.org/cache/epub/$id/pg$id.cover.medium.jpg",
        epubUrl = "https://www.gutenberg.org/ebooks/$id.epub3.images"
    )

    suspend fun search(query: String): List<CatalogBook> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext fetchPopular()
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        fetchFeed("https://www.gutenberg.org/ebooks/search.opds/?query=$encoded")
    }

    private fun fetchFeed(url: String): List<CatalogBook> {
        val req = Request.Builder()
            .url(url)
            .addHeader("User-Agent", "InkVoice-Android/1.3")
            .get()
            .build()

        val xml = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Catalog unavailable (HTTP ${resp.code})")
            resp.body?.string().orEmpty()
        }
        return parseOpdsFeed(xml)
    }

    internal fun parseOpdsFeed(xml: String): List<CatalogBook> {
        val results = mutableListOf<CatalogBook>()
        val parser = XmlPullParserFactory.newInstance().newPullParser().apply {
            setInput(StringReader(xml))
        }

        var inEntry = false
        var entryId = ""
        var title = ""
        var author = ""

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name.lowercase()) {
                        "entry" -> {
                            inEntry = true
                            entryId = ""
                            title = ""
                            author = ""
                        }
                        "id" -> if (inEntry) entryId = parser.nextText().trim()
                        "title" -> if (inEntry) title = parser.nextText().trim()
                        "content" -> if (inEntry && author.isBlank()) author = parser.nextText().trim()
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name.equals("entry", ignoreCase = true) && inEntry) {
                        inEntry = false
                        val idMatch = Regex("/ebooks/(\\d+)\\.opds").find(entryId)
                        val gid = idMatch?.groupValues?.get(1)
                        if (!gid.isNullOrBlank() && title.isNotBlank()) {
                            results.add(
                                CatalogBook(
                                    gutenbergId = gid,
                                    title = title,
                                    author = author.ifBlank { "Classic Author" },
                                    coverUrl = "https://www.gutenberg.org/cache/epub/$gid/pg$gid.cover.medium.jpg",
                                    epubUrl = "https://www.gutenberg.org/ebooks/$gid.epub3.images"
                                )
                            )
                        }
                    }
                }
            }
            event = parser.next()
        }
        return results
    }

    suspend fun downloadAndImport(catalogBook: CatalogBook, booksDir: File): Book = withContext(Dispatchers.IO) {
        val bookId = "pg-${catalogBook.gutenbergId}-${UUID.randomUUID().toString().take(6)}"
        val bookDir = File(booksDir, bookId).apply { mkdirs() }
        val epubFile = File(bookDir, "source.epub")

        val req = Request.Builder()
            .url(catalogBook.epubUrl)
            .addHeader("User-Agent", "InkVoice-Android/1.3")
            .get()
            .build()

        client.newCall(req).execute().use { resp ->
            val bytes = resp.body?.bytes()
            if (!resp.isSuccessful || bytes == null || bytes.size < 2048) {
                error("Could not download EPUB (HTTP ${resp.code})")
            }
            epubFile.writeBytes(bytes)
        }

        val parsed = EpubParser.parseEpubFile(bookId, catalogBook.title, epubFile, bookDir)

        // If the EPUB didn't bundle a cover image, download the Gutenberg cover thumbnail
        val finalCover = if (parsed.coverPath == null) {
            runCatching {
                val cReq = Request.Builder().url(catalogBook.coverUrl).get().build()
                client.newCall(cReq).execute().use { cResp ->
                    val cBytes = cResp.body?.bytes()
                    if (cResp.isSuccessful && cBytes != null && cBytes.size > 512) {
                        val cFile = File(bookDir, "cover.jpg")
                        cFile.writeBytes(cBytes)
                        cFile.absolutePath
                    } else null
                }
            }.getOrNull()
        } else parsed.coverPath

        parsed.copy(
            title = parsed.title.ifBlank { catalogBook.title },
            author = if (parsed.author == "Unknown Author") catalogBook.author else parsed.author,
            coverPath = finalCover
        )
    }
}
