package com.justvideo.app.analysis.speech

import java.io.ByteArrayOutputStream

// =====================================================================
// WhisperText.kt
// Turns whisper_jni.cpp's raw BYTES into safe text for TranscriptParser.
//
// Why: whisper splits text into byte pieces ("tokens"). A character like
// ’ or é or an emoji can be split across two pieces, so a single piece is
// sometimes HALF a character. Turning half a character into text crashes
// or garbles it. So we glue the pieces of each word back together as
// bytes first, and only then decode them as UTF-8.
// Pure code, unit-tested.
// =====================================================================

object WhisperText {

    private const val TAB: Byte = 9
    private const val NL: Byte = 10

    // STEP 1: Bytes → lines → fields (still bytes).
    fun decode(bytes: ByteArray): String {
        val out = StringBuilder()
        var word: ByteArrayOutputStream? = null
        var wordT0 = ""
        var wordT1 = ""
        var wordP = 1f

        fun flush() {
            val w = word ?: return
            out.append("T\t").append(wordT0).append('\t').append(wordT1).append('\t').append(wordP).append('\t')
                .append(String(w.toByteArray(), Charsets.UTF_8)).append('\n')
            word = null
        }

        for (line in split(bytes, NL)) {
            if (line.isEmpty()) continue
            val f = split(line, TAB, limit = 5)
            when (ascii(f[0])) {
                // STEP 2: A sentence: decode its text directly (it's complete).
                "S" -> if (f.size >= 4) {
                    flush()
                    out.append("S\t").append(ascii(f[1])).append('\t').append(ascii(f[2])).append('\t')
                        .append(String(f[3], Charsets.UTF_8)).append('\n')
                }
                // STEP 3: A token: start a new word on a space/bracket, else add
                // its bytes to the current word.
                "T" -> if (f.size >= 5) {
                    val piece = f[4]
                    val startsWord = piece.isNotEmpty() && (piece[0] == ' '.code.toByte() || piece[0] == '['.code.toByte() || piece[0] == '('.code.toByte())
                    if (word == null || startsWord) {
                        flush()
                        word = ByteArrayOutputStream()
                        wordT0 = ascii(f[1]); wordP = 1f
                    }
                    word!!.write(piece)
                    wordT1 = ascii(f[2])
                    wordP = minOf(wordP, ascii(f[3]).toFloatOrNull() ?: 1f)
                }
            }
        }
        flush()
        return out.toString()
    }

    private fun ascii(b: ByteArray) = String(b, Charsets.US_ASCII)

    private fun split(b: ByteArray, sep: Byte, limit: Int = Int.MAX_VALUE): List<ByteArray> {
        val parts = mutableListOf<ByteArray>()
        var start = 0
        for (i in b.indices) {
            if (b[i] == sep && parts.size < limit - 1) {
                parts += b.copyOfRange(start, i); start = i + 1
            }
        }
        parts += b.copyOfRange(start, b.size)
        return parts
    }
}
