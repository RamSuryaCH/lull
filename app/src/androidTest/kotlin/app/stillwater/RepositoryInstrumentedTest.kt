package app.stillwater

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.stillwater.data.TimeProvider
import app.stillwater.data.db.StillwaterDatabase
import app.stillwater.data.prefs.dataStore
import androidx.datastore.preferences.core.edit
import app.stillwater.data.repo.FocusGroupRepository
import app.stillwater.data.repo.IntentionRepository
import app.stillwater.data.usage.UsageRepository
import app.stillwater.domain.IntentionType
import app.stillwater.data.repo.ScheduleRepository
import app.stillwater.data.repo.SessionRepository
import app.stillwater.data.repo.StartResult
import app.stillwater.domain.BlockMode
import app.stillwater.domain.SessionState
import app.stillwater.domain.Weekdays
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** A clock the test can move forward. */
private class MutableClock(start: Long) : Clock() {
    val now = AtomicLong(start)
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId?): Clock = this
    override fun instant(): Instant = Instant.ofEpochMilli(now.get())
}

@RunWith(AndroidJUnit4::class)
class RepositoryInstrumentedTest {
    private lateinit var db: StillwaterDatabase
    private lateinit var clock: MutableClock
    private lateinit var time: TimeProvider
    private lateinit var sessions: SessionRepository
    private lateinit var schedules: ScheduleRepository
    private lateinit var intentions: IntentionRepository
    private lateinit var store: app.stillwater.data.prefs.SettingsStore

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, StillwaterDatabase::class.java).allowMainThreadQueries().build()
        clock = MutableClock(1_750_000_000_000L) // 2025-06-15 (Sunday) UTC
        time = TimeProvider(clock)
        store = app.stillwater.data.prefs.SettingsStore(ctx)
        runBlocking { store.clearAll() }   // DataStore survives between tests; start each one clean
        sessions = SessionRepository(db.sessions(), db.progress(), time, store)
        schedules = ScheduleRepository(db.schedules(), db.progress(), time, store)
        intentions = IntentionRepository(db.intentions(), UsageRepository(ctx, time), time, store)
    }

    @After fun tearDown() = db.close()

    /** LULL-SEC-005: values an older build saved for the retired "About you" fields are erased. */
    @Test fun retiredPersonalFieldsAreErased() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val age = androidx.datastore.preferences.core.stringPreferencesKey("age_bracket")
        val estimate = androidx.datastore.preferences.core.intPreferencesKey("estimate_min")
        ctx.dataStore.edit { it[age] = "25-34"; it[estimate] = 240 }
        store.dropRetiredFields()
        val p = ctx.dataStore.data.first()
        assertNull(p[age]); assertNull(p[estimate])
    }

    @Test fun sessionCompletesAndAwardsXpExactlyOnce() = runBlocking {
        val r = sessions.start("Deep work", 25, false, BlockMode.BLOCK_LIST, listOf("a.b"))
        assertTrue(r is StartResult.Started)
        assertNull(sessions.settleDue())                       // not due yet
        clock.now.addAndGet(25 * 60_000L)
        val done = sessions.settleDue()
        assertNotNull(done); assertEquals(SessionState.COMPLETED, done!!.state); assertEquals(25, done.xpAwarded)
        assertNull(sessions.settleDue())                       // idempotent
        assertEquals(25, db.progress().observeTotalXp().first())
    }

    @Test fun beastModeCannotBeEndedEarlyAndPaysNoBonus() = runBlocking {
        sessions.start("Beast", 20, true, BlockMode.ALLOW_LIST, emptyList())
        assertFalse(sessions.giveUp())
        assertNotNull(sessions.activeNow())
        clock.now.addAndGet(20 * 60_000L)
        assertEquals(20, sessions.settleDue()!!.xpAwarded)
    }

    @Test fun normalSessionCanGiveUpWithoutXp() = runBlocking {
        sessions.start("x", 10, false, BlockMode.BLOCK_LIST, listOf("a"))
        assertTrue(sessions.giveUp())
        assertNull(sessions.activeNow())
        assertEquals(0, db.progress().observeTotalXp().first())
    }

    @Test fun cannotStartSecondSessionOrInvalidOnes() = runBlocking {
        assertEquals(StartResult.InvalidDuration, sessions.start("x", 0, false, BlockMode.BLOCK_LIST, listOf("a")))
        assertEquals(StartResult.NothingSelected, sessions.start("x", 5, false, BlockMode.BLOCK_LIST, emptyList()))
        sessions.start("x", 5, false, BlockMode.BLOCK_LIST, listOf("a"))
        assertEquals(StartResult.AlreadyActive, sessions.start("y", 5, false, BlockMode.BLOCK_LIST, listOf("a")))
    }

    @Test fun scheduleRunsAreRecordedOncePerWindow() = runBlocking {
        val s = schedules.save(null, "Evening", "🌙", 20 * 60, 21 * 60, Weekdays.ALL, BlockMode.BLOCK_LIST, listOf("a"))!!
        assertTrue(schedules.settleDue().isEmpty())            // nothing finished since creation
        clock.now.addAndGet(2 * 86_400_000L)                    // two days later
        val first = schedules.settleDue()
        assertTrue(first.isNotEmpty())
        assertTrue(first.all { it.schedule.id == s.id && it.xp == 60 })
        assertTrue(schedules.settleDue().isEmpty())            // no double counting
        assertEquals(first.size * 60, db.progress().observeTotalXp().first())
    }

    @Test fun extendingAddsTimeAndXpFollowsNewDuration() = runBlocking {
        sessions.start("x", 10, false, BlockMode.BLOCK_LIST, listOf("a"))
        assertTrue(sessions.extend(15))
        assertFalse(sessions.extend(0))
        assertFalse(sessions.extend(24 * 60))                  // would exceed 24h
        clock.now.addAndGet(25 * 60_000L)
        assertEquals(25, sessions.settleDue()!!.xpAwarded)
        assertFalse(sessions.extend(5))                        // nothing running any more
    }

    @Test fun focusGroupsRoundTrip() = runBlocking {
        val repo = FocusGroupRepository(db.focusGroups(), time)
        val g = repo.save(null, "  Social ", "💬", listOf("a", "b", "a"))
        assertEquals("Social", g.name); assertEquals(listOf("a", "b"), g.packages)
        repo.save(g.id, "Social+", "💬", listOf("c"))
        assertEquals(listOf("c"), repo.get(g.id)!!.packages)
        repo.delete(g.id)
        assertNull(repo.get(g.id))
    }

    @Test fun intentionPauseSecondsAreStoredAndClamped() = runBlocking {
        val dao = db.intentions()
        val i = app.stillwater.data.db.AppIntention("id", "p.k", "App", IntentionType.OPENS, 3, createdAt = 0, pauseSeconds = 10)
        dao.upsert(i)
        assertEquals(10, dao.byPackage("p.k")!!.pauseSeconds)
    }

    @Test fun lockBlocksLooseningButAllowsTightening() = runBlocking {
        val i = intentions.add("p.k", "App", IntentionType.TIME, 30)!!
        store.extendLock(clock.now.get(), 24 * 3_600_000L)
        assertNull(intentions.add("p.k", "App", IntentionType.TIME, 60))              // raising the limit refused
        assertFalse(intentions.update(i.copy(limitValue = 45)))
        assertFalse(intentions.delete(i.id))
        assertTrue(intentions.update(i.copy(limitValue = 15)))                         // tightening allowed
        assertEquals(15, db.intentions().byPackage("p.k")!!.limitValue)
        assertNotNull(intentions.add("other.pkg", "Other", IntentionType.OPENS, 5))   // adding allowed
        clock.now.addAndGet(25 * 3_600_000L)                                           // lock expires
        assertTrue(intentions.delete(i.id))
    }

    @Test fun lockProtectsSchedules() = runBlocking {
        val s = schedules.save(null, "Eve", "🌙", 20 * 60, 21 * 60, Weekdays.ALL, BlockMode.BLOCK_LIST, listOf("a"))!!
        store.extendLock(clock.now.get(), 3_600_000L)
        assertFalse(schedules.setEnabled(s.id, false))
        assertTrue(schedules.setEnabled(s.id, true))
        assertFalse(schedules.delete(s.id))
        assertNull(schedules.save(s.id, "Eve2", "🌙", 20 * 60, 21 * 60, Weekdays.ALL, BlockMode.BLOCK_LIST, listOf("a")))
        clock.now.addAndGet(2 * 3_600_000L)
        assertTrue(schedules.delete(s.id))
    }

    @Test fun emergencyExitEndsBeastModeOncePerWeek() = runBlocking {
        sessions.start("b", 30, true, BlockMode.BLOCK_LIST, listOf("a"))
        assertFalse(sessions.giveUp())
        assertTrue(sessions.emergencyExit())
        assertNull(sessions.activeNow())
        sessions.start("b2", 30, true, BlockMode.BLOCK_LIST, listOf("a"))
        assertFalse(sessions.emergencyExit())                                          // already used this week
        sessions.giveUp().let { assertFalse(it) }                                      // Beast Mode still refuses a normal exit
        clock.now.addAndGet(7 * 24 * 3_600_000L + 1)
        assertNotNull(sessions.settleDue())                                            // the overdue session completes
        assertTrue(sessions.start("b3", 30, true, BlockMode.BLOCK_LIST, listOf("a")) is StartResult.Started)
        assertTrue(sessions.emergencyExit())                                           // a week later the pass is back
    }

    @Test fun timedOpenCountsOnlyWhenStartedAndEndsOnTime() = runBlocking {
        intentions.add("p.k", "App", IntentionType.TIMED_OPENS, 2, minutesPerOpen = 10)!!
        intentions.recordOpen("p.k")                                                   // coming to the front is not an open
        assertEquals(0, intentions.statusFor("p.k")!!.opensToday)
        val until = intentions.startOpen("p.k")!!
        assertEquals(clock.now.get() + 10 * 60_000L, until)
        assertEquals(until, intentions.startOpen("p.k"))                               // tapping again inside the window is free
        assertEquals(1, intentions.statusFor("p.k")!!.opensToday)
        clock.now.addAndGet(10 * 60_000L)                                              // the window ends
        assertNotNull(intentions.startOpen("p.k"))                                     // second open
        clock.now.addAndGet(10 * 60_000L)
        assertNull(intentions.startOpen("p.k"))                                        // none left today
        val s = intentions.statusFor("p.k")!!
        assertEquals(2, s.opensToday); assertEquals(10, s.minutesPerOpen)
    }

    @Test fun timedOpenValuesAreClampedAndLockRefusesLongerOpens() = runBlocking {
        val i = intentions.add("p.k", "App", IntentionType.TIMED_OPENS, 99, minutesPerOpen = 500)!!
        assertEquals(30, i.limitValue); assertEquals(60, i.minutesPerOpen)
        intentions.update(i.copy(minutesPerOpen = 10))
        store.extendLock(clock.now.get(), 24 * 3_600_000L)
        assertFalse(intentions.update(db.intentions().byPackage("p.k")!!.copy(minutesPerOpen = 20)))  // longer opens refused
        assertTrue(intentions.update(db.intentions().byPackage("p.k")!!.copy(minutesPerOpen = 5)))    // shorter allowed
        assertEquals(0, intentions.add("o.p", "Other", IntentionType.TIME, 30)!!.minutesPerOpen)     // other types store 0
    }

    @Test fun anOpenStartedBeforeMidnightRunsIntoTheNextDay() = runBlocking {
        val midnight = time.startOfDay(time.today().plusDays(1))
        clock.now.set(midnight - 2 * 60_000L)
        intentions.add("p.k", "App", IntentionType.TIMED_OPENS, 1, minutesPerOpen = 10)
        val until = intentions.startOpen("p.k")!!
        clock.now.set(midnight + 60_000L)
        assertEquals(until, intentions.statusFor("p.k")!!.openUntil)
        assertEquals(0, intentions.statusFor("p.k")!!.opensToday)                      // the new day's count starts fresh
    }
}
