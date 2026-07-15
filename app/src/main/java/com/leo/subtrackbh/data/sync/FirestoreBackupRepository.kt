package com.leo.subtrackbh.data.sync

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class FirestoreBackupRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    suspend fun uploadLatestBackup(ownerId: String, backupJson: String): String {
        val now = System.currentTimeMillis()
        val document = mapOf(
            "app" to "SubTrack BH",
            "ownerId" to ownerId,
            "backupJson" to backupJson,
            "updatedAtMillis" to now,
            "recordBytes" to backupJson.toByteArray(Charsets.UTF_8).size
        )

        firestore.collection("subtrack_bh_backups")
            .document(ownerId)
            .set(document)
            .await()

        return "Firestore backup uploaded"
    }
}
