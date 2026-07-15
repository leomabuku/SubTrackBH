package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "document_counters",
    indices = [
        Index(value = ["documentType", "year"], unique = true)
    ]
)
data class DocumentCounterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentType: DocumentNumberType,
    val year: Int,
    val nextSequence: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

enum class DocumentNumberType {
    INV,
    RCT,
    EXP,
    CRN,
    TXN,
    REV
}
