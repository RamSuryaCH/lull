package app.stillwater.domain

/** Turns usage events into foreground milliseconds per package. */
object UsageAggregator {

    /**
     * @param events events in [from, to], any order (sorted internally)
     * @param exclude packages never counted (launchers, system UI, this app)
     */
    fun foregroundMs(events: List<UsageEv>, from: Long, to: Long, exclude: Set<String> = emptySet()): Map<String, Long> {
        val total = HashMap<String, Long>()
        val openKeys = HashMap<String, MutableSet<String>>()   // pkg -> open activity keys
        val openSince = HashMap<String, Long>()                // pkg -> start of current open span
        val seen = HashSet<String>()

        fun open(pkg: String, key: String, t: Long) {
            val set = openKeys.getOrPut(pkg) { HashSet() }
            if (set.isEmpty()) openSince[pkg] = t
            set.add(key)
        }
        fun close(pkg: String, key: String, t: Long) {
            val set = openKeys[pkg] ?: return
            if (!set.remove(key)) return
            if (set.isEmpty()) {
                val s = openSince.remove(pkg) ?: return
                total.merge(pkg, (t - s).coerceAtLeast(0), Long::plus)
            }
        }
        fun closeAll(t: Long) {
            for (pkg in openKeys.keys.toList()) {
                openKeys[pkg]?.clear()
                val s = openSince.remove(pkg) ?: continue
                total.merge(pkg, (t - s).coerceAtLeast(0), Long::plus)
            }
        }

        for (e in events.sortedBy { it.time }) {
            if (e.time < from || e.time > to) continue
            val key = e.pkg + "/" + (e.cls ?: "")
            when (e.type) {
                UsageEv.RESUMED -> { seen.add(key); open(e.pkg, key, e.time) }
                UsageEv.PAUSED -> {
                    if (seen.add(key)) { open(e.pkg, key, from) } // was already foreground when window began
                    close(e.pkg, key, e.time)
                }
                UsageEv.STOPPED -> close(e.pkg, key, e.time)
                UsageEv.SCREEN_NON_INTERACTIVE -> closeAll(e.time)
            }
        }
        closeAll(to)
        return total.filterKeys { it !in exclude }.filterValues { it > 0 }
    }

    fun pickups(events: List<UsageEv>, from: Long, to: Long): Int =
        events.count { it.type == UsageEv.SCREEN_INTERACTIVE && it.time in from..to }

    /** Foreground ms bucketed per hour-of-day offset (0..23) relative to [dayStart]. */
    fun hourly(events: List<UsageEv>, dayStart: Long, dayEnd: Long, exclude: Set<String> = emptySet()): LongArray {
        val hourMs = 3_600_000L
        val out = LongArray(24)
        for (h in 0 until 24) {
            val a = dayStart + h * hourMs
            val b = minOf(a + hourMs, dayEnd)
            if (a >= dayEnd) break
            out[h] = foregroundMs(events, a, b, exclude).values.sum()
        }
        return out
    }
}
