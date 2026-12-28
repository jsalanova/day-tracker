package com.diaadia.app.logic

private const val MAX_EMOJI_CHARS = 32
private const val ZWJ = 0x200D
private const val VARIATION_TEXT = 0xFE0E
private const val VARIATION_EMOJI = 0xFE0F
private const val KEYCAP = 0x20E3

private fun isRegionalIndicator(cp: Int) = cp in 0x1F1E6..0x1F1FF
private fun isSkinTone(cp: Int) = cp in 0x1F3FB..0x1F3FF
private fun isTagChar(cp: Int) = cp in 0xE0020..0xE007F
private fun isCombiningMark(cp: Int): Boolean {
    val type = Character.getType(cp)
    return type == Character.NON_SPACING_MARK.toInt() ||
        type == Character.ENCLOSING_MARK.toInt() ||
        type == Character.COMBINING_SPACING_MARK.toInt()
}

private fun isExtend(cp: Int) =
    cp == VARIATION_TEXT || cp == VARIATION_EMOJI || cp == KEYCAP ||
        isSkinTone(cp) || isTagChar(cp) || isCombiningMark(cp)

/**
 * Splits [input] into extended grapheme clusters so multi-codepoint emojis
 * (ZWJ sequences like 🏃‍♀️ or 👨‍👩‍👧‍👦, skin tones, flags, keycaps) are never split mid-sequence.
 */
fun graphemeClusters(input: String): List<String> {
    if (input.isEmpty()) return emptyList()
    val clusters = ArrayList<String>()
    var i = 0
    val len = input.length
    while (i < len) {
        val start = i
        val first = input.codePointAt(i)
        i += Character.charCount(first)
        if (isRegionalIndicator(first) && i < len) {
            val next = input.codePointAt(i)
            if (isRegionalIndicator(next)) {
                i += Character.charCount(next)
            }
        }
        while (i < len) {
            val cp = input.codePointAt(i)
            if (isExtend(cp)) {
                i += Character.charCount(cp)
            } else if (cp == ZWJ && i + Character.charCount(cp) < len) {
                i += Character.charCount(cp)
                val joined = input.codePointAt(i)
                i += Character.charCount(joined)
            } else {
                break
            }
        }
        clusters.add(input.substring(start, i))
    }
    return clusters
}

/**
 * Keeps a single complete grapheme cluster for habit emojis.
 * If the user appends a new emoji onto [previous], replaces it with the newly entered grapheme.
 */
fun singleEmoji(previous: String, next: String): String {
    val trimmed = next.trim()
    if (trimmed.isEmpty()) return ""
    val clusters = graphemeClusters(trimmed)
    if (clusters.isEmpty()) return ""
    val chosen = when {
        clusters.size == 1 -> clusters[0]
        previous.isNotEmpty() && trimmed.startsWith(previous) -> clusters.last()
        previous.isNotEmpty() && trimmed.endsWith(previous) -> clusters.first()
        else -> clusters.first()
    }
    return if (chosen.length <= MAX_EMOJI_CHARS) chosen else previous
}
