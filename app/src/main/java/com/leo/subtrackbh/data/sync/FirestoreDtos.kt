package com.leo.subtrackbh.data.sync

import com.google.firebase.firestore.FieldValue
import com.leo.subtrackbh.core.data.local.entity.PaymentEntity
import com.leo.subtrackbh.core.data.local.entity.PlanEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity

data class SubscriberFirestoreDto(
    val fullName: String,
    val phoneNumber: String,
    val roomLabel: String,
    val status: String,
    val planId: Long?,
    val nextDueDateMillis: Long?,
    val notes: String,
    val deletedAt: Long?
)

fun SubscriberEntity.toFirestoreDto() = SubscriberFirestoreDto(fullName, phoneNumber, roomLabel, status.name, planId, nextDueDateMillis, notes, deletedAt)

fun SubscriberFirestoreDto.toFirestoreMap(ownerId: String): Map<String, Any?> = mapOf(
    "fullName" to fullName, "phoneNumber" to phoneNumber, "roomLabel" to roomLabel,
    "status" to status, "planId" to planId, "nextDueDateMillis" to nextDueDateMillis,
    "notes" to notes, "ownerId" to ownerId, "deletedAt" to deletedAt,
    "updatedAt" to FieldValue.serverTimestamp()
)

data class PackageFirestoreDto(val name: String, val price: Double, val durationDays: Int, val isActive: Boolean, val deletedAt: Long?)
fun PlanEntity.toFirestoreDto() = PackageFirestoreDto(name, price, billingDurationDays, isActive, deletedAt)
fun PackageFirestoreDto.toFirestoreMap(ownerId: String): Map<String, Any?> = mapOf(
    "name" to name, "price" to price, "billingDurationDays" to durationDays,
    "isActive" to isActive, "ownerId" to ownerId, "deletedAt" to deletedAt,
    "updatedAt" to FieldValue.serverTimestamp()
)

data class PaymentFirestoreDto(
    val subscriberId: Long,
    val packageId: Long?,
    val amount: Double,
    val method: String,
    val paidAt: Long,
    val reference: String,
    val oldExpiryDateMillis: Long?,
    val newExpiryDateMillis: Long?,
    val deletedAt: Long?
)
fun PaymentEntity.toFirestoreDto() = PaymentFirestoreDto(subscriberId, packageId, amount, method.name, paidAt, reference, oldExpiryDateMillis, newExpiryDateMillis, deletedAt)
fun PaymentFirestoreDto.toFirestoreMap(ownerId: String): Map<String, Any?> = mapOf(
    "subscriberId" to subscriberId, "packageId" to packageId, "amount" to amount,
    "method" to method, "paidAt" to paidAt, "reference" to reference,
    "oldExpiryDateMillis" to oldExpiryDateMillis, "newExpiryDateMillis" to newExpiryDateMillis,
    "ownerId" to ownerId, "deletedAt" to deletedAt, "updatedAt" to FieldValue.serverTimestamp()
)
