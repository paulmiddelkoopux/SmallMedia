package com.smallmedia.yoti.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CardDao {
    @Query("SELECT * FROM card_mappings WHERE uid = :uid")
    suspend fun byUid(uid: String): CardMapping?

    @Query("SELECT * FROM card_mappings ORDER BY displayNumber")
    fun observeAll(): Flow<List<CardMapping>>

    @Query("SELECT COALESCE(MAX(displayNumber), 0) FROM card_mappings")
    suspend fun maxDisplayNumber(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(card: CardMapping)

    @Query("DELETE FROM card_mappings WHERE uid = :uid")
    suspend fun delete(uid: String)
}

@Dao
abstract class FolderDao {
    @Query("SELECT * FROM folders ORDER BY title COLLATE NOCASE")
    abstract fun observeAll(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders WHERE folderId = :folderId")
    abstract suspend fun byId(folderId: String): FolderEntity?

    @Query("SELECT * FROM media_items WHERE folderId = :folderId ORDER BY position")
    abstract suspend fun items(folderId: String): List<MediaItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertFolders(folders: List<FolderEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertItems(items: List<MediaItemEntity>)

    @Query("DELETE FROM media_items")
    abstract suspend fun deleteAllItems()

    @Query("DELETE FROM folders")
    abstract suspend fun deleteAllFolders()

    /** Swaps the whole index in one transaction, so a card tap never sees half an index. */
    @Transaction
    open suspend fun replaceIndex(folders: List<FolderEntity>, items: List<MediaItemEntity>) {
        deleteAllItems()
        deleteAllFolders()
        insertFolders(folders)
        insertItems(items)
    }
}

@Dao
interface ProgressDao {
    @Query("SELECT * FROM playback_progress WHERE folderId = :folderId")
    suspend fun get(folderId: String): PlaybackProgress?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(progress: PlaybackProgress)

    @Query("DELETE FROM playback_progress WHERE folderId = :folderId")
    suspend fun delete(folderId: String)
}
