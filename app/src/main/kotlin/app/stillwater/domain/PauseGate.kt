package app.stillwater.domain

/**
 * Remembers which apps the user has already consciously chosen to open, so the mindful pause
 * is shown once per visit rather than on every screen change.
 */
class PauseGate(private val graceMs: Long = 5 * 60_000L) {
    private val allowedUntil = HashMap<String, Long>()

    @Synchronized fun needsPause(pkg: String, pauseSeconds: Int, now: Long): Boolean =
        pauseSeconds > 0 && (allowedUntil[pkg] ?: 0L) <= now

    @Synchronized fun allow(pkg: String, now: Long) { allowedUntil[pkg] = now + graceMs }
    @Synchronized fun clear() = allowedUntil.clear()
}
