package app.stillwater.system

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/** Runs shortly after each local midnight: settles the finished day, then queues the next run. */
@HiltWorker
class DailyResetWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val coordinator: BlockingCoordinator,
    private val history: app.stillwater.data.usage.UsageHistoryRepository,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = try {
        coordinator.refresh()
        // Just after midnight the day that ended is complete: save it now, before Android forgets any of it.
        runCatching { history.capture(force = true) }
        enqueue(applicationContext)
        Result.success()
    } catch (t: Throwable) {
        Result.retry()
    }

    companion object {
        private const val NAME = "daily-reset"
        fun enqueue(context: Context) {
            val now = ZonedDateTime.now()
            val next = now.toLocalDate().plusDays(1).atStartOfDay(now.zone).plusMinutes(1)
            val delay = Duration.between(now, next).toMillis().coerceAtLeast(60_000L)
            val req = OneTimeWorkRequestBuilder<DailyResetWorker>().setInitialDelay(delay, TimeUnit.MILLISECONDS).build()
            WorkManager.getInstance(context).enqueueUniqueWork(NAME, ExistingWorkPolicy.REPLACE, req)
        }
    }
}
