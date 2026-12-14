package app.stillwater.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        AppIntention::class, IntentionDay::class, PresentSession::class, ScheduledSession::class,
        ScheduleRun::class, DailyStreakRecord::class, XpEvent::class, FocusGroup::class, UsageDay::class, UsageDayApp::class,
    ],
    version = 2,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class StillwaterDatabase : RoomDatabase() {
    abstract fun intentions(): IntentionDao
    abstract fun sessions(): SessionDao
    abstract fun schedules(): ScheduleDao
    abstract fun progress(): ProgressDao
    abstract fun focusGroups(): FocusGroupDao
    abstract fun usageHistory(): UsageHistoryDao
}

/** Version 1 to 2: adds the saved screen-time history. Nothing existing is touched. */
val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `usage_days` (`date` TEXT NOT NULL, `totalMs` INTEGER NOT NULL, `pickups` INTEGER NOT NULL, `capturedAt` INTEGER NOT NULL, PRIMARY KEY(`date`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `usage_day_apps` (`date` TEXT NOT NULL, `pkg` TEXT NOT NULL, `ms` INTEGER NOT NULL, PRIMARY KEY(`date`, `pkg`))")
    }
}
