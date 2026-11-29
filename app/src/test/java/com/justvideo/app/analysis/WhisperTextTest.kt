package com.justvideo.app.analysis

import com.justvideo.app.analysis.speech.TranscriptParser
import com.justvideo.app.analysis.speech.WhisperText
import org.junit.Assert.assertEquals
import org.junit.Test

// =====================================================================
// WhisperTextTest.kt
// A character split across two whisper tokens must come out whole.
// =====================================================================

class WhisperTextTest {

    @Test
    fun charactersSplitAcrossTokensAreRejoined() {
        // "don’t" where ’ (E2 80 99) is split: "don" + E2 80 | 99 + "t"
        val bytes = byteArrayOf(*"S\t0\t900\t don’t stop\nT\t0\t200\t0.9\t don".toByteArray(),
            0xE2.toByte(), 0x80.toByte(), *"\nT\t200\t400\t0.8\t".toByteArray(), 0x99.toByte(),
            *"t\nT\t400\t900\t0.9\t stop\n".toByteArray())
        val text = WhisperText.decode(bytes)
        val r = TranscriptParser.parse(text, 0)
        assertEquals(listOf("don’t", "stop"), r.words.map { it.text })
        assertEquals(400L, r.words[0].endMs)
        assertEquals("don’t stop", r.segments.single().text)
    }

    @Test
    fun brokenBytesNeverCrash() {
        val bytes = byteArrayOf(*"T\t0\t100\t1\t ".toByteArray(), 0xFF.toByte(), 0xC3.toByte())
        assertEquals(1, TranscriptParser.parse(WhisperText.decode(bytes), 0).words.size)
    }
}
