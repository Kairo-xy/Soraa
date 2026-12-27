package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SoraDao {
    // --- Media ---
    @Query("SELECT * FROM media_items ORDER BY updatedAt DESC")
    fun observeAllMedia(): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media_items")
    suspend fun getAllMediaOnce(): List<MediaEntity>

    @Query("SELECT * FROM media_items WHERE id = :id LIMIT 1")
    fun observeMediaById(id: String): Flow<MediaEntity?>

    @Query("SELECT * FROM media_items WHERE id = :id LIMIT 1")
    suspend fun getMediaById(id: String): MediaEntity?

    @Query("SELECT * FROM media_items WHERE provider = :provider AND externalId = :externalId LIMIT 1")
    suspend fun findByExternal(provider: String, externalId: String): MediaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMedia(item: MediaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMediaBatch(items: List<MediaEntity>)

    @Update
    suspend fun updateMedia(item: MediaEntity)

    @Query("DELETE FROM media_items WHERE id = :id")
    suspend fun deleteMediaById(id: String)

    @Query("DELETE FROM media_items WHERE id IN (:ids)")
    suspend fun deleteMediaByIds(ids: List<String>)

    @Query("UPDATE media_items SET status = :status, updatedAt = :now WHERE id IN (:ids)")
    suspend fun batchUpdateStatus(ids: List<String>, status: String, now: Long)

    @Query("UPDATE media_items SET isFavorite = :fav, updatedAt = :now WHERE id IN (:ids)")
    suspend fun batchUpdateFavorite(ids: List<String>, fav: Boolean, now: Long)

    @Query("UPDATE media_items SET tagsCsv = :tagsCsv, updatedAt = :now WHERE id = :id")
    suspend fun updateTags(id: String, tagsCsv: String, now: Long)

    // --- Chapters ---
    @Query("SELECT * FROM chapters WHERE mediaId = :mediaId ORDER BY number ASC, addedAt ASC")
    fun observeChapters(mediaId: String): Flow<List<ChapterEntity>>

    @Query("SELECT * FROM chapters WHERE mediaId = :mediaId ORDER BY number ASC, addedAt ASC")
    suspend fun getChaptersOnce(mediaId: String): List<ChapterEntity>

    @Query("SELECT * FROM chapters")
    suspend fun getAllChaptersOnce(): List<ChapterEntity>

    @Query("SELECT * FROM chapters WHERE id = :chapterId LIMIT 1")
    suspend fun getChapterById(chapterId: String): ChapterEntity?

    @Query("SELECT * FROM chapters WHERE id = :chapterId LIMIT 1")
    fun observeChapterById(chapterId: String): Flow<ChapterEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChapter(chapter: ChapterEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChapters(chapters: List<ChapterEntity>)

    @Query("UPDATE chapters SET isCompleted = :completed WHERE id = :chapterId")
    suspend fun setChapterCompleted(chapterId: String, completed: Boolean)

    @Query("UPDATE chapters SET lastPage = :page, lastScrollOffset = :scroll, pageCount = CASE WHEN :pageCount > 0 THEN :pageCount ELSE pageCount END, isCompleted = :completed, lastReadAt = :now WHERE id = :chapterId")
    suspend fun updateChapterReadProgress(chapterId: String, page: Int, scroll: Int, pageCount: Int, completed: Boolean, now: Long)

    @Query("UPDATE chapters SET lastPositionMs = :posMs, durationMs = CASE WHEN :durMs > 0 THEN :durMs ELSE durationMs END, isCompleted = :completed, lastReadAt = :now WHERE id = :chapterId")
    suspend fun updateChapterVideoProgress(chapterId: String, posMs: Long, durMs: Long, completed: Boolean, now: Long)

    @Query("DELETE FROM chapters WHERE id = :chapterId")
    suspend fun deleteChapterById(chapterId: String)

    // --- Collections ---
    @Query("SELECT * FROM collections ORDER BY isPinned DESC, name ASC")
    fun observeCollections(): Flow<List<CollectionEntity>>

    @Query("SELECT * FROM collections")
    suspend fun getAllCollectionsOnce(): List<CollectionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCollection(collection: CollectionEntity)

    @Query("DELETE FROM collections WHERE id = :id")
    suspend fun deleteCollection(id: String)

    @Query("SELECT * FROM media_collections")
    fun observeCollectionRefs(): Flow<List<MediaCollectionCrossRef>>

    @Query("SELECT * FROM media_collections")
    suspend fun getAllCollectionRefsOnce(): List<MediaCollectionCrossRef>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addMediaToCollection(ref: MediaCollectionCrossRef)

    @Delete
    suspend fun removeMediaFromCollection(ref: MediaCollectionCrossRef)

    @Query("DELETE FROM media_collections WHERE collectionId = :collectionId")
    suspend fun clearCollectionRefs(collectionId: String)

    // --- Bookmarks ---
    @Query("SELECT * FROM bookmarks WHERE mediaId = :mediaId ORDER BY createdAt DESC")
    fun observeBookmarks(mediaId: String): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks")
    suspend fun getAllBookmarksOnce(): List<BookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmark(id: String)

    // --- Highlights ---
    @Query("SELECT * FROM highlights WHERE mediaId = :mediaId ORDER BY createdAt DESC")
    fun observeHighlights(mediaId: String): Flow<List<HighlightEntity>>

    @Query("SELECT * FROM highlights")
    suspend fun getAllHighlightsOnce(): List<HighlightEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHighlight(highlight: HighlightEntity)

    @Query("DELETE FROM highlights WHERE id = :id")
    suspend fun deleteHighlight(id: String)

    // --- History ---
    @Query("SELECT * FROM history ORDER BY openedAt DESC LIMIT 200")
    fun observeHistory(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history")
    suspend fun getAllHistoryOnce(): List<HistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(entry: HistoryEntity)

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun deleteHistory(id: String)

    @Query("DELETE FROM history")
    suspend fun clearHistory()

    // --- Search History ---
    @Query("SELECT * FROM search_history ORDER BY searchedAt DESC LIMIT 20")
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSearchQuery(entry: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE `query` = :query")
    suspend fun deleteSearchQuery(query: String)

    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()

    // --- Downloads ---
    @Query("SELECT * FROM downloads ORDER BY updatedAt DESC")
    fun observeDownloads(): Flow<List<DownloadEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownload(download: DownloadEntity)

    @Query("UPDATE downloads SET status = :status, bytesDownloaded = :bytes, totalBytes = :total, localPath = :localPath, errorMessage = :error, updatedAt = :now WHERE id = :id")
    suspend fun updateDownloadProgress(
        id: String,
        status: String,
        bytes: Long,
        total: Long,
        localPath: String,
        error: String,
        now: Long,
    )

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteDownload(id: String)

    @Query("DELETE FROM downloads WHERE status IN ('COMPLETED', 'CANCELLED', 'FAILED')")
    suspend fun clearFinishedDownloads()

    // --- Providers ---
    @Query("SELECT * FROM provider_configs ORDER BY name ASC")
    fun observeProviders(): Flow<List<ProviderConfigEntity>>

    @Query("SELECT * FROM provider_configs")
    suspend fun getAllProvidersOnce(): List<ProviderConfigEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProvider(config: ProviderConfigEntity)

    @Query("DELETE FROM provider_configs WHERE id = :id")
    suspend fun deleteProvider(id: String)

    // --- Clear for replace restore ---
    @Query("DELETE FROM media_collections")
    suspend fun clearAllCollectionRefs()

    @Query("DELETE FROM collections")
    suspend fun clearAllCollections()

    @Query("DELETE FROM bookmarks")
    suspend fun clearAllBookmarks()

    @Query("DELETE FROM highlights")
    suspend fun clearAllHighlights()

    @Query("DELETE FROM chapters")
    suspend fun clearAllChapters()

    @Query("DELETE FROM media_items")
    suspend fun clearAllMedia()

    @Query("DELETE FROM provider_configs")
    suspend fun clearAllProviders()
}
