package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Xml
import com.example.data.db.ChapterEntity
import com.example.data.db.MediaEntity
import com.example.data.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipFile

data class ParsedNovelChapter(
    val title: String,
    val paragraphs: List<String>,
)

data class ParsedNovel(
    val title: String,
    val author: String,
    val chapters: List<ParsedNovelChapter>,
)

data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

class LocalMediaImporter(private val context: Context) {
    private val importsDir: File by lazy {
        File(context.filesDir, "sora_imports").apply { mkdirs() }
    }
    private val coversDir: File by lazy {
        File(context.filesDir, "sora_covers").apply { mkdirs() }
    }

    fun computeStorageUsageBytes(): Long {
        fun dirSize(dir: File): Long =
            dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        return dirSize(importsDir) + dirSize(coversDir)
    }

    fun clearCoverCache(): Long {
        val before = coversDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        return before
    }

    suspend fun importDocumentUri(uri: Uri, preferredType: MediaType? = null): Result<Pair<MediaEntity, ChapterEntity>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val (displayName, size) = queryFileMeta(uri)
                val ext = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
                val baseTitle = displayName.substringBeforeLast('.').ifBlank { "Imported Media" }
                val mediaId = UUID.randomUUID().toString()
                val chapterId = UUID.randomUUID().toString()

