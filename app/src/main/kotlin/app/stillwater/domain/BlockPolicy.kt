package app.stillwater.domain

/** Pure decision function: should [pkg], now in the foreground, be covered by a shield? */
object BlockPolicy {
    fun decide(
        pkg: String,
        exempt: Set<String>,
        rules: List<BlockRule>,
        intention: IntentionStatus?,
        now: Long = 0L,
    ): ShieldDecision {
        if (pkg in exempt) return ShieldDecision.Allow
        // Sessions (explicit user commitment) take priority over intentions.
        rules.sortedBy { if (it.type == ShieldType.SESSION) 0 else 1 }.forEach { rule ->
            val blocked = when (rule.mode) {
                BlockMode.BLOCK_LIST -> pkg in rule.packages
                BlockMode.ALLOW_LIST -> pkg !in rule.packages
            }
            if (blocked) return ShieldDecision.Block(rule.type, rule.label, rule.endsAt)
        }
        if (intention != null && intention.enabled) {
            when (intention.type) {
                IntentionType.OPENS -> if (intention.opensToday > intention.limit)
                    return ShieldDecision.Block(ShieldType.INTENTION_OPENS, "${intention.limit}")
                IntentionType.TIME -> if (intention.usedMsToday >= intention.limit * 60_000L)
                    return ShieldDecision.Block(ShieldType.INTENTION_TIME, "${intention.limit}")
                // Allowed only inside an open the person chose; otherwise ask (or say none are left).
                IntentionType.TIMED_OPENS -> if (!TimedOpens.isOpen(intention.openUntil, intention.minutesPerOpen, now))
                    return ShieldDecision.Block(ShieldType.INTENTION_ASK, "${intention.limit}")
            }
        }
        return ShieldDecision.Allow
    }
}
