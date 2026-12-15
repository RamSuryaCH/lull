package app.stillwater.domain

/**
 * Rules for a TIMED_OPENS intention: up to `limit` opens a day, each lasting `minutesPerOpen` minutes.
 * An open is started only by an explicit tap on the shield, never by the app merely coming to the front.
 */
object TimedOpens {
    const val OPENS_MAX = 30
    const val MINUTES_MAX = 60
    const val DEFAULT_OPENS = 5
    const val DEFAULT_MINUTES = 10

    fun windowMs(minutesPerOpen: Int): Long = minutesPerOpen.coerceIn(1, MINUTES_MAX) * 60_000L

    /**
     * True while an open is running. The window must also have started no later than [now]: if the clock
     * is set back before the open began, the open ends instead of stretching (it cannot be gamed longer).
     */
    fun isOpen(openUntil: Long, minutesPerOpen: Int, now: Long): Boolean =
        openUntil > 0 && now < openUntil && now >= openUntil - windowMs(minutesPerOpen)

    /** "1 minute", "10 minutes". */
    fun minutesText(minutes: Int): String = "$minutes minute${if (minutes == 1) "" else "s"}"

    fun opensLeft(limit: Int, opens: Int): Int = (limit - opens).coerceAtLeast(0)

    /** The shield says "Time's up" (rather than asking fresh) when an open ended in the last few minutes. */
    fun justEnded(openUntil: Long, now: Long, withinMs: Long = 5 * 60_000L): Boolean =
        openUntil > 0 && now >= openUntil && now - openUntil < withinMs
}
