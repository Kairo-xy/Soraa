package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        MediaEntity::class,
        ChapterEntity::class,
        CollectionEntity::class,
        MediaCollectionCrossRef::class,
        BookmarkEntity::class,
        HighlightEntity::class,
        HistoryEntity::class,
        SearchHistoryEntity::class,
        DownloadEntity::class,
        ProviderConfigEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class SoraDatabase : RoomDatabase() {
    abstract fun soraDao(): SoraDao

    companion object {
        @Volatile
        private var instance: SoraDatabase? = null

        fun getInstance(context: Context): SoraDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SoraDatabase::class.java,
                    "sora_library.db",
                ).build().also { instance = it }
            }
    }
}
