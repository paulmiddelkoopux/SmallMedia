package com.smallmedia.yoti.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** What a physical card does when tapped. */
enum class CardKind { FOLDER, STOP, NEXT, PARENT }

/** What tapping the active card again does. */
enum class RetapAction { TOGGLE, RESTART, NEXT, IGNORE }

/** How a media folder was classified by the indexer. */
enum class FolderType { AUDIO, PHOTO_ALBUM, EMPTY }

/** Parent-chosen meaning of a folder; drives resume defaults. */
enum class ContentKind { STORY, MUSIC, PHOTOS }

enum class ItemType { AUDIO, IMAGE }

/** One paired NFC card. Settings only; playback progress lives in [PlaybackProgress]. */
@Entity(
    tableName = "card_mappings",
    indices = [Index(value = ["displayNumber"], unique = true), Index(value = ["folderId"])],
)
data class CardMapping(
    @PrimaryKey val uid: String,
    /** Number the parent writes on the card (#01, #02...). */
    val displayNumber: Int,
    val kind: CardKind,
    /** Null for utility cards (Stop, Next, Parent). */
    val folderId: String?,
    val retapAction: RetapAction,
    val bedtimeMode: Boolean = false,
    val screenOffDuringAudio: Boolean = false,
)

/**
 * A top-level folder under the media root. [folderId] is the folder's name, so a
 * folder that is deleted and copied again over USB keeps its cards and progress.
 */
@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val folderId: String,
    val documentUri: String,
    val type: FolderType,
    val title: String,
    val coverUri: String?,
    val contentKind: ContentKind,
    val resumeEnabled: Boolean,
    val itemCount: Int,
    val hasSubfolders: Boolean,
    val indexedAt: Long,
)

/**
 * One playable item. In a photo album, IMAGE items are the photos (with optional
 * caption and paired sound) and AUDIO items are the album's background tracks.
 */
@Entity(
    tableName = "media_items",
    primaryKeys = ["folderId", "position"],
    foreignKeys = [
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["folderId"],
            childColumns = ["folderId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class MediaItemEntity(
    val folderId: String,
    val position: Int,
    val uri: String,
    val type: ItemType,
    val displayName: String,
    val caption: String?,
    val pairedAudioUri: String?,
)

/** Where a child left off in a folder. Keyed by folder, not card, so a replacement card keeps it. */
@Entity(tableName = "playback_progress")
data class PlaybackProgress(
    @PrimaryKey val folderId: String,
    val itemIndex: Int,
    val positionMs: Long,
    val updatedAt: Long,
)
