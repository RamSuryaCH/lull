package app.stillwater.data.usage

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.telecom.TelecomManager
import app.stillwater.data.TimeProvider
import app.stillwater.domain.UsageAggregator
import app.stillwater.domain.UsageEv
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppUsage(val pkg: String, val label: String, val ms: Long)
data class DayUsage(val date: LocalDate, val totalMs: Long)
data class DayDetail(
    val totalMs: Long,
    val pickups: Int,
    val perApp: List<AppUsage>,
    val hourly: LongArray,
    /** False for a saved day, which has no hour-by-hour detail. */
    val live: Boolean = true,
)

/** Reads real usage from [UsageStatsManager]; all numbers shown in the app come from here. */
@Singleton
class UsageRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val time: TimeProvider,
) {
    private val usm get() = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    private val pm get() = context.packageManager

    /** Packages excluded from screen-time totals: this app, system UI and launchers. */
    fun statsExclusions(): Set<String> {
        val set = HashSet<String>()
        set += context.packageName
        set += "com.android.systemui"
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        pm.queryIntentActivities(home, 0).forEach { set += it.activityInfo.packageName }
        return set
    }

    /** Packages a shield must never cover: the above plus Settings (so permissions stay revocable), dialer and emergency. */
    fun blockExemptions(): Set<String> {
        val set = HashSet(statsExclusions())
        set += "com.android.settings"
        runCatching {
            (context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager).defaultDialerPackage?.let { set += it }
        }
        set += "com.android.dialer"; set += "com.google.android.dialer"; set += "com.android.emergency"
        return set
    }

    /**
     * The phone's default camera app. Only the default still-image camera is resolved, never every app that can
     * "capture an image", because social apps register for that too and would slip past a block.
     */
    fun cameraPackages(): Set<String> {
        val set = HashSet<String>()
        runCatching {
            context.packageManager.resolveActivity(Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo?.packageName?.takeIf { it != "android" }?.let { set += it }
        }
        set += "com.google.android.GoogleCamera"; set += "com.android.camera2"; set += "com.android.camera"
        return set
    }

    fun events(from: Long, to: Long): List<UsageEv> {
        val out = ArrayList<UsageEv>()
        val q = runCatching { usm.queryEvents(from, to) }.getOrNull() ?: return out
        val e = UsageEvents.Event()
        while (q.hasNextEvent()) {
            q.getNextEvent(e)
            when (e.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED, UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED,
                UsageEvents.Event.SCREEN_INTERACTIVE, UsageEvents.Event.SCREEN_NON_INTERACTIVE ->
                    out += UsageEv(e.packageName ?: "", e.className, e.eventType, e.timeStamp)
            }
        }
        return out
    }

    fun label(pkg: String): String = runCatching {
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    /** Foreground milliseconds today for one package. */
    suspend fun usedTodayMs(pkg: String): Long = withContext(Dispatchers.IO) {
        val now = time.now()
        UsageAggregator.foregroundMs(events(time.startOfDay(), now), time.startOfDay(), now)[pkg] ?: 0L
    }

    suspend fun usedMs(pkg: String, day: LocalDate): Long = withContext(Dispatchers.IO) {
        val from = time.startOfDay(day); val to = minOf(time.startOfDay(day.plusDays(1)), time.now())
        UsageAggregator.foregroundMs(events(from, to), from, to)[pkg] ?: 0L
    }

    suspend fun dayDetail(day: LocalDate): DayDetail = withContext(Dispatchers.IO) {
        val from = time.startOfDay(day)
        val to = minOf(time.startOfDay(day.plusDays(1)), time.now())
        val ev = events(from, to)
        val exclude = statsExclusions()
        val per = UsageAggregator.foregroundMs(ev, from, to, exclude)
        DayDetail(
            totalMs = per.values.sum(),
            pickups = UsageAggregator.pickups(ev, from, to),
            perApp = per.entries.sortedByDescending { it.value }.map { AppUsage(it.key, label(it.key), it.value) },
            hourly = UsageAggregator.hourly(ev, from, to, exclude),
        )
    }

    suspend fun lastDays(count: Int): List<DayUsage> = withContext(Dispatchers.IO) {
        val today = time.today()
        val exclude = statsExclusions()
        (count - 1 downTo 0).map { back ->
            val d = today.minusDays(back.toLong())
            val from = time.startOfDay(d); val to = minOf(time.startOfDay(d.plusDays(1)), time.now())
            DayUsage(d, UsageAggregator.foregroundMs(events(from, to), from, to, exclude).values.sum())
        }
    }
}
