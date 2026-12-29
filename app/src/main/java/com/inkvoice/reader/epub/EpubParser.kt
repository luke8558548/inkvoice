package com.inkvoice.reader.epub

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.inkvoice.reader.model.Book
import com.inkvoice.reader.model.Chapter
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.InputStream
import java.util.UUID
import java.util.zip.ZipFile

/**
 * Lightweight, dependency-free EPUB & TXT parser tailored for mobile reading and narration.
 * Extracts metadata, cover art, spine order, and clean paragraph arrays per chapter.
 */
object EpubParser {

    fun importDocument(context: Context, uri: Uri, booksDir: File): Book {
        val displayName = resolveDisplayName(context, uri)
        val bookId = UUID.randomUUID().toString()
        val bookDir = File(booksDir, bookId).apply { mkdirs() }

        val lower = displayName.lowercase()
        return if (lower.endsWith(".txt")) {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Could not read text file")
            parsePlainText(bookId, displayName.substringBeforeLast('.'), text)
        } else {
            val epubFile = File(bookDir, "source.epub")
            context.contentResolver.openInputStream(uri)?.use { input ->
                epubFile.outputStream().use { output -> input.copyTo(output) }
            } ?: error("Could not open EPUB file")
            parseEpubFile(bookId, displayName.substringBeforeLast('.'), epubFile, bookDir)
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIdx >= 0 && cursor.moveToFirst()) {
                return cursor.getString(nameIdx) ?: "Imported Book"
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Imported Book"
    }

    private fun parsePlainText(bookId: String, fallbackTitle: String, raw: String): Book {
        val normalized = raw.replace("\r\n", "\n").replace("\r", "\n")
        val allParagraphs = normalized
            .split(Regex("\n\\s*\n+"))
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .filter { it.length >= 2 }

        val chunkSize = 35
        val chapters = if (allParagraphs.isEmpty()) {
            listOf(Chapter(0, "Chapter 1", listOf("Empty document.")))
        } else {
            allParagraphs.chunked(chunkSize).mapIndexed { idx, paras ->
                Chapter(index = idx, title = "Part ${idx + 1}", paragraphs = paras)
            }
        }
        return Book(
            id = bookId,
            title = fallbackTitle.ifBlank { "Untitled Text" },
            author = "Imported Document",
            chapters = chapters
        )
    }

    internal fun parseEpubFile(bookId: String, fallbackTitle: String, epubFile: File, bookDir: File): Book {
        ZipFile(epubFile).use { zip ->
            val opfPath = findOpfPath(zip) ?: error("Invalid EPUB: missing container.xml / OPF")
            val opfDir = opfPath.substringBeforeLast('/', "")
            val opfEntry = zip.getEntry(opfPath) ?: error("Invalid EPUB: OPF not found at $opfPath")
            val opfData = zip.getInputStream(opfEntry).use { parseOpf(it) }

            // Extract cover image if present
            val coverPath = opfData.coverHref?.let { href ->
                val fullHref = resolveRelativePath(opfDir, href)
                zip.getEntry(fullHref)?.let { entry ->
                    val ext = fullHref.substringAfterLast('.', "jpg")
                    val outFile = File(bookDir, "cover.$ext")
                    zip.getInputStream(entry).use { inp ->
                        outFile.outputStream().use { out -> inp.copyTo(out) }
                    }
                    outFile.absolutePath
                }
            }

            val chapters = mutableListOf<Chapter>()
            opfData.spineIdRefs.forEach { idRef ->
                val href = opfData.manifest[idRef] ?: return@forEach
                val cleanHref = href.substringBefore('#')
                val fullPath = resolveRelativePath(opfDir, cleanHref)
                val entry = zip.getEntry(fullPath) ?: return@forEach
                val html = zip.getInputStream(entry).bufferedReader().use { it.readText() }
                val (heading, paragraphs) = extractReadableParagraphs(html)
                if (paragraphs.isNotEmpty()) {
                    val chapterTitle = heading?.takeIf { it.isNotBlank() }
                        ?: "Chapter ${chapters.size + 1}"
                    chapters.add(
                        Chapter(
                            index = chapters.size,
                            title = chapterTitle,
                            paragraphs = paragraphs
                        )
                    )
                }
            }

            if (chapters.isEmpty()) {
                chapters.add(Chapter(0, "Chapter 1", listOf("No readable text chapters were found in this EPUB.")))
            }

            return Book(
                id = bookId,
                title = opfData.title.ifBlank { fallbackTitle },
                author = opfData.author.ifBlank { "Unknown Author" },
                coverPath = coverPath,
                chapters = chapters
            )
        }
    }

    private fun findOpfPath(zip: ZipFile): String? {
        val container = zip.getEntry("META-INF/container.xml") ?: return null
        zip.getInputStream(container).use { stream ->
            val parser = XmlPullParserFactory.newInstance().newPullParser()
            parser.setInput(stream, "UTF-8")
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name.equals("rootfile", ignoreCase = true)) {
                    val path = parser.getAttributeValue(null, "full-path")
                    if (!path.isNullOrBlank()) return path
                }
                event = parser.next()
            }
        }
        return null
    }

    private data class OpfData(
        val title: String,
        val author: String,
        val coverHref: String?,
        val manifest: Map<String, String>,
        val spineIdRefs: List<String>
    )

    private fun parseOpf(stream: InputStream): OpfData {
        val parser = XmlPullParserFactory.newInstance().newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
            setInput(stream, "UTF-8")
        }

        var title = ""
        var author = ""
        var coverMetaId: String? = null
        var coverHref: String? = null
        val manifest = mutableMapOf<String, String>()
        val spine = mutableListOf<String>()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                val localName = parser.name.lowercase()
                when (localName) {
                    "title" -> if (title.isBlank()) title = parser.nextText().trim()
                    "creator" -> if (author.isBlank()) author = parser.nextText().trim()
                    "meta" -> {
                        val nameAttr = parser.getAttributeValue(null, "name")
                        if (nameAttr.equals("cover", ignoreCase = true)) {
                            coverMetaId = parser.getAttributeValue(null, "content")
                        }
                    }
                    "item" -> {
                        val id = parser.getAttributeValue(null, "id")
                        val href = parser.getAttributeValue(null, "href")
                        val props = parser.getAttributeValue(null, "properties") ?: ""
                        if (!id.isNullOrBlank() && !href.isNullOrBlank()) {
                            manifest[id] = href
                            if (props.contains("cover-image", ignoreCase = true)) {
                                coverHref = href
                            }
                        }
                    }
                    "itemref" -> {
                        val idRef = parser.getAttributeValue(null, "idref")
                        val linear = parser.getAttributeValue(null, "linear")
                        if (!idRef.isNullOrBlank() && linear != "no") {
                            spine.add(idRef)
                        }
                    }
                }
            }
            event = parser.next()
        }

        if (coverHref == null && coverMetaId != null) {
            coverHref = manifest[coverMetaId]
        }

        return OpfData(
            title = title,
            author = author,
            coverHref = coverHref,
            manifest = manifest,
            spineIdRefs = spine
        )
    }

    private fun resolveRelativePath(baseDir: String, href: String): String {
        val decoded = java.net.URLDecoder.decode(href, "UTF-8")
        if (baseDir.isBlank()) return decoded.trimStart('/')
        val combined = "$baseDir/$decoded"
        val parts = mutableListOf<String>()
        combined.split('/').forEach { seg ->
            when {
                seg.isEmpty() || seg == "." -> Unit
                seg == ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.lastIndex)
                else -> parts.add(seg)
            }
        }
        return parts.joinToString("/")
    }

    private fun extractReadableParagraphs(xhtml: String): Pair<String?, List<String>> {
        val body = Regex("<body[^>]*>([\\s\\S]*?)</body>", RegexOption.IGNORE_CASE)
            .find(xhtml)?.groupValues?.get(1) ?: xhtml

        val cleaned = body
            .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")

        val headingMatch = Regex("<h[1-3][^>]*>([\\s\\S]*?)</h[1-3]>", RegexOption.IGNORE_CASE)
            .find(cleaned)?.groupValues?.get(1)
        val heading = headingMatch?.let { stripTagsAndEntities(it) }?.take(80)

        val blockRegex = Regex("<(p|blockquote|li|div|h[1-4])[^>]*>([\\s\\S]*?)</\\1>", RegexOption.IGNORE_CASE)
        val paragraphs = mutableListOf<String>()
        val matches = blockRegex.findAll(cleaned).toList()

        if (matches.isNotEmpty()) {
            for (m in matches) {
                val inner = m.groupValues[2]
                // Skip container divs that wrap <p> elements
                if (m.groupValues[1].equals("div", ignoreCase = true) &&
                    inner.contains("<p", ignoreCase = true)
                ) continue
                val text = stripTagsAndEntities(inner)
                if (text.length >= 2 && text != heading) {
                    paragraphs.add(text)
                }
            }
        } else {
            val fallback = stripTagsAndEntities(cleaned)
            if (fallback.isNotBlank()) {
                paragraphs.addAll(fallback.split(Regex("\n+")).map { it.trim() }.filter { it.isNotEmpty() })
            }
        }

        // Merge tiny fragments and split overly long paragraphs for smoother TTS chunking
        val finalParas = mutableListOf<String>()
        for (p in paragraphs) {
            val lower = p.lowercase()
            if (lower.contains("project gutenberg") ||
                lower.startsWith("this ebook is for the use of anyone") ||
                lower.startsWith("produced by ") ||
                lower.startsWith("release date:") ||
                lower.startsWith("character set encoding:")
            ) continue
            if (p.length <= 520) {
                finalParas.add(p)
            } else {
                finalParas.addAll(splitLongParagraph(p, 480))
            }
        }

        return heading to finalParas
    }

    private fun splitLongParagraph(text: String, maxChars: Int): List<String> {
        val sentences = text.split(Regex("(?<=[.!?\"])\\s+"))
        val chunks = mutableListOf<String>()
        val current = StringBuilder()
        for (s in sentences) {
            if (current.isNotEmpty() && current.length + s.length + 1 > maxChars) {
                chunks.add(current.toString().trim())
                current.clear()
            }
            if (current.isNotEmpty()) current.append(' ')
            current.append(s)
        }
        if (current.isNotEmpty()) chunks.add(current.toString().trim())
        return chunks
    }

    private fun stripTagsAndEntities(html: String): String {
        return html
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&hellip;", "…")
            .replace("&ldquo;", "“")
            .replace("&rdquo;", "”")
            .replace("&lsquo;", "‘")
            .replace("&rsquo;", "’")
            .replace(Regex("&#(\\d+);")) { m ->
                m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: ""
            }
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
