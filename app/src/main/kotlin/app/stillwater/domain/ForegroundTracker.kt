package app.stillwater.domain

/**
 * Follows which app is in the foreground from a stream of usage events and reports
 * genuine "opens" (a different app coming forward; quick bounces back are ignored).
 */
class ForegroundTracker(private val reopenDebounceMs: Long = 10_000L) {
    private val resumed = LinkedHashMap<String, String>() // activity key -> pkg, insertion = recency
    private val lastLeft = HashMap<String, Long>()
    var current: String? = null
        private set

    data class Result(val opened: List<String>, val current: String?)

    fun consume(events: List<UsageEv>): Result {
        val opened = ArrayList<String>()
        for (e in events.sortedBy { it.time }) {
            val key = e.pkg + "/" + (e.cls ?: "")
            when (e.type) {
                UsageEv.RESUMED -> {
                    val before = current
                    resumed.remove(key)
                    resumed[key] = e.pkg
                    current = e.pkg
                    if (before != e.pkg) {
                        val left = lastLeft[e.pkg]
                        if (left == null || e.time - left > reopenDebounceMs) opened.add(e.pkg)
                    }
                }
                UsageEv.PAUSED, UsageEv.STOPPED -> {
                    if (resumed.remove(key) != null) {
                        val now = resumed.values.lastOrNull()
                        if (now != current) current?.let { lastLeft[it] = e.time }
                        current = now
                    }
                }
                UsageEv.SCREEN_NON_INTERACTIVE -> {
                    current?.let { lastLeft[it] = e.time }
                    resumed.clear(); current = null
                }
            }
        }
        return Result(opened, current)
    }
}
