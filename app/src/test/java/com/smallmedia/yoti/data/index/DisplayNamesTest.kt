package com.smallmedia.yoti.data.index

import org.junit.Assert.assertEquals
import org.junit.Test

class DisplayNamesTest {
    @Test
    fun stripsNumberPrefixAndExtension() {
        assertEquals("Mama", DisplayNames.pretty("01_Mama.jpg"))
        assertEquals("Opa en Oma", DisplayNames.pretty("02 - Opa en Oma.jpg"))
    }

    @Test
    fun folderNamesKeepDotsAndTurnUnderscoresIntoSpaces() {
        assertEquals("Nijntje Verhaaltjes", DisplayNames.pretty("Nijntje_Verhaaltjes", isFile = false))
    }

    @Test
    fun keepsNameThatIsOnlyANumber() {
        assertEquals("01", DisplayNames.pretty("01.mp3"))
    }

    @Test
    fun nowPlayingShowsTheSongName() {
        val song = DisplayNames.pretty("Hoor Wind Waait Door de Bomen.mp3")
        assertEquals("Hoor Wind Waait Door de Bomen", DisplayNames.nowPlaying(song, "Sinterklaas Liedjes"))
    }

    @Test
    fun nowPlayingFallsBackToFolderForNumbersOrNothing() {
        assertEquals("Nijntje Verhaaltjes", DisplayNames.nowPlaying("01", "Nijntje Verhaaltjes"))
        assertEquals("Nijntje Verhaaltjes", DisplayNames.nowPlaying(null, "Nijntje Verhaaltjes"))
        assertEquals("Nijntje Verhaaltjes", DisplayNames.nowPlaying("  ", "Nijntje Verhaaltjes"))
    }

    @Test
    fun extensionIsLowercase() {
        assertEquals("jpg", DisplayNames.extension("KOE.JPG"))
        assertEquals("", DisplayNames.extension(".hidden"))
    }
}
