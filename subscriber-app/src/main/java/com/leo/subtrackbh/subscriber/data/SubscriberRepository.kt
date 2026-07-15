package com.leo.subtrackbh.subscriber.data

import com.leo.subtrackbh.subscriber.domain.SubscriberPhoneNormalizer
import com.leo.subtrackbh.subscriber.domain.SubscriberPinHasher
import kotlinx.coroutines.flow.Flow

class SubscriberRepository(
    private val dao: SubscriberDao
) {
    suspend fun login(phone: String, pin: String): LoginResult {
        val account = dao.accountByPhone(SubscriberPhoneNormalizer.normalize(phone))
            ?: return LoginResult.Error("No synced subscriber account found for this phone number")
        if (!SubscriberPinHasher.verify(pin, account.pinHash)) {
            return LoginResult.Error("Invalid PIN")
        }
        return if (account.mustChangePin) {
            LoginResult.MustChangePin(account.id)
        } else {
            LoginResult.Unlocked(account.id)
        }
    }

    suspend fun changePin(subscriberId: Long, newPin: String): String? {
        if (!SubscriberPinHasher.validPin(newPin)) return "PIN must be 4 to 6 digits"
        val current = dao.accountById(subscriberId) ?: return "PIN change requires the account to be available from sync"
        dao.updateAccount(current.copy(pinHash = SubscriberPinHasher.hash(newPin), mustChangePin = false))
        return null
    }

    fun observeAccount(id: Long): Flow<SubscriberAccountEntity?> = dao.observeAccount(id)
    fun observeInvoices(id: Long) = dao.observeInvoices(id)
    fun observeReceipts(id: Long) = dao.observeReceipts(id)
    fun observePayments(id: Long) = dao.observePayments(id)
    fun observeNotifications(id: Long) = dao.observeNotifications(id)
    fun observeTickets(id: Long) = dao.observeTickets(id)
    fun observePaymentIntents(id: Long) = dao.observePaymentIntents(id)

    suspend fun createTicket(subscriberId: Long, category: String, message: String): Long =
        dao.insertTicket(
            SubscriberSupportTicketEntity(
                subscriberId = subscriberId,
                category = category,
                message = message.trim()
            )
        )

    suspend fun createMockPaymentIntent(subscriberId: Long, invoiceId: Long?, amount: Double): Long =
        dao.insertPaymentIntent(
            SubscriberPaymentIntentEntity(
                subscriberId = subscriberId,
                invoiceId = invoiceId,
                amount = amount,
                checkoutReference = "MOCK-${System.currentTimeMillis()}"
            )
        )
}

sealed class LoginResult {
    data class Unlocked(val subscriberId: Long) : LoginResult()
    data class MustChangePin(val subscriberId: Long) : LoginResult()
    data class Error(val message: String) : LoginResult()
}
