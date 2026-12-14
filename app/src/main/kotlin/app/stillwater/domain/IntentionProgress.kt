package app.stillwater.domain

/** Plain-language progress for an intention, shared by the UI and tests. */
object IntentionProgress {
    fun label(type: IntentionType, limit: Int, opens: Int, usedMs: Long): String = when (type) {
        IntentionType.OPENS -> when {
            opens > limit -> "$opens opens · over by ${opens - limit}"
            opens == limit -> "$opens of $limit opens · none left"
            else -> "$opens of $limit opens · ${limit - opens} left"
        }
        IntentionType.TIME -> {
            val usedMin = usedMs / 60_000
            val leftMin = limit - usedMin
            when {
                leftMin <= 0 -> "${usedMin}m used · limit reached"
                else -> "${usedMin}m used · ${leftMin}m left"
            }
        }
    }
}
