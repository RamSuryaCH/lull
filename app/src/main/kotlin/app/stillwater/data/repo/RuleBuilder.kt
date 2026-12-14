package app.stillwater.data.repo

import app.stillwater.data.db.PresentSession
import app.stillwater.data.db.ScheduledSession
import app.stillwater.domain.BlockRule
import app.stillwater.domain.ScheduleWindow
import app.stillwater.domain.SessionState
import app.stillwater.domain.ShieldType
import java.time.ZoneId

object RuleBuilder {
    fun rulesAt(now: Long, session: PresentSession?, schedules: List<ScheduledSession>, zone: ZoneId = ZoneId.systemDefault()): List<BlockRule> {
        val rules = ArrayList<BlockRule>()
        if (session != null && session.state == SessionState.ACTIVE && now < session.goalAt) {
            rules += BlockRule(ShieldType.SESSION, session.mode, session.packages.toSet(), session.name, session.goalAt)
        }
        for (s in schedules) {
            if (!s.enabled) continue
            val w = ScheduleWindow.active(s.spec(), now, zone) ?: continue
            rules += BlockRule(ShieldType.SCHEDULE, s.mode, s.packages.toSet(), s.name, w.end)
        }
        return rules
    }

    /** Next instant at which the set of active rules can change (alarm target). */
    fun nextBoundary(now: Long, session: PresentSession?, schedules: List<ScheduledSession>, zone: ZoneId = ZoneId.systemDefault()): Long? {
        val points = ArrayList<Long>()
        if (session != null && session.state == SessionState.ACTIVE && session.goalAt > now) points += session.goalAt
        for (s in schedules.filter { it.enabled }) {
            ScheduleWindow.active(s.spec(), now, zone)?.let { points += it.end }
            ScheduleWindow.next(s.spec(), now, zone)?.let { points += it.start }
        }
        return points.minOrNull()
    }
}
