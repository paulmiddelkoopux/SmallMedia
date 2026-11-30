package com.smallmedia.yoti.data.index

import com.smallmedia.yoti.data.db.FolderType
import com.smallmedia.yoti.data.db.ItemType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaParserTest {
    private fun file(name: String) = FileEntry(name, "uri:$name", isDirectory = false)
    private fun dir(name: String) = FileEntry(name, "uri:$name", isDirectory = true)

    @Test
    fun audioFolderInNaturalOrder() {
        val parsed = MediaParser.parse(listOf(file("10.mp3"), file("2.mp3"), file("1.m4a")))
        assertEquals(FolderType.AUDIO, parsed.type)
        assertEquals(listOf("uri:1.m4a", "uri:2.mp3", "uri:10.mp3"), parsed.items.map { it.uri })
        assertEquals(listOf(0, 1, 2), parsed.items.map { it.position })
    }

    @Test
    fun coverImageDoesNotTurnAudioIntoAlbum() {
        val parsed = MediaParser.parse(listOf(file("cover.jpg"), file("01.mp3")))
        assertEquals(FolderType.AUDIO, parsed.type)
        assertEquals("uri:cover.jpg", parsed.coverUri)
        assertEquals(1, parsed.items.size)
    }

    @Test
    fun photoAlbumPairsCaptionsAndSoundsByName() {
        val parsed = MediaParser.parse(
            listOf(file("01_Koe.jpg"), file("01_Koe.mp3"), file("01_koe.TXT"), file("02_Paard.heic"), file("achtergrond.mp3")),
        )
        assertEquals(FolderType.PHOTO_ALBUM, parsed.type)
        val koe = parsed.items[0]
        assertEquals(ItemType.IMAGE, koe.type)
        assertEquals("Koe", koe.displayName)
        assertEquals("uri:01_koe.TXT", koe.captionUri)
        assertEquals("uri:01_Koe.mp3", koe.pairedAudioUri)
        val paard = parsed.items[1]
        assertEquals(ItemType.IMAGE, paard.type)
        assertNull(paard.pairedAudioUri)
        val background = parsed.items[2]
        assertEquals(ItemType.AUDIO, background.type)
        assertEquals("uri:achtergrond.mp3", background.uri)
        assertEquals(3, parsed.items.size)
    }

    @Test
    fun skipsJunkHiddenFilesAndFlagsSubfolders() {
        val parsed = MediaParser.parse(
            listOf(file("._01.mp3"), file(".DS_Store"), file("Thumbs.db"), file("desktop.ini"), file("01.mp3"), dir("CD2")),
        )
        assertEquals(FolderType.AUDIO, parsed.type)
        assertEquals(1, parsed.items.size)
        assertTrue(parsed.hasSubfolders)
    }

    @Test
    fun nothingPlayableIsEmpty() {
        val parsed = MediaParser.parse(listOf(file("notes.txt"), file("video.mp4")))
        assertEquals(FolderType.EMPTY, parsed.type)
        assertTrue(parsed.items.isEmpty())
    }
}
