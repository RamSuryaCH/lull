package app.stillwater.di

import android.content.Context
import androidx.room.Room
import app.stillwater.data.db.IntentionDao
import app.stillwater.data.db.StillwaterDatabase
import app.stillwater.data.db.ProgressDao
import app.stillwater.data.db.ScheduleDao
import app.stillwater.data.db.SessionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton
    fun database(@ApplicationContext c: Context): StillwaterDatabase =
        Room.databaseBuilder(c, StillwaterDatabase::class.java, "stillwater.db")
            .addMigrations(app.stillwater.data.db.MIGRATION_1_2, app.stillwater.data.db.MIGRATION_2_3)
            .build()

    @Provides fun intentionDao(db: StillwaterDatabase): IntentionDao = db.intentions()
    @Provides fun sessionDao(db: StillwaterDatabase): SessionDao = db.sessions()
    @Provides fun scheduleDao(db: StillwaterDatabase): ScheduleDao = db.schedules()
    @Provides fun progressDao(db: StillwaterDatabase): ProgressDao = db.progress()
    @Provides fun usageHistoryDao(db: StillwaterDatabase): app.stillwater.data.db.UsageHistoryDao = db.usageHistory()
    @Provides fun focusGroupDao(db: StillwaterDatabase): app.stillwater.data.db.FocusGroupDao = db.focusGroups()
    @Provides @Singleton fun pauseGate(): app.stillwater.domain.PauseGate = app.stillwater.domain.PauseGate()

    @Provides @Singleton fun clock(): Clock = Clock.systemDefaultZone()

    @Provides @Singleton @ApplicationScope
    fun appScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}
