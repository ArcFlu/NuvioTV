package com.nuvio.tv.ui.screens.player

import android.text.SpannableStringBuilder
import android.text.Spanned
import androidx.media3.common.text.Cue
import java.nio.charset.Charset

/**
 * Sanitizes common character encoding artifacts where UTF-8 subtitle text was interpreted as
 * Windows-1252 or ISO-8859-1 text (for example, `â™ª` instead of `♪`).
 */
internal object SubtitleMojibakeSanitizer {

    private val cp1252 = Charset.forName("windows-1252")

    // A UTF-8 sequence read back as Windows-1252: a lead byte, then the continuation bytes
    // (0x80-0xBF) as Windows-1252 shows them. Two-byte sequences are limited to the Â/Ã leads
    // so that real accented text followed by punctuation is left alone.
    private val continuation: String = (0x80..0xBF).joinToString("") { byte ->
        val decoded = String(byteArrayOf(byte.toByte()), cp1252)[0]
        // Bytes Windows-1252 leaves undefined come through as the matching control character.
        "\\u%04X".format(if (decoded == '\uFFFD') byte else decoded.code)
    }
    private val doubleEncoded = Regex(
        "[ÂÃ][$continuation]|[à-ï][$continuation]{2}|[ð-ô][$continuation]{3}"
    )

    // Longer patterns must precede their shorter fallback prefixes.
    private val replacements = listOf(
        "â™ª" to "♪",
        "â™«" to "♫",
        "â€™" to "’",
        "â€˜" to "‘",
        "â€œ" to "“",
        "â€\u009D" to "”",
        "â€\u009C" to "“",
        "â€\u0098" to "‘",
        "â€\u0099" to "’",
        "â€“" to "–",
        "â€”" to "—",
        "â€¦" to "…",
        "\u00C2\u00A0" to " ",
        "Â¿" to "¿",
        "Â¡" to "¡",
        "Â«" to "«",
        "Â»" to "»",
        "Â " to " ",
        "â™" to "♪",
        "â€" to "”",
        "\uFFFD" to ""
    )

    fun sanitizeCue(cue: Cue): Cue {
        val text = cue.text ?: return cue
        val sanitized = sanitize(text)
        if (sanitized === text || sanitized.contentEquals(text)) return cue
        return cue.buildUpon().setText(sanitized).build()
    }

    fun sanitize(text: CharSequence): CharSequence {
        if (!hasPotentialMojibake(text)) return text

        if (text is Spanned) {
            val builder = SpannableStringBuilder(text)
            var modified = false
            // Back to front, so earlier match positions stay valid.
            for (match in doubleEncoded.findAll(builder.toString()).toList().asReversed()) {
                val repaired = decode(match.value) ?: continue
                builder.replace(match.range.first, match.range.last + 1, repaired)
                modified = true
            }
            for ((pattern, replacement) in replacements) {
                var index = builder.indexOf(pattern)
                while (index != -1) {
                    builder.replace(index, index + pattern.length, replacement)
                    modified = true
                    index = builder.indexOf(pattern, index + replacement.length)
                }
            }
            return if (modified) builder else text
        }

        val original = text.toString()
        var sanitized = doubleEncoded.replace(original) { decode(it.value) ?: it.value }
        var modified = sanitized != original
        for ((pattern, replacement) in replacements) {
            if (sanitized.contains(pattern)) {
                sanitized = sanitized.replace(pattern, replacement)
                modified = true
            }
        }
        return if (modified) sanitized else text
    }

    /** The character [sequence] stood for, or null when its bytes are not valid UTF-8. */
    private fun decode(sequence: String): String? {
        val bytes = ByteArray(sequence.length) { i ->
            val char = sequence[i]
            if (char.code in 0x80..0x9F) char.code.toByte() else char.toString().toByteArray(cp1252)[0]
        }
        val decoded = String(bytes, Charsets.UTF_8)
        return decoded.takeUnless { '\uFFFD' in it }
    }

    private fun hasPotentialMojibake(text: CharSequence): Boolean {
        for (index in 0 until text.length) {
            val char = text[index]
            if (char == 'Â' || char == 'Ã' || char in 'à'..'ô' || char == '\uFFFD') return true
        }
        return false
    }
}
