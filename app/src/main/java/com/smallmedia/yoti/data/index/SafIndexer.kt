package com.smallmedia.yoti.data.index

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import com.smallmedia.yoti.data.db.ContentKind
import com.smallmedia.yoti.data.db.FolderDao
import com.smallmedia.yoti.data.db.FolderEntity
import com.smallmedia.yoti.data.db.FolderType
import com.smallmedia.yoti.data.db.MediaItemEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class IndexResult(val folders: Int, val items: Int, val emptyFolders: Int)

/**
 * Reads the media root picked with ACTION_OPEN_DOCUMENT_TREE into Room.
 * Uses one DocumentsContract query per folder (not DocumentFile, which makes an IPC call
 * per name or type lookup), so card taps only ever read Room.
 */
class SafIndexer(
    private val context: Context,
    private val folderDao: FolderDao,
) {
    private data class DocEntry(val documentId: String, val name: String, val isDirectory: Boolean, val uri: Uri)

    suspend fun index(treeUri: Uri): IndexResult = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val rootId = DocumentsContract.getTreeDocumentId(treeUri)
        val now = System.currentTimeMillis()
        val folders = mutableListOf<FolderEntity>()
        val items = mutableListOf<MediaItemEntity>()

        val topLevel = listChildren(resolver, treeUri, rootId)
            .filter { it.isDirectory && !it.name.startsWith(".") }
            .sortedWith(compareBy(NaturalOrder) { it.name })

        for (dir in topLevel) {
            val children = listChildren(resolver, treeUri, dir.documentId)
            val parsed = MediaParser.parse(children.map { FileEntry(it.name, it.uri.toString(), it.isDirectory) })
            val folderId = dir.name
            val contentKind = when (parsed.type) {
                FolderType.PHOTO_ALBUM -> ContentKind.PHOTOS
                // The parent picks Story or Music when pairing (Phase 4); Story is the safe default.
                else -> ContentKind.STORY
            }
            folders += FolderEntity(
                folderId = folderId,
                documentUri = dir.uri.toString(),
                type = parsed.type,
                title = DisplayNames.pretty(dir.name, isFile = false),
                coverUri = parsed.coverUri,
                contentKind = contentKind,
                resumeEnabled = contentKind == ContentKind.STORY,
                itemCount = parsed.items.size,
                hasSubfolders = parsed.hasSubfolders,
                indexedAt = now,
            )
            parsed.items.forEach { item ->
                items += MediaItemEntity(
                    folderId = folderId,
                    position = item.position,
                    uri = item.uri,
                    type = item.type,
                    displayName = item.displayName,
                    caption = item.captionUri?.let { readCaption(resolver, Uri.parse(it)) },
                    pairedAudioUri = item.pairedAudioUri,
                )
            }
        }

        folderDao.replaceIndex(folders, items)
        IndexResult(
            folders = folders.size,
            items = items.size,
            emptyFolders = folders.count { it.type == FolderType.EMPTY },
        )
    }

    private fun listChildren(resolver: ContentResolver, treeUri: Uri, parentId: String): List<DocEntry> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        val projection = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE)
        val result = mutableListOf<DocEntry>()
        resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val name = cursor.getString(1)
                if (id != null && name != null) {
                    val isDir = cursor.getString(2) == Document.MIME_TYPE_DIR
                    result += DocEntry(id, name, isDir, DocumentsContract.buildDocumentUriUsingTree(treeUri, id))
                }
            }
        }
        return result
    }

    private fun readCaption(resolver: ContentResolver, uri: Uri): String? = try {
        resolver.openInputStream(uri)?.use { input ->
            // InputStream.readNBytes needs API 33; minSdk is 28.
            val buffer = ByteArray(MAX_CAPTION_BYTES)
            var total = 0
            while (total < buffer.size) {
                val read = input.read(buffer, total, buffer.size - total)
                if (read < 0) break
                total += read
            }
            CaptionDecoder.decode(buffer.copyOf(total))
        }
    } catch (e: Exception) {
        null
    }

    private companion object {
        const val MAX_CAPTION_BYTES = 4096
    }
}
