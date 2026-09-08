package com.leo.subtrackbh.core.data.local.db

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Migration12To13Test {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    @Test
    fun legacyInactiveStateMapsToCanonicalLifecycleAndRoomId() {
        helper.createDatabase(TEST_DB, 12).apply {
            execSQL("INSERT INTO rooms (id,label,isActive,remoteId,ownerId,syncStatus,lastSyncedAt,deletedAt,createdAt,updatedAt) VALUES (7,'Jupiter',1,NULL,NULL,'SYNCED',NULL,NULL,1,1)")
            execSQL(
                """
                INSERT INTO subscribers (
                    id,fullName,phoneNumber,subscriberEmail,roomLabel,planId,status,joinDateMillis,
                    subscriptionStartDateMillis,installDateMillis,originalExpiryDateMillis,nextDueDateMillis,lastPaymentDateMillis,
                    billingDurationDays,downtimeDaysApplied,extraCreditDays,importedStatusLabel,subscriberPinHash,
                    mustChangeSubscriberPin,suspensionPausesCountdown,suspendedAtMillis,suspendedRemainingDays,notes,
                    inactiveAt,inactiveReason,archivedBy,archiveNote,deviceName,macAddress,routerUsername,routerProfile,
                    remoteId,ownerId,syncStatus,lastSyncedAt,deletedAt,createdAt,updatedAt
                ) VALUES (
                    5,'Legacy User','0970000000','legacy@example.com','Jupiter',NULL,'INACTIVE',1,
                    1,NULL,NULL,NULL,NULL,30,0,0,'','',1,0,NULL,NULL,'',100,'Moved out','Admin','Final note',
                    NULL,NULL,NULL,NULL,NULL,NULL,'SYNCED',NULL,NULL,1,1
                )
                """.trimIndent()
            )
            close()
        }

        val migrated = helper.runMigrationsAndValidate(TEST_DB, 13, true, DatabaseMigrations.MIGRATION_12_13)
        migrated.query("SELECT roomId,lifecycleStatus,accessStatus,terminationReason FROM subscribers WHERE id=5").use { cursor ->
            cursor.moveToFirst()
            assertEquals(7L, cursor.getLong(0))
            assertEquals("TERMINATED", cursor.getString(1))
            assertEquals("CONNECTED", cursor.getString(2))
            assertEquals("Moved out", cursor.getString(3))
        }
        migrated.close()
    }

    companion object { private const val TEST_DB = "migration-12-13" }
}
