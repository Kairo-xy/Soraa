package com.example.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "media_items")
data class MediaEntity(
    @PrimaryKey val id: String,
    val title: String,
    val altTitle: String = "",
    val description: String = "",
    val mediaType: String = "MANGA",
    val status: String = "PLANNED",
    val coverUri: String = "",
    val backdropUri: String = "",
    val genresCsv: String = "",
    val tagsCsv: String = "",
    val creator: String = "",
    val studio: String = "",
    val provider: String = "LOCAL",
    val externalId: String = "",
    val sourceUri: String = "",
    val personalRating: Float = 0f,
    val externalRating: Float = 0f,
    val notes: String = "",
    val isFavorite: Boolean = false,
    val isDownloaded: Boolean = false,
    val releaseYear: Int = 0,
    val totalUnits: Int = 0,
    val completedUnits: Int = 0,
    val manualOrder: Int = 0,
    val lastChapterId: String = "",
    val lastPageIndex: Int = 0,
    val lastScrollOffset: Int = 0,
    val lastPositionMs: Long = 0L,
    val addedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long = 0L,
)

@Entity(
    tableName = "chapters",
    foreignKeys = [
        ForeignKey(
            entity = MediaEntity::class,
            parentColumns = ["id"],
            childColumns = ["mediaId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("mediaId")],
)
data class ChapterEntity(
    @PrimaryKey val id: String,
    val mediaId: String,
    val title: String,
    val number: Float = 0f,
    val sourceUri: String = "",
    val mimeType: String = "",
    val fileFormat: String = "", // CBZ, ZIP, EPUB, TXT, HTML, PDF, VIDEO, IMAGE_SET
    val pageCount: Int = 0,
    val lastPage: Int = 0,
    val lastScrollOffset: Int = 0,
    val lastPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val isCompleted: Boolean = false,
    val isDownloaded: Boolean = true,
    val addedAt: Long = System.currentTimeMillis(),
    val lastReadAt: Long = 0L,
)

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "media_collections",
    primaryKeys = ["mediaId", "collectionId"],
    indices = [Index("collectionId")],
)
data class MediaCollectionCrossRef(
    val mediaId: String,
    val collectionId: String,
)

@Entity(
    tableName = "bookmarks",
    indices = [Index("mediaId")],
)
data class BookmarkEntity(
    @PrimaryKey val id: String,
    val mediaId: String,
    val chapterId: String,
    val chapterTitle: String = "",
    val pageIndex: Int = 0,
    val positionMs: Long = 0L,
    val label: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "highlights",
    indices = [Index("mediaId")],
)
data class HighlightEntity(
    @PrimaryKey val id: String,
    val mediaId: String,
    val chapterId: String,
    val snippet: String,
    val note: String = "",
    val colorHex: String = "#A78BFA",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "history",
    indices = [Index("mediaId")],
)
data class HistoryEntity(
    @PrimaryKey val id: String,
    val mediaId: String,
    val mediaTitle: String,
    val mediaType: String,
    val coverUri: String,
    val chapterId: String,
    val chapterTitle: String,
    val progressLabel: String,
    val progressFraction: Float = 0f,
    val openedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val scope: String = "GLOBAL",
    val searchedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val mediaId: String,
    val mediaTitle: String,
    val chapterId: String,
    val chapterTitle: String,
    val sourceUrl: String,
    val localPath: String = "",
    val status: String = "QUEUED",
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val errorMessage: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "provider_configs")
data class ProviderConfigEntity(
    @PrimaryKey val id: String,
    val type: String, // OPDS, KOMGA, KAVITA, JELLYFIN
    val name: String,
    val baseUrl: String,
    val username: String = "",
    val secretToken: String = "", // Never exported to JSON backups
    val isEnabled: Boolean = true,
    val lastStatus: String = "Not tested",
    val lastCheckedAt: Long = 0L,
)
