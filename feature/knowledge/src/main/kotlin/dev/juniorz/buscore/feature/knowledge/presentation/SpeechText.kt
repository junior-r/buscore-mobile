package dev.juniorz.buscore.feature.knowledge.presentation

/**
 * The first part is short so the voice starts quickly; later parts are synthesized while the
 * previous one plays. Parts stay well under the server limit (600 chars) because the server's
 * pronunciation pass makes the text longer (IRF3205 → "I R F 3 2 0 5").
 */
internal const val FIRST_PART_CHARS = 160
internal const val PART_CHARS = 320

private val citation = Regex("""\s*\[\d+(?:\s*[,–-]\s*\d+)*]""")
private val markdown = Regex("""[*_`#>]+""")
private val sentenceEnd = Regex("""(?<=[.!?;:])\s+""")

/** Text as it should be spoken: no citation markers ([1], [2, 3]) and no markdown symbols. */
internal fun speakableText(text: String): String =
    text
        .replace('', ' ')
        .replace('', ' ')
        .replace(citation, "")
        .replace(markdown, " ")
        .replace(Regex("""\s+"""), " ")
        .trim()

/** Splits [text] into sentence-aligned parts for speech; never cuts a word, never drops text. */
internal fun speechParts(text: String): List<String> {
    val clean = speakableText(text)
    if (clean.isEmpty()) return emptyList()
    val parts = mutableListOf<String>()
    val current = StringBuilder()

    fun limit() = if (parts.isEmpty()) FIRST_PART_CHARS else PART_CHARS

    fun flush() {
        if (current.isNotBlank()) parts += current.toString().trim()
        current.clear()
    }
    for (sentence in clean.split(sentenceEnd)) {
        for (piece in splitLong(sentence, PART_CHARS)) {
            if (current.isNotEmpty() && current.length + 1 + piece.length > limit()) flush()
            if (current.isNotEmpty()) current.append(' ')
            current.append(piece)
            // A long first sentence still goes alone, so the voice starts as soon as possible.
            if (current.length >= limit()) flush()
        }
    }
    flush()
    return parts
}

/** A sentence longer than [max] is cut at commas, then at spaces. */
private fun splitLong(
    sentence: String,
    max: Int,
): List<String> {
    if (sentence.length <= max) return listOf(sentence)
    val out = mutableListOf<String>()
    val current = StringBuilder()
    for (word in sentence.split(' ')) {
        if (current.isNotEmpty() && current.length + 1 + word.length > max) {
            out += current.toString()
            current.clear()
        }
        if (current.isNotEmpty()) current.append(' ')
        current.append(word)
        if (word.endsWith(',') && current.length > max / 2) {
            out += current.toString()
            current.clear()
        }
    }
    if (current.isNotEmpty()) out += current.toString()
    return out
}
