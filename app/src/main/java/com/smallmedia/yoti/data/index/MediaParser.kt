package com.smallmedia.yoti.data.index

import com.smallmedia.yoti.data.db.FolderType
import com.smallmedia.yoti.data.db.ItemType

/** One child of a media folder, as listed by the storage provider. */
data class FileEntry(
    val name: String,
    val uri: String,
    val isDirectory: Boolean,
)

data class ParsedItem(
    val position: Int,
    val uri: String,
    val type: ItemType,
    val displayName: String,
    /** URI of the same-name .txt file; the indexer reads its text. */
    val captionUri: String?,
    val pairedAudioUri: String?,
)

data class ParsedFolder(
    val type: FolderType,
    val items: List<ParsedItem>,
    val coverUri: String?,
    val hasSubfolders: Boolean,
)

/**
 * Classifies one media folder. Pure Kotlin so the rules are unit tested.
 *
 * - Hidden files, Thumbs.db and desktop.ini are skipped; subfolders are ignored but flagged.
 * - cover.* / folder.* images are cover art, never album photos.
 * - Any other image makes the folder a PHOTO_ALBUM: photos in natural order, each with an
 *   optional same-name caption (.txt) and sound. Leftover audio becomes background tracks.
 * - Otherwise audio files make it AUDIO; nothing playable makes it EMPTY.
 */
object MediaParser {
    val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "heic", "heif")
    val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "ogg", "opus", "wav")
    private val JUNK = setOf("thumbs.db", "desktop.ini")
    private val COVER_NAMES = setOf("cover", "folder")

    fun parse(entries: List<FileEntry>): ParsedFolder {
        val hasSubfolders = entries.any { it.isDirectory && !isHidden(it.name) }
        val files = entries
            .filter { !it.isDirectory && !isHidden(it.name) && it.name.lowercase() !in JUNK }
            .sortedWith(compareBy(NaturalOrder) { it.name })

        val images = mutableListOf<FileEntry>()
        val audio = mutableListOf<FileEntry>()
        val captions = mutableMapOf<String, FileEntry>()
        var cover: FileEntry? = null
        for (file in files) {
            val ext = DisplayNames.extension(file.name)
            val key = DisplayNames.baseName(file.name).lowercase()
            when {
                ext in IMAGE_EXTENSIONS && key in COVER_NAMES -> if (cover == null) cover = file
                ext in IMAGE_EXTENSIONS -> images += file
                ext in AUDIO_EXTENSIONS -> audio += file
                ext == "txt" -> captions[key] = file
            }
        }

        if (images.isNotEmpty()) {
            val audioByKey = audio.associateBy { DisplayNames.baseName(it.name).lowercase() }
            val pairedKeys = mutableSetOf<String>()
            val items = mutableListOf<ParsedItem>()
            images.forEach { image ->
                val key = DisplayNames.baseName(image.name).lowercase()
                val sound = audioByKey[key]
                if (sound != null) pairedKeys += key
                items += ParsedItem(
                    position = items.size,
                    uri = image.uri,
                    type = ItemType.IMAGE,
                    displayName = DisplayNames.pretty(image.name),
                    captionUri = captions[key]?.uri,
                    pairedAudioUri = sound?.uri,
                )
            }
            audio.filter { DisplayNames.baseName(it.name).lowercase() !in pairedKeys }.forEach { track ->
                items += audioItem(items.size, track)
            }
            return ParsedFolder(FolderType.PHOTO_ALBUM, items, cover?.uri ?: images.first().uri, hasSubfolders)
        }

        if (audio.isNotEmpty()) {
            val items = audio.mapIndexed { index, track -> audioItem(index, track) }
            return ParsedFolder(FolderType.AUDIO, items, cover?.uri, hasSubfolders)
        }

        return ParsedFolder(FolderType.EMPTY, emptyList(), cover?.uri, hasSubfolders)
    }

    private fun audioItem(position: Int, file: FileEntry) = ParsedItem(
        position = position,
        uri = file.uri,
        type = ItemType.AUDIO,
        displayName = DisplayNames.pretty(file.name),
        captionUri = null,
        pairedAudioUri = null,
    )

    private fun isHidden(name: String) = name.startsWith(".")
}
