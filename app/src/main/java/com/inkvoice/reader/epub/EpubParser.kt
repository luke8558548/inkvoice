package com.inkvoice.reader.epub

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.inkvoice.reader.model.Book
import com.inkvoice.reader.model.Chapter
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.InputStream
import java.util.UUID
import java.util.zip.ZipFile

/**
 * Lightweight EPUB, PDF & TXT parser tailored for mobile reading and narration.
 * Extracts metadata, cover art, chapters, and clean paragraph arrays per chapter.
 */
object EpubParser {

    @Volatile
    private var pdfBoxInitialized = false

    fun importDocument(context: Context, uri: Uri, booksDir: File): Book {
        val displayName = resolveDisplayName(context, uri)
        val mimeType = context.contentResolver.getType(uri).orEmpty().lowercase()
        val bookId = UUID.randomUUID().toString()
        val bookDir = File(booksDir, bookId).apply { mkdirs() }
        val fallbackTitle = displayName.substringBeforeLast('.').ifBlank { "Imported Book" }

        val lower = displayName.lowercase()
        return when {
            lower.endsWith(".pdf") || mimeType == "application/pdf" -> {
                val pdfFile = File(bookDir, "source.pdf")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    pdfFile.outputStream().use { output -> input.copyTo(output) }
                } ?: error("Could not open PDF file")
                parsePdfFile(context, bookId, fallbackTitle, pdfFile, bookDir)
            }
            lower.endsWith(".txt") || mimeType.startsWith("text/") -> {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Could not read text file")
                parsePlainText(bookId, fallbackTitle, text)
            }
            else -> {
                val epubFile = File(bookDir, "source.epub")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    epubFile.outputStream().use { output -> input.copyTo(output) }
                } ?: error("Could not open EPUB file")
                parseEpubFile(bookId, fallbackTitle, epubFile, bookDir)
            }
        }
    }

    private fun parsePdfFile(
        context: Context,
        bookId: String,
        fallbackTitle: String,
        pdfFile: File,
        bookDir: File
    ): Book {
        if (!pdfBoxInitialized) {
            PDFBoxResourceLoader.init(context.applicationContext)
            pdfBoxInitialized = true
        }

        // Render page 1 as crisp cover art using Android's native PdfRenderer
        val coverPath = renderPdfCover(pdfFile, File(bookDir, "cover.jpg"))

        PDDocument.load(pdfFile).use { document ->
            val info = document.documentInformation
            val metaTitle = info?.title?.trim().orEmpty()
            val metaAuthor = info?.author?.trim().orEmpty()
            val totalPages = document.numberOfPages

            val stripper = PDFTextStripper().apply {
                sortByPosition = true
            }

            val chapters = mutableListOf<Chapter>()
            val pagesPerChapter = 12
            var pageStart = 1
            while (pageStart <= totalPages) {
                val pageEnd = (pageStart + pagesPerChapter - 1).coerceAtMost(totalPages)
                stripper.startPage = pageStart
                stripper.endPage = pageEnd
                val rawText = runCatching { stripper.getText(document) }.getOrDefault("")
                val paragraphs = cleanPdfTextToParagraphs(rawText)
                if (paragraphs.isNotEmpty()) {
                    val label = if (totalPages <= pagesPerChapter) {
                        "Pages 1–$totalPages"
                    } else {
                        "Part ${chapters.size + 1} (Pages $pageStart–$pageEnd)"
                    }
                    chapters.add(
                        Chapter(
                            index = chapters.size,
                            title = label,
                            paragraphs = paragraphs
                        )
                    )
                }
                pageStart = pageEnd + 1
            }

            if (chapters.isEmpty()) {
                chapters.add(
                    Chapter(
                        index = 0,
                        title = "Page 1",
                        paragraphs = listOf(
                            "No selectable text was found in this PDF. It may be a scanned image-only PDF."
                        )
                    )
                )
            }

            return Book(
                id = bookId,
                title = metaTitle.ifBlank { fallbackTitle },
                author = metaAuthor.ifBlank { "PDF Document" },
                coverPath = coverPath,
                chapters = chapters
            )
        }
    }

    private fun renderPdfCover(pdfFile: File, outFile: File): String? {
        return runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) return null
                    renderer.openPage(0).use { page ->
                        val targetWidth = 480
                        val scale = targetWidth.toFloat() / page.width.coerceAtLeast(1)
                        val targetHeight = (page.height * scale).toInt().coerceIn(240, 900)
                        val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bitmap)
                        canvas.drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        outFile.outputStream().use { out ->
                            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
                        }
                        bitmap.recycle()
                        outFile.absolutePath
                    }
                }
            }
        }.getOrNull()
    }

    private fun cleanPdfTextToParagraphs(raw: String): List<String> {
        val normalized = raw
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace("-\n", "") // Rejoin hyphenated line breaks common in PDFs

        val blocks = normalized.split(Regex("\n\\s*\n+"))
        val result = mutableListOf<String>()
        for (block in blocks) {
            val cleaned = block
                .replace(Regex("\\s+"), " ")
                .trim()
            // Skip lone page numbers like "14" or "- 14 -"
            if (cleaned.length < 3 || cleaned.matches(Regex("^[-–—\\s]*\\d+[-–—\\s]*$"))) continue
            if (cleaned.length <= 520) {
                result.add(cleaned)
            } else {
                result.addAll(splitLongParagraph(cleaned, 480))
            }
        }
        return result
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
