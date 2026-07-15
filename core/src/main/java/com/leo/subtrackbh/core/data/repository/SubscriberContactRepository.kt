package com.leo.subtrackbh.core.data.repository

import com.leo.subtrackbh.core.util.ValidationUtils
import com.leo.subtrackbh.core.data.local.dao.SubscriberContactDao
import com.leo.subtrackbh.core.data.local.entity.SubscriberContactEntity
import kotlinx.coroutines.flow.Flow

class SubscriberContactRepository(
    private val dao: SubscriberContactDao
) {
    fun observeBySubscriber(subscriberId: Long): Flow<List<SubscriberContactEntity>> =
        dao.observeBySubscriber(subscriberId)

    suspend fun getAllContacts(): List<SubscriberContactEntity> = dao.getAll()

    suspend fun addContact(
        subscriberId: Long,
        displayName: String,
        rawPhone: String,
        label: String,
        isPrimary: Boolean = false
    ): Long {
        val normalized = ValidationUtils.normalizeZambianPhone(rawPhone)
        require(ValidationUtils.isUsablePhone(normalized)) { "Enter a usable phone number" }
        return dao.insert(
            SubscriberContactEntity(
                subscriberId = subscriberId,
                displayName = displayName.trim(),
                phoneNumber = rawPhone.trim(),
                normalizedPhone = normalized,
                label = label.trim().ifBlank { "Other" },
                isPrimary = isPrimary
            )
        )
    }

    suspend fun update(contact: SubscriberContactEntity) =
        dao.update(contact.copy(updatedAt = System.currentTimeMillis()))

    suspend fun importContact(contact: SubscriberContactEntity): Long =
        dao.insert(contact)

    suspend fun delete(contact: SubscriberContactEntity) =
        dao.delete(contact)
}
