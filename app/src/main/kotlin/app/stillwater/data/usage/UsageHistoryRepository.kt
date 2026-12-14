package app.stillwater.data.usage

import androidx.room.withTransaction
import app.stillwater.data.TimeProvider
import app.stillwater.data.db.StillwaterDatabase
import app.stillwater.data.db.UsageDay
import app.stillwater.data.db.UsageDayApp
import app.stillwater.domain.HistoryDay
import app.stillwater.domain.UsageHistoryRules
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Screen time that outlives Android's own retention. Android keeps usage events for about a week; this saves each
 * day's totals as Lull sees them, so charts can reach back 30 or 90 days and beyond.
 * It only ever stores what Android actually reported. A day with no record stays "no data", never 0.
 */
@Singleton
class UsageHistoryRepository @Inject constructor(
    private val db: StillwaterDatabase,
    private val usage: UsageRepository,
    private val time: TimeProvider,
) {
    private val dao get() = db.usageHistory()
    private val lock = Mutex()
    @Volatile private var lastCapture = 0L

    /** Reads every day Android still remembers and saves it. Cheap to call often; throttled to once a minute. */
    suspend fun capture(force: Boolean = false) = lock.withLock {
        val now = time.now()
        if (!force && now - lastCapture < 60_000L) return
        lastCapture = now
        val today = time.today()
        for (back in 0..UsageHistoryRules.ANDROID_WINDOW_DAYS) {
            val date = today.minusDays(back.toLong())
            val d = usage.dayDetail(date)
            val stored = dao.day(date.toString())?.totalMs
            if (!UsageHistoryRules.shouldStore(stored, d.totalMs, d.pickups, isToday = back == 0)) continue
            db.withTransaction {
                dao.upsertDay(UsageDay(date.toString(), d.totalMs, d.pickups, now))
                dao.deleteApps(date.toString())
                dao.upsertApps(d.perApp.take(UsageHistoryRules.APPS_PER_DAY).map { UsageDayApp(date.toString(), it.pkg, it.ms) })
            }
        }
        val cutoff = today.minusDays(UsageHistoryRules.KEEP_DAYS.toLong()).toString()
        dao.pruneDays(cutoff); dao.pruneApps(cutoff)
    }

    /** [count] days ending today. Days with no record are marked unknown. */
    suspend fun days(count: Int): List<HistoryDay> {
        val today = time.today()
        val saved = dao.daysSince(today.minusDays(count.toLong() - 1).toString())
            .associate { LocalDate.parse(it.date) to (it.totalMs to it.pickups) }
        return UsageHistoryRules.layout(today, count, saved)
    }

    /** A saved day's per-app breakdown, for days Android can no longer re-read. No hourly data is kept. */
    suspend fun savedDetail(date: LocalDate): DayDetail? {
        val day = dao.day(date.toString()) ?: return null
        val apps = dao.apps(date.toString()).map { AppUsage(it.pkg, usage.label(it.pkg), it.ms) }
        return DayDetail(day.totalMs, day.pickups, apps, LongArray(24), live = false)
    }
}