                val isVideo = ext in setOf("mp4", "mkv", "webm", "mov", "m4v", "3gp")
                val safeExt = ext.ifBlank { "bin" }.replace(Regex("[^a-z0-9]"), "")
                val storedFile = File(importsDir, "${mediaId}_ch1.$safeExt")

                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(storedFile).use { output ->
                        input.copyTo(output, bufferSize = 32 * 1024)
                    }
                } ?: error("Unable to open selected file.")

                val actualSize = storedFile.length().coerceAtLeast(size)
                var coverPath = ""
                var pageCount = 0
                var detectedAuthor = ""
                var detectedTitle = baseTitle
                val format: String
                val mediaType: MediaType

                when (ext) {
                    "cbz", "zip" -> {
                        format = ext.uppercase(Locale.ROOT)
                        mediaType = preferredType ?: MediaType.COMIC
                        val entries = listComicEntries(storedFile)
                        if (entries.isEmpty()) {
                            storedFile.delete()
                            error("Archive contains no supported images (JPG, PNG, WebP, GIF).")
                        }
                        pageCount = entries.size
                        coverPath = extractCoverThumbnail(storedFile, entries.first(), mediaId)
                    }
                    "epub" -> {
                        format = "EPUB"
                        mediaType = preferredType ?: MediaType.NOVEL
                        val parsed = parseEpub(storedFile)
                        if (parsed.title.isNotBlank()) detectedTitle = parsed.title
                        detectedAuthor = parsed.author
                        pageCount = parsed.chapters.size.coerceAtLeast(1)
                    }
                    "txt" -> {
                        format = "TXT"
                        mediaType = preferredType ?: MediaType.NOVEL
                        val content = storedFile.readText(Charsets.UTF_8)
                        pageCount = (content.length / 1800).coerceAtLeast(1)
                    }
                    "html", "htm" -> {
                        format = "HTML"
                        mediaType = preferredType ?: MediaType.NOVEL
                        val content = FormatUtils.stripHtml(storedFile.readText(Charsets.UTF_8))
                        pageCount = (content.length / 1800).coerceAtLeast(1)
                    }
                    "pdf" -> {
                        format = "PDF"
                        mediaType = preferredType ?: MediaType.PDF
                        pageCount = countPdfPages(storedFile)
                        coverPath = renderPdfCover(storedFile, mediaId)
                    }
                    "mp4", "mkv", "webm", "mov", "m4v", "3gp" -> {
                        format = "VIDEO"
                        mediaType = preferredType ?: MediaType.VIDEO
                        pageCount = 1
                    }
                    "jpg", "jpeg", "png", "webp", "gif" -> {
                        format = "IMAGE"
                        mediaType = preferredType ?: MediaType.COMIC
                        coverPath = storedFile.absolutePath
                        pageCount = 1
                    }
                    else -> {
                        format = ext.uppercase(Locale.ROOT).ifBlank { "FILE" }
                        mediaType = preferredType ?: if (isVideo) MediaType.VIDEO else MediaType.OTHER
                        pageCount = 1
                    }
                }

                val now = System.currentTimeMillis()
                val media = MediaEntity(
                    id = mediaId,
                    title = detectedTitle,
                    mediaType = mediaType.name,
                    status = if (mediaType.isVideo) "WATCHING" else "READING",
                    coverUri = coverPath,
                    creator = detectedAuthor,
                    provider = "LOCAL",
                    sourceUri = storedFile.absolutePath,
                    isDownloaded = true,
                    totalUnits = 1,
                    addedAt = now,
                    updatedAt = now,
                )
                val chapter = ChapterEntity(
                    id = chapterId,
                    mediaId = mediaId,
                    title = if (mediaType.isVideo) "Video 1" else "Chapter 1",
                    number = 1f,
                    sourceUri = storedFile.absolutePath,
                    fileFormat = format,
                    pageCount = pageCount,
                    sizeBytes = actualSize,
                    isDownloaded = true,
                    addedAt = now,
                )
                media to chapter
            }
        }

    suspend fun importImagesAsChapter(
        uris: List<Uri>,
        title: String,
        preferredType: MediaType = MediaType.COMIC,
    ): Result<Pair<MediaEntity, ChapterEntity>> = withContext(Dispatchers.IO) {
        runCatching {
            if (uris.isEmpty()) error("No images selected.")
            val mediaId = UUID.randomUUID().toString()
            val chapterId = UUID.randomUUID().toString()
            val folder = File(importsDir, "${mediaId}_imgs").apply { mkdirs() }
            val namedUris = uris.mapIndexed { idx, uri ->
                val (name, _) = queryFileMeta(uri)
                Pair(name.ifBlank { "page_%04d.jpg".format(idx + 1) }, uri)
            }.sortedWith { a, b -> NaturalSort.compare(a.first, b.first) }

            var totalBytes = 0L
            var firstPath = ""
            namedUris.forEachIndexed { idx, (name, uri) ->
                val ext = name.substringAfterLast('.', "jpg").lowercase(Locale.ROOT)
                    .replace(Regex("[^a-z0-9]"), "").ifBlank { "jpg" }
                val dest = File(folder, "%05d.%s".format(idx, ext))
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(dest).use { output -> input.copyTo(output) }
                }
                if (idx == 0) firstPath = dest.absolutePath
                totalBytes += dest.length()
            }

            val now = System.currentTimeMillis()
            val media = MediaEntity(
                id = mediaId,
                title = title.ifBlank { "Image Collection" },
                mediaType = preferredType.name,
                status = "READING",
                coverUri = firstPath,
                provider = "LOCAL",
                sourceUri = folder.absolutePath,
                isDownloaded = true,
                totalUnits = 1,
                addedAt = now,
                updatedAt = now,
            )
            val chapter = ChapterEntity(
                id = chapterId,
                mediaId = mediaId,
                title = "Chapter 1",
                number = 1f,
                sourceUri = folder.absolutePath,
                fileFormat = "IMAGE_SET",
                pageCount = namedUris.size,
                sizeBytes = totalBytes,
                isDownloaded = true,
                addedAt = now,
            )
            media to chapter
        }
    }

    suspend fun saveCustomCover(uri: Uri, mediaId: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val dest = File(coversDir, "${mediaId}_${System.currentTimeMillis()}.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(dest).use { output -> input.copyTo(output) }
                } ?: error("Cannot open selected cover image.")
                dest.absolutePath
            }
        }

    fun listComicEntries(file: File): List<String> {
        if (!file.exists()) return emptyList()
        return ZipFile(file).use { zip ->
            zip.entries().toList()
                .filter { !it.isDirectory && NaturalSort.isImageEntry(it.name) }
                .map { it.name }
                .sortedWith(NaturalSort)
        }
    }

    fun decodeComicPage(archiveFile: File, entryName: String, maxWidthPx: Int = 1440): Bitmap? {
        if (!NaturalSort.isSafeArchiveEntry(entryName) || !archiveFile.exists()) return null
        return runCatching {
            ZipFile(archiveFile).use { zip ->
                val entry = zip.getEntry(entryName) ?: return null
                val bytes = zip.getInputStream(entry).use { it.readBytes() }
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sample = 1
                while (bounds.outWidth / sample > maxWidthPx * 1.5f && bounds.outWidth > 0) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            }
        }.getOrNull()
    }

    private fun extractCoverThumbnail(archiveFile: File, entryName: String, mediaId: String): String {
        val bmp = decodeComicPage(archiveFile, entryName, maxWidthPx = 640) ?: return ""
        val out = File(coversDir, "${mediaId}_cover.jpg")
        return runCatching {
            FileOutputStream(out).use { fos ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 85, fos)
            }
            bmp.recycle()
            out.absolutePath
        }.getOrDefault("")
    }

    private fun countPdfPages(file: File): Int = runCatching {
        val pfd = android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
        pfd.use {
            android.graphics.pdf.PdfRenderer(it).use { renderer -> renderer.pageCount }
        }
    }.getOrDefault(1)

    private fun renderPdfCover(file: File, mediaId: String): String = runCatching {
        val pfd = android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
        val out = File(coversDir, "${mediaId}_cover.jpg")
        pfd.use {
            android.graphics.pdf.PdfRenderer(it).use { renderer ->
                if (renderer.pageCount <= 0) return ""
                renderer.openPage(0).use { page ->
                    val w = 640
                    val h = (page.height.toFloat() / page.width.toFloat() * w).toInt().coerceAtLeast(320)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    FileOutputStream(out).use { fos -> bmp.compress(Bitmap.CompressFormat.JPEG, 85, fos) }
                    bmp.recycle()
                    out.absolutePath
                }
            }
        }
    }.getOrDefault("")

    fun parseNovelFile(file: File, format: String): ParsedNovel {
        if (!file.exists()) return ParsedNovel("Missing File", "", emptyList())
        return when (format.uppercase(Locale.ROOT)) {
            "EPUB" -> parseEpub(file)
            "HTML", "HTM" -> {
                val text = FormatUtils.stripHtml(file.readText(Charsets.UTF_8))
                ParsedNovel(
                    title = file.nameWithoutExtension,
                    author = "",
                    chapters = splitTextIntoChapters(text, file.nameWithoutExtension),
                )
            }
            else -> {
                val text = file.readText(Charsets.UTF_8)
                ParsedNovel(
                    title = file.nameWithoutExtension,
                    author = "",
                    chapters = splitTextIntoChapters(text, file.nameWithoutExtension),
                )
            }
        }
    }

    private fun splitTextIntoChapters(text: String, fallbackTitle: String): List<ParsedNovelChapter> {
        val normalized = text.replace("\r\n", "\n").replace("\r", "\n")
        val paragraphs = normalized.split(Regex("\\n{2,}"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (paragraphs.isEmpty()) {
            return listOf(ParsedNovelChapter(fallbackTitle, listOf("(Empty document)")))
        }
        val chunks = mutableListOf<ParsedNovelChapter>()
        var currentTitle = fallbackTitle
        val currentBody = mutableListOf<String>()
        val chapterHeading = Regex("^(chapter|prologue|epilogue|part|book|volume)\\b.{0,60}$", RegexOption.IGNORE_CASE)

        for (p in paragraphs) {
            if (chapterHeading.matches(p) && currentBody.size >= 2) {
                chunks.add(ParsedNovelChapter(currentTitle, currentBody.toList()))
                currentBody.clear()
                currentTitle = p.take(80)
            } else if (chapterHeading.matches(p) && currentBody.isEmpty()) {
                currentTitle = p.take(80)
            } else {
                currentBody.add(p)
            }
        }
        if (currentBody.isNotEmpty()) {
            chunks.add(ParsedNovelChapter(currentTitle, currentBody.toList()))
        }
        return chunks.ifEmpty { listOf(ParsedNovelChapter(fallbackTitle, paragraphs)) }
    }

    private fun parseEpub(file: File): ParsedNovel {
        return runCatching {
            ZipFile(file).use { zip ->
                var opfPath = ""
                val containerEntry = zip.getEntry("META-INF/container.xml")
                if (containerEntry != null) {
                    val xmlText = zip.getInputStream(containerEntry).use { it.readBytes().toString(Charsets.UTF_8) }
                    val match = Regex("""full-path=["']([^"']+)["']""").find(xmlText)
                    if (match != null) opfPath = match.groupValues[1]
                }
                if (opfPath.isBlank()) {
                    opfPath = zip.entries().toList()
                        .firstOrNull { !it.isDirectory && it.name.endsWith(".opf", true) && NaturalSort.isSafeArchiveEntry(it.name) }
                        ?.name.orEmpty()
                }
                var title = file.nameWithoutExtension
                var author = ""
                val chapters = mutableListOf<ParsedNovelChapter>()

                if (opfPath.isNotBlank() && NaturalSort.isSafeArchiveEntry(opfPath)) {
                    val opfDir = if (opfPath.contains('/')) opfPath.substringBeforeLast('/') + "/" else ""
                    val opfEntry = zip.getEntry(opfPath)
                    if (opfEntry != null) {
                        val opfXml = zip.getInputStream(opfEntry).use { it.readBytes() }
                        val manifest = linkedMapOf<String, String>()
                        val spineIds = mutableListOf<String>()
                        val parser = Xml.newPullParser()
                        parser.setInput(opfXml.inputStream(), "UTF-8")
                        var event = parser.eventType
                        while (event != XmlPullParser.END_DOCUMENT) {
                            if (event == XmlPullParser.START_TAG) {
                                when (parser.name.substringAfter(':')) {
                                    "title" -> title = parser.nextText().trim().ifBlank { title }
                                    "creator" -> if (author.isBlank()) author = parser.nextText().trim()
                                    "item" -> {
                                        val id = parser.getAttributeValue(null, "id").orEmpty()
                                        val href = parser.getAttributeValue(null, "href").orEmpty()
                                        val mediaType = parser.getAttributeValue(null, "media-type").orEmpty()
                                        if (id.isNotBlank() && (mediaType.contains("html") || href.endsWith(".xhtml", true) || href.endsWith(".html", true))) {
                                            manifest[id] = href
                                        }
                                    }
                                    "itemref" -> {
                                        val idref = parser.getAttributeValue(null, "idref").orEmpty()
                                        if (idref.isNotBlank()) spineIds.add(idref)
                                    }
                                }
                            }
                            event = parser.next()
                        }
                        val orderedHrefs = spineIds.mapNotNull { manifest[it] }
                            .ifEmpty { manifest.values.toList() }

                        orderedHrefs.forEachIndexed { idx, href ->
                            val cleanHref = href.substringBefore('#')
                            val fullPath = (opfDir + cleanHref).replace("./", "")
                            if (!NaturalSort.isSafeArchiveEntry(fullPath)) return@forEachIndexed
                            val entry = zip.getEntry(fullPath) ?: zip.getEntry(cleanHref) ?: return@forEachIndexed
                            val rawHtml = zip.getInputStream(entry).use { it.readBytes().toString(Charsets.UTF_8) }
                            val hMatch = Regex("<(h1|h2|title)[^>]*>([\\s\\S]*?)</\\1>", RegexOption.IGNORE_CASE).find(rawHtml)
                            val chTitle = hMatch?.groupValues?.get(2)?.let { FormatUtils.stripHtml(it) }?.take(80)
                                ?.ifBlank { "Section ${idx + 1}" } ?: "Section ${idx + 1}"
                            val plain = FormatUtils.stripHtml(rawHtml)
                            val paras = plain.split(Regex("\\n{2,}")).map { it.trim() }.filter { it.length > 1 }
                            if (paras.isNotEmpty()) {
                                chapters.add(ParsedNovelChapter(chTitle, paras))
                            }
                        }
                    }
                }
                if (chapters.isEmpty()) {
                    // Fallback: read any html/xhtml entries naturally
                    zip.entries().toList()
                        .filter {
                            !it.isDirectory && NaturalSort.isSafeArchiveEntry(it.name) &&
                                (it.name.endsWith(".xhtml", true) || it.name.endsWith(".html", true) || it.name.endsWith(".htm", true))
                        }
                        .sortedWith { a, b -> NaturalSort.compare(a.name, b.name) }
                        .forEachIndexed { idx, entry ->
                            val plain = FormatUtils.stripHtml(zip.getInputStream(entry).use { it.readBytes().toString(Charsets.UTF_8) })
                            val paras = plain.split(Regex("\\n{2,}")).map { it.trim() }.filter { it.length > 1 }
                            if (paras.isNotEmpty()) {
                                chapters.add(ParsedNovelChapter("Chapter ${idx + 1}", paras))
                            }
                        }
                }
                ParsedNovel(title, author, chapters)
            }
        }.getOrElse {
            ParsedNovel(
                file.nameWithoutExtension,
                "",
                listOf(ParsedNovelChapter("Unable to parse EPUB", listOf(it.message ?: "Unsupported or corrupted EPUB archive."))),
            )
        }
    }

    fun parseSubtitles(uri: Uri): List<SubtitleCue> {
        val text = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val out = ByteArrayOutputStream()
                stream.copyTo(out)
                out.toString(Charsets.UTF_8.name())
            }.orEmpty()
        }.getOrDefault("")
        if (text.isBlank()) return emptyList()

        val timeRegex = Regex("""(?:(\d{1,2}):)?(\d{2}):(\d{2})[,.](\d{3})\s*-->\s*(?:(\d{1,2}):)?(\d{2}):(\d{2})[,.](\d{3})""")
        val blocks = text.replace("\r\n", "\n").split(Regex("\\n{2,}"))
        return blocks.mapNotNull { block ->
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val timeLineIdx = lines.indexOfFirst { timeRegex.containsMatchIn(it) }
            if (timeLineIdx == -1) return@mapNotNull null
            val m = timeRegex.find(lines[timeLineIdx]) ?: return@mapNotNull null
            val start = toMs(m.groupValues[1], m.groupValues[2], m.groupValues[3], m.groupValues[4])
            val end = toMs(m.groupValues[5], m.groupValues[6], m.groupValues[7], m.groupValues[8])
            val cueText = lines.drop(timeLineIdx + 1).joinToString("\n")
                .replace(Regex("<[^>]+>"), "")
                .trim()
            if (cueText.isBlank()) null else SubtitleCue(start, end, cueText)
        }
    }

    private fun toMs(h: String, m: String, s: String, ms: String): Long {
        val hv = h.toLongOrNull() ?: 0L
        return (hv * 3600 + m.toLong() * 60 + s.toLong()) * 1000L + ms.toLong()
    }

    private fun queryFileMeta(uri: Uri): Pair<String, Long> {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "file"
        var size = 0L
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !c.isNull(nameIdx)) name = c.getString(nameIdx)
                    if (sizeIdx >= 0 && !c.isNull(sizeIdx)) size = c.getLong(sizeIdx)
                }
            }
        }
        return name to size
    }
}
