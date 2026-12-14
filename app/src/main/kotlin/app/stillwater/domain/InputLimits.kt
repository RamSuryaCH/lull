package app.stillwater.domain

/**
 * Input validation at the boundary for every piece of user-typed text Lull stores (LULL-SEC-016).
 * Names are shown on the block screen, in notifications and in exports, so they are trimmed, stripped
 * of control and invisible formatting characters (which can make text render misleadingly) and capped.
 */
object InputLimits {
    const val NAME_MAX = 40

    /** Control chars, and the Unicode bidi overrides and zero-width characters that can hide or reorder text. */
    private val unsafe = Regex("[\\p{Cc}\\u200B-\\u200F\\u202A-\\u202E\\u2066-\\u2069\\uFEFF]")

    fun name(raw: String, fallback: String): String {
        val clean = raw.replace(unsafe, "").replace(Regex("\\s+"), " ").trim()
        val capped = if (clean.codePointCount(0, clean.length) > NAME_MAX) {
            clean.substring(0, clean.offsetByCodePoints(0, NAME_MAX)).trimEnd()
        } else clean
        return capped.ifEmpty { fallback }
    }
}
