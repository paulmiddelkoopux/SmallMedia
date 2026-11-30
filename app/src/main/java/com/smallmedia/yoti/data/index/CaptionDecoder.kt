package com.smallmedia.yoti.data.index

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/**
 * Captions are written on Windows, macOS or phones. Handles a UTF-8 BOM and falls back
 * to Windows-1252 when the bytes are not valid UTF-8 (Notepad "ANSI" files with é, ë).
 */
object CaptionDecoder {
    private val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())

    fun decode(bytes: ByteArray): String? {
        val body = if (bytes.size >= 3 && bytes[0] == bom[0] && bytes[1] == bom[1] && bytes[2] == bom[2]) {
            bytes.copyOfRange(3, bytes.size)
        } else {
            bytes
        }
        val text = try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(body))
                .toString()
        } catch (e: CharacterCodingException) {
            String(body, Charset.forName("windows-1252"))
        }
        return text.trim().ifEmpty { null }
    }
}
