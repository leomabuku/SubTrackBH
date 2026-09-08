package com.leo.subtrackbh.data.sync

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class FirestoreBackupRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    suspend fun uploadLatestBackup(ownerId: String, backupJson: String): String {
        val now = System.currentTimeMillis()
        val backupId = "BACKUP_$now"
        val document = mapOf(
            "app" to "SubTrack BH",
            "ownerId" to ownerId,
            "backupJson" to backupJson,
            "status" to "COMPLETE",
            "schemaVersion" to 2,
            "format" to "SUBTRACK_FULL_DATABASE_V2",
            "updatedAtMillis" to now,
            "recordBytes" to backupJson.toByteArray(Charsets.UTF_8).size
        )

        firestore.collection("businesses").document(ownerId).collection("backups")
            .document(backupId)
            .set(document)
            .await()

        return "Firestore backup uploaded: $backupId"
    }
}
