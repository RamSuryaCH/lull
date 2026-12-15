package app.stillwater

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.stillwater.data.db.MIGRATION_1_2
import app.stillwater.data.db.MIGRATION_2_3
import app.stillwater.data.db.StillwaterDatabase
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Upgrading keeps every existing limit and day count; the new timed-open columns start at 0 (off). */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val name = "migration-test.db"

    @get:Rule val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), StillwaterDatabase::class.java)

    @Test fun version2To3KeepsDataAndAddsTimedOpens() {
        helper.createDatabase(name, 2).apply {
            execSQL("INSERT INTO app_intentions (id, packageName, appName, type, limitValue, enabled, streak, bestStreak, createdAt, pauseSeconds) VALUES ('i1', 'p.k', 'App', 'OPENS', 5, 1, 2, 3, 100, 10)")
            execSQL("INSERT INTO intention_days (intentionId, date, opens, blocks) VALUES ('i1', '2026-12-14', 4, 1)")
            close()
        }
        val db = helper.runMigrationsAndValidate(name, 3, true, MIGRATION_2_3)
        db.query("SELECT type, limitValue, pauseSeconds, minutesPerOpen FROM app_intentions WHERE id = 'i1'").use {
            it.moveToFirst()
            assertEquals("OPENS", it.getString(0)); assertEquals(5, it.getInt(1)); assertEquals(10, it.getInt(2)); assertEquals(0, it.getInt(3))
        }
        db.query("SELECT opens, blocks, openUntil FROM intention_days WHERE intentionId = 'i1'").use {
            it.moveToFirst()
            assertEquals(4, it.getInt(0)); assertEquals(1, it.getInt(1)); assertEquals(0L, it.getLong(2))
        }
    }

    @Test fun version1UpgradesAllTheWay() {
        helper.createDatabase(name, 1).close()
        helper.runMigrationsAndValidate(name, 3, true, MIGRATION_1_2, MIGRATION_2_3).close()
    }
}
