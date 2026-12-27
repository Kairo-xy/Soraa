package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.core.LocalMediaImporter
import com.example.data.db.BookmarkEntity
import com.example.data.db.ChapterEntity
import com.example.data.db.CollectionEntity
import com.example.data.db.DownloadEntity
import com.example.data.db.HighlightEntity
import com.example.data.db.HistoryEntity
import com.example.data.db.MediaCollectionCrossRef
import com.example.data.db.MediaEntity
import com.example.data.db.ProviderConfigEntity
import com.example.data.db.SearchHistoryEntity
import com.example.data.db.SoraDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class BackupPreview(
    val schemaVersion: Int,
    val appVersion: String,
    val exportedAt: Long,
    val mediaCount: Int,
    val chapterCount: Int,
    val collectionCount: Int,
    val bookmarkCount: Int,
    val highlightCount: Int,
    val providerCount: Int,
    val rawJson: String,
)

class SoraRepository(
    private val dao: SoraDao,
    val importer: LocalMediaImporter,
) {
    val allMedia: Flow<List<MediaEntity>> = dao.observeAllMedia()
    val allCollections: Flow<List<CollectionEntity>> = dao.observeCollections()
    val allCollectionRefs: Flow<List<MediaCollectionCrossRef>> = dao.observeCollectionRefs()
    val allHistory: Flow<List<HistoryEntity>> = dao.observeHistory()
    val searchHistory: Flow<List<SearchHistoryEntity>> = dao.observeSearchHistory()
    val downloads: Flow<List<DownloadEntity>> = dao.observeDownloads()
    val providers: Flow<List<ProviderConfigEntity>> = dao.observeProviders()

    fun observeMedia(id: String): Flow<MediaEntity?> = dao.observeMediaById(id)
    suspend fun getMedia(id: String): MediaEntity? = dao.getMediaById(id)
    fun observeChapters(mediaId: String): Flow<List<ChapterEntity>> = dao.observeChapters(mediaId)
    suspend fun getChapters(mediaId: String): List<ChapterEntity> = dao.getChaptersOnce(mediaId)
    suspend fun getChapter(chapterId: String): ChapterEntity? = dao.getChapterById(chapterId)
    fun observeBookmarks(mediaId: String): Flow<List<BookmarkEntity>> = dao.observeBookmarks(mediaId)
    fun observeHighlights(mediaId: String): Flow<List<HighlightEntity>> = dao.observeHighlights(mediaId)

    suspend fun upsertMedia(media: MediaEntity) = dao.upsertMedia(media)
    suspend fun updateMedia(media: MediaEntity) = dao.updateMedia(media.copy(updatedAt = System.currentTimeMillis()))
    suspend fun deleteMedia(id: String) = dao.deleteMediaById(id)
    suspend fun deleteMediaBatch(ids: List<String>) = dao.deleteMediaByIds(ids)
    suspend fun batchUpdateStatus(ids: List<String>, status: String) =
        dao.batchUpdateStatus(ids, status, System.currentTimeMillis())
    suspend fun batchUpdateFavorite(ids: List<String>, fav: Boolean) =
        dao.batchUpdateFavorite(ids, fav, System.currentTimeMillis())

    suspend fun findByExternal(provider: String, externalId: String): MediaEntity? =
        dao.findByExternal(provider, externalId)

    suspend fun saveImported(media: MediaEntity, chapter: ChapterEntity) {
        dao.upsertMedia(media)
        dao.upsertChapter(chapter)
    }

    suspend fun upsertChapter(chapter: ChapterEntity) = dao.upsertChapter(chapter)
    suspend fun setChapterCompleted(chapterId: String, completed: Boolean) {
        val ch = dao.getChapterById(chapterId) ?: return
        dao.setChapterCompleted(chapterId, completed)
        val chapters = dao.getChaptersOnce(ch.mediaId)
        val done = chapters.count { if (it.id == chapterId) completed else it.isCompleted }
        dao.getMediaById(ch.mediaId)?.let { m ->
            dao.updateMedia(m.copy(completedUnits = done, totalUnits = chapters.size, updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun saveReadingProgress(
        mediaId: String,
        chapterId: String,
        pageIndex: Int,
        scrollOffset: Int,
        totalPages: Int,
        markCompleted: Boolean = false,
    ) {
        val now = System.currentTimeMillis()
        val ch = dao.getChapterById(chapterId)
        val completed = markCompleted || (ch?.isCompleted == true)
        dao.updateChapterReadProgress(chapterId, pageIndex, scrollOffset, totalPages, completed, now)
        val media = dao.getMediaById(mediaId) ?: return
        val chapters = dao.getChaptersOnce(mediaId)
        val done = chapters.count { it.isCompleted }
        val updated = media.copy(
            lastChapterId = chapterId,
            lastPageIndex = pageIndex,
            lastScrollOffset = scrollOffset,
            completedUnits = done,
            totalUnits = maxOf(media.totalUnits, chapters.size),
            lastOpenedAt = now,
            updatedAt = now,
            status = if (media.status == "PLANNED") "READING" else media.status,
        )
        dao.updateMedia(updated)
        val frac = if (totalPages > 0) ((pageIndex + 1).toFloat() / totalPages).coerceIn(0f, 1f) else 0f
        dao.upsertHistory(
            HistoryEntity(
                id = "${mediaId}_${chapterId}",
                mediaId = mediaId,
                mediaTitle = media.title,
                mediaType = media.mediaType,
                coverUri = media.coverUri,
                chapterId = chapterId,
                chapterTitle = ch?.title ?: "Chapter",
                progressLabel = if (totalPages > 0) "Page ${pageIndex + 1} / $totalPages" else "Page ${pageIndex + 1}",
                progressFraction = frac,
                openedAt = now,
            ),
        )
    }

    suspend fun saveVideoProgress(
        mediaId: String,
        chapterId: String,
        positionMs: Long,
        durationMs: Long,
    ) {
        val now = System.currentTimeMillis()
        val completed = durationMs > 0 && positionMs >= (durationMs * 0.92f).toLong()
        dao.updateChapterVideoProgress(chapterId, positionMs, durationMs, completed, now)
        val media = dao.getMediaById(mediaId) ?: return
        val ch = dao.getChapterById(chapterId)
        val chapters = dao.getChaptersOnce(mediaId)
        val done = chapters.count { it.isCompleted }
        dao.updateMedia(
            media.copy(
                lastChapterId = chapterId,
                lastPositionMs = positionMs,
                completedUnits = done,
                totalUnits = maxOf(media.totalUnits, chapters.size),
                lastOpenedAt = now,
                updatedAt = now,
                status = if (media.status == "PLANNED") "WATCHING" else media.status,
            ),
        )
        val frac = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
        dao.upsertHistory(
            HistoryEntity(
                id = "${mediaId}_${chapterId}",
                mediaId = mediaId,
                mediaTitle = media.title,
                mediaType = media.mediaType,
                coverUri = media.coverUri,
                chapterId = chapterId,
                chapterTitle = ch?.title ?: "Video",
                progressLabel = "${com.example.core.FormatUtils.formatDuration(positionMs)} / ${com.example.core.FormatUtils.formatDuration(durationMs)}",
                progressFraction = frac,
                openedAt = now,
            ),
        )
    }

    // Collections
    suspend fun createCollection(name: String, description: String = "", pinned: Boolean = false) {
        dao.upsertCollection(
            CollectionEntity(
                id = UUID.randomUUID().toString(),
                name = name.trim(),
                description = description.trim(),
                isPinned = pinned,
            ),
        )
    }

    suspend fun toggleCollectionPinned(collection: CollectionEntity) =
        dao.upsertCollection(collection.copy(isPinned = !collection.isPinned))

    suspend fun deleteCollection(id: String) {
        dao.clearCollectionRefs(id)
        dao.deleteCollection(id)
    }

    suspend fun setMediaInCollection(mediaId: String, collectionId: String, member: Boolean) {
        val ref = MediaCollectionCrossRef(mediaId, collectionId)
        if (member) dao.addMediaToCollection(ref) else dao.removeMediaFromCollection(ref)
    }

    // Bookmarks & Highlights
    suspend fun addBookmark(mediaId: String, chapterId: String, chapterTitle: String, pageIndex: Int, positionMs: Long = 0L, label: String = "") {
        dao.upsertBookmark(
            BookmarkEntity(
                id = UUID.randomUUID().toString(),
                mediaId = mediaId,
                chapterId = chapterId,
                chapterTitle = chapterTitle,
                pageIndex = pageIndex,
                positionMs = positionMs,
                label = label.ifBlank { "Page ${pageIndex + 1}" },
            ),
        )
    }

    suspend fun deleteBookmark(id: String) = dao.deleteBookmark(id)

    suspend fun addHighlight(mediaId: String, chapterId: String, snippet: String, note: String = "") {
        dao.upsertHighlight(
            HighlightEntity(
                id = UUID.randomUUID().toString(),
                mediaId = mediaId,
                chapterId = chapterId,
                snippet = snippet,
                note = note,
            ),
        )
    }

    suspend fun deleteHighlight(id: String) = dao.deleteHighlight(id)

    // History & Search History
    suspend fun deleteHistory(id: String) = dao.deleteHistory(id)
    suspend fun clearHistory() = dao.clearHistory()
    suspend fun recordSearchQuery(query: String, scope: String = "GLOBAL") {
        if (query.isBlank()) return
        dao.upsertSearchQuery(SearchHistoryEntity(query = query.trim(), scope = scope, searchedAt = System.currentTimeMillis()))
    }
    suspend fun deleteSearchQuery(query: String) = dao.deleteSearchQuery(query)
    suspend fun clearSearchHistory() = dao.clearSearchHistory()

    // Downloads
    suspend fun upsertDownload(download: DownloadEntity) = dao.upsertDownload(download)
    suspend fun updateDownloadStatus(id: String, status: String, bytes: Long = 0L, total: Long = 0L, localPath: String = "", error: String = "") =
        dao.updateDownloadProgress(id, status, bytes, total, localPath, error, System.currentTimeMillis())
    suspend fun deleteDownload(id: String) = dao.deleteDownload(id)
    suspend fun clearFinishedDownloads() = dao.clearFinishedDownloads()

    // Providers
    suspend fun upsertProvider(config: ProviderConfigEntity) = dao.upsertProvider(config)
    suspend fun deleteProvider(id: String) = dao.deleteProvider(id)

    // Versioned JSON Backup & Restore (excludes secretToken)
    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        val root = JSONObject().apply {
            put("format", "sora-backup")
            put("schemaVersion", 1)
            put("appVersion", "1.0.0")
            put("exportedAt", System.currentTimeMillis())
            put("media", JSONArray().apply {
                dao.getAllMediaOnce().forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id); put("title", m.title); put("altTitle", m.altTitle)
                        put("description", m.description); put("mediaType", m.mediaType)
                        put("status", m.status); put("coverUri", m.coverUri)
                        put("backdropUri", m.backdropUri); put("genresCsv", m.genresCsv)
                        put("tagsCsv", m.tagsCsv); put("creator", m.creator)
                        put("studio", m.studio); put("provider", m.provider)
                        put("externalId", m.externalId); put("sourceUri", m.sourceUri)
                        put("personalRating", m.personalRating.toDouble())
                        put("externalRating", m.externalRating.toDouble())
                        put("notes", m.notes); put("isFavorite", m.isFavorite)
                        put("releaseYear", m.releaseYear); put("totalUnits", m.totalUnits)
                        put("completedUnits", m.completedUnits); put("manualOrder", m.manualOrder)
                        put("lastChapterId", m.lastChapterId); put("lastPageIndex", m.lastPageIndex)
                        put("lastPositionMs", m.lastPositionMs)
                        put("addedAt", m.addedAt); put("updatedAt", m.updatedAt)
                        put("lastOpenedAt", m.lastOpenedAt)
                    })
                }
            })
            put("chapters", JSONArray().apply {
                dao.getAllChaptersOnce().forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id); put("mediaId", c.mediaId); put("title", c.title)
                        put("number", c.number.toDouble()); put("sourceUri", c.sourceUri)
                        put("fileFormat", c.fileFormat); put("pageCount", c.pageCount)
                        put("lastPage", c.lastPage); put("lastPositionMs", c.lastPositionMs)
                        put("durationMs", c.durationMs); put("sizeBytes", c.sizeBytes)
                        put("isCompleted", c.isCompleted); put("isDownloaded", c.isDownloaded)
                    })
                }
            })
            put("collections", JSONArray().apply {
                dao.getAllCollectionsOnce().forEach { col ->
                    put(JSONObject().apply {
                        put("id", col.id); put("name", col.name)
                        put("description", col.description); put("isPinned", col.isPinned)
                    })
                }
            })
            put("collectionRefs", JSONArray().apply {
                dao.getAllCollectionRefsOnce().forEach { r ->
                    put(JSONObject().apply { put("mediaId", r.mediaId); put("collectionId", r.collectionId) })
                }
            })
            put("bookmarks", JSONArray().apply {
                dao.getAllBookmarksOnce().forEach { b ->
                    put(JSONObject().apply {
                        put("id", b.id); put("mediaId", b.mediaId); put("chapterId", b.chapterId)
                        put("chapterTitle", b.chapterTitle); put("pageIndex", b.pageIndex)
                        put("positionMs", b.positionMs); put("label", b.label)
                    })
                }
            })
            put("highlights", JSONArray().apply {
                dao.getAllHighlightsOnce().forEach { h ->
                    put(JSONObject().apply {
                        put("id", h.id); put("mediaId", h.mediaId); put("chapterId", h.chapterId)
                        put("snippet", h.snippet); put("note", h.note); put("colorHex", h.colorHex)
                    })
                }
            })
            put("providers", JSONArray().apply {
                dao.getAllProvidersOnce().forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id); put("type", p.type); put("name", p.name)
                        put("baseUrl", p.baseUrl); put("username", p.username)
                        put("isEnabled", p.isEnabled)
                        // Deliberately exclude secretToken from backups.
                    })
                }
            })
        }
        root.toString(2)
    }

    suspend fun writeBackupToUri(context: Context, uri: Uri): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val json = exportBackupJson()
            val bytes = json.toByteArray(Charsets.UTF_8)
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: error("Could not open backup destination.")
            bytes.size.toLong()
        }
    }

    suspend fun previewBackupFromUri(context: Context, uri: Uri): Result<BackupPreview> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use {
                it.readBytes().toString(Charsets.UTF_8)
            } ?: error("Could not read backup file.")
            val obj = JSONObject(raw)
            if (obj.optString("format") != "sora-backup") {
                error("Invalid or unrecognized backup format (expected sora-backup).")
            }
            BackupPreview(
                schemaVersion = obj.optInt("schemaVersion", 1),
                appVersion = obj.optString("appVersion", "1.0.0"),
                exportedAt = obj.optLong("exportedAt", 0L),
                mediaCount = obj.optJSONArray("media")?.length() ?: 0,
                chapterCount = obj.optJSONArray("chapters")?.length() ?: 0,
                collectionCount = obj.optJSONArray("collections")?.length() ?: 0,
                bookmarkCount = obj.optJSONArray("bookmarks")?.length() ?: 0,
                highlightCount = obj.optJSONArray("highlights")?.length() ?: 0,
                providerCount = obj.optJSONArray("providers")?.length() ?: 0,
                rawJson = raw,
            )
        }
    }

    suspend fun applyBackup(rawJson: String, replaceExisting: Boolean): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val obj = JSONObject(rawJson)
            if (replaceExisting) {
                dao.clearAllCollectionRefs()
                dao.clearAllCollections()
                dao.clearAllBookmarks()
                dao.clearAllHighlights()
                dao.clearAllChapters()
                dao.clearAllMedia()
                dao.clearAllProviders()
            }
            val mediaArr = obj.optJSONArray("media") ?: JSONArray()
            val mediaList = (0 until mediaArr.length()).map { i ->
                val o = mediaArr.getJSONObject(i)
                MediaEntity(
                    id = o.getString("id"),
                    title = o.optString("title", "Untitled"),
                    altTitle = o.optString("altTitle"),
                    description = o.optString("description"),
                    mediaType = o.optString("mediaType", "OTHER"),
                    status = o.optString("status", "PLANNED"),
                    coverUri = o.optString("coverUri"),
                    backdropUri = o.optString("backdropUri"),
                    genresCsv = o.optString("genresCsv"),
                    tagsCsv = o.optString("tagsCsv"),
                    creator = o.optString("creator"),
                    studio = o.optString("studio"),
                    provider = o.optString("provider", "LOCAL"),
                    externalId = o.optString("externalId"),
                    sourceUri = o.optString("sourceUri"),
                    personalRating = o.optDouble("personalRating", 0.0).toFloat(),
                    externalRating = o.optDouble("externalRating", 0.0).toFloat(),
                    notes = o.optString("notes"),
                    isFavorite = o.optBoolean("isFavorite", false),
                    releaseYear = o.optInt("releaseYear", 0),
                    totalUnits = o.optInt("totalUnits", 0),
                    completedUnits = o.optInt("completedUnits", 0),
                    manualOrder = o.optInt("manualOrder", 0),
                    lastChapterId = o.optString("lastChapterId"),
                    lastPageIndex = o.optInt("lastPageIndex", 0),
                    lastPositionMs = o.optLong("lastPositionMs", 0L),
                    addedAt = o.optLong("addedAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                    lastOpenedAt = o.optLong("lastOpenedAt", 0L),
                )
            }
            dao.upsertMediaBatch(mediaList)

            val chArr = obj.optJSONArray("chapters") ?: JSONArray()
            val chapters = (0 until chArr.length()).map { i ->
                val o = chArr.getJSONObject(i)
                ChapterEntity(
                    id = o.getString("id"),
                    mediaId = o.getString("mediaId"),
                    title = o.optString("title", "Chapter"),
                    number = o.optDouble("number", 0.0).toFloat(),
                    sourceUri = o.optString("sourceUri"),
                    fileFormat = o.optString("fileFormat"),
                    pageCount = o.optInt("pageCount", 0),
                    lastPage = o.optInt("lastPage", 0),
                    lastPositionMs = o.optLong("lastPositionMs", 0L),
                    durationMs = o.optLong("durationMs", 0L),
                    sizeBytes = o.optLong("sizeBytes", 0L),
                    isCompleted = o.optBoolean("isCompleted", false),
                    isDownloaded = o.optBoolean("isDownloaded", false),
                )
            }
            dao.upsertChapters(chapters)

            val colArr = obj.optJSONArray("collections") ?: JSONArray()
            for (i in 0 until colArr.length()) {
                val o = colArr.getJSONObject(i)
                dao.upsertCollection(
                    CollectionEntity(
                        id = o.getString("id"),
                        name = o.optString("name", "Collection"),
                        description = o.optString("description"),
                        isPinned = o.optBoolean("isPinned", false),
                    ),
                )
            }
            val refArr = obj.optJSONArray("collectionRefs") ?: JSONArray()
            for (i in 0 until refArr.length()) {
                val o = refArr.getJSONObject(i)
                dao.addMediaToCollection(MediaCollectionCrossRef(o.getString("mediaId"), o.getString("collectionId")))
            }
            val bmArr = obj.optJSONArray("bookmarks") ?: JSONArray()
            for (i in 0 until bmArr.length()) {
                val o = bmArr.getJSONObject(i)
                dao.upsertBookmark(
                    BookmarkEntity(
                        id = o.getString("id"),
                        mediaId = o.getString("mediaId"),
                        chapterId = o.getString("chapterId"),
                        chapterTitle = o.optString("chapterTitle"),
                        pageIndex = o.optInt("pageIndex", 0),
                        positionMs = o.optLong("positionMs", 0L),
                        label = o.optString("label"),
                    ),
                )
            }
            val hlArr = obj.optJSONArray("highlights") ?: JSONArray()
            for (i in 0 until hlArr.length()) {
                val o = hlArr.getJSONObject(i)
                dao.upsertHighlight(
                    HighlightEntity(
                        id = o.getString("id"),
                        mediaId = o.getString("mediaId"),
                        chapterId = o.getString("chapterId"),
                        snippet = o.optString("snippet"),
                        note = o.optString("note"),
                        colorHex = o.optString("colorHex", "#A78BFA"),
                    ),
                )
            }
            val provArr = obj.optJSONArray("providers") ?: JSONArray()
            for (i in 0 until provArr.length()) {
                val o = provArr.getJSONObject(i)
                dao.upsertProvider(
                    ProviderConfigEntity(
                        id = o.getString("id"),
                        type = o.optString("type", "OPDS"),
                        name = o.optString("name", "Server"),
                        baseUrl = o.optString("baseUrl"),
                        username = o.optString("username"),
                        secretToken = "",
                        isEnabled = o.optBoolean("isEnabled", true),
                    ),
                )
            }
            mediaList.size
        }
    }
}
