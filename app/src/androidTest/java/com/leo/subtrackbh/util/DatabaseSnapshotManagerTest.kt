package com.leo.subtrackbh.util

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.leo.subtrackbh.core.data.local.db.AppDatabase
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseSnapshotManagerTest {
    private lateinit var database: AppDatabase

    @Before fun setup() {
        database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
    }

    @After fun close() = database.close()

    @Test fun completeSnapshotRestoresAllRowsAndVerifiesManifest() = runBlocking {
        database.subscriberDao().insert(SubscriberEntity(fullName = "Backup Example", phoneNumber = "0970000000", roomLabel = "A1"))
        val manager = DatabaseSnapshotManager(database)
        val backup = manager.export()
        val root = JSONObject(backup)

        assertEquals(DatabaseSnapshotManager.FORMAT, root.getString("format"))
        assertTrue(root.getJSONObject("manifest").getBoolean("complete"))
        assertTrue(root.getJSONObject("tables").has("record_reconciliation_batches"))

        database.openHelper.writableDatabase.execSQL("DELETE FROM subscribers")
        assertEquals(0, database.subscriberDao().getAll().size)
        manager.restore(backup)
        assertEquals("Backup Example", database.subscriberDao().getAll().single().fullName)
    }
}
