package app.stillwater.domain

/**
 * When the optional app lock should cover Lull. Pure, so it is unit-tested (AppLockPolicyTest).
 * Times are elapsed-realtime milliseconds, which changing the phone's clock can't move.
 */
object AppLockPolicy {
    /** Leaving Lull for less than this (a quick look at another app) doesn't lock it again. */
    const val GRACE_MS = 60_000L

    /**
     * @param everUnlocked whether the user has unlocked Lull since the process started
     * @param backgroundedAt when Lull last went to the background while unlocked, or null if it hasn't since
     */
    fun shouldLock(enabled: Boolean, everUnlocked: Boolean, backgroundedAt: Long?, now: Long, graceMs: Long = GRACE_MS): Boolean = when {
        !enabled -> false
        !everUnlocked -> true                       // a fresh start always asks
        backgroundedAt == null -> false             // still in front (rotation, a dialog)
        now < backgroundedAt -> true                // elapsed time went backwards: treat as a reboot
        else -> now - backgroundedAt >= graceMs
    }
}
