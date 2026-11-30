package com.smallmedia.yoti.data.index

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CaptionDecoderTest {
    @Test
    fun stripsUtf8Bom() {
        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "De koe zegt boe".toByteArray()
        assertEquals("De koe zegt boe", CaptionDecoder.decode(bytes))
    }

    @Test
    fun fallsBackToWindows1252() {
        // "Café" with é as a single 0xE9 byte, as Notepad's ANSI encoding writes it.
        val bytes = byteArrayOf('C'.code.toByte(), 'a'.code.toByte(), 'f'.code.toByte(), 0xE9.toByte())
        assertEquals("Café", CaptionDecoder.decode(bytes))
    }

    @Test
    fun keepsValidUtf8() {
        assertEquals("Oké", CaptionDecoder.decode("  Oké\r\n".toByteArray(Charsets.UTF_8)))
    }

    @Test
    fun blankIsNull() {
        assertNull(CaptionDecoder.decode("  \n".toByteArray()))
    }
}
