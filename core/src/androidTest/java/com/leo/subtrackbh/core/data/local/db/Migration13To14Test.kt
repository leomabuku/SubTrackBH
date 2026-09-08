package com.leo.subtrackbh.core.data.local.db

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Migration13To14Test {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test
    fun platformTablesAreAddedWithoutChangingFinancialHistory() {
        helper.createDatabase(TEST_DB, 13).apply {
            execSQL("INSERT INTO rooms (id,label,isActive,remoteId,ownerId,syncStatus,lastSyncedAt,deletedAt,createdAt,updatedAt) VALUES (1,'A1',1,NULL,NULL,'SYNCED',NULL,NULL,1,1)")
            close()
        }
        val db = helper.runMigrationsAndValidate(TEST_DB, 14, true, DatabaseMigrations.MIGRATION_13_14)
        db.query("SELECT COUNT(*) FROM rooms").use { cursor -> cursor.moveToFirst(); assertEquals(1, cursor.getInt(0)) }
        db.query("SELECT name FROM sqlite_master WHERE type='table' AND name IN ('operating_periods','account_devices','conversations','network_devices','router_commands')").use { cursor ->
            assertTrue(cursor.count == 5)
        }
        db.close()
    }

    companion object { private const val TEST_DB = "migration-13-14" }
}
