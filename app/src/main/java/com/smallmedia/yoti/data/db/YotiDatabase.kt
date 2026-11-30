package com.smallmedia.yoti.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Schema is exported to app/schemas. Every version bump needs a migration:
 * there is no cloud copy, so a lost database means re-pairing every card.
 */
@Database(
    entities = [CardMapping::class, FolderEntity::class, MediaItemEntity::class, PlaybackProgress::class],
    version = 1,
    exportSchema = true,
)
abstract class YotiDatabase : RoomDatabase() {
    abstract fun cardDao(): CardDao
    abstract fun folderDao(): FolderDao
    abstract fun progressDao(): ProgressDao

    companion object {
        fun create(context: Context): YotiDatabase =
            Room.databaseBuilder(context.applicationContext, YotiDatabase::class.java, "yoti.db").build()
    }
}
