package com.leo.subtrackbh.core.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.leo.subtrackbh.core.data.local.db.AppDatabase
import com.leo.subtrackbh.core.data.local.entity.AccountCategory
import com.leo.subtrackbh.core.data.local.entity.AccountEntity
import com.leo.subtrackbh.core.data.local.entity.BillingCycle
import com.leo.subtrackbh.core.data.local.entity.PaymentEntity
import com.leo.subtrackbh.core.data.local.entity.PlanEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AccountPostingServiceTest {
    private lateinit var db: AppDatabase

    @Before fun setUp() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        db.accountDao().insert(AccountEntity(code = AccountingRepository.AC_CASH, name = "Cash", category = AccountCategory.ASSET))
        db.accountDao().insert(AccountEntity(code = AccountingRepository.AC_RECEIVABLES, name = "Receivables", category = AccountCategory.ASSET))
        db.accountDao().insert(AccountEntity(code = AccountingRepository.AC_SUBSCRIPTION_REVENUE, name = "Revenue", category = AccountCategory.INCOME))
    }

    @After fun tearDown() { db.close() }

    @Test fun postThenVoidReconcilesPaymentReceiptInvoiceAllocationsAndJournal() = runBlocking {
        val planId = db.planDao().insert(PlanEntity(name = "Monthly", price = 100.0, billingCycle = BillingCycle.MONTHLY, billingDurationDays = 30))
        val subscriberId = db.subscriberDao().insert(SubscriberEntity(fullName = "Test", phoneNumber = "0970000000", roomLabel = "One", planId = planId))
        val plan = db.planDao().getById(planId)!!
        val service = AccountPostingService(db)
        val posted = service.postPayment(
            PaymentEntity(subscriberId = subscriberId, packageId = planId, amount = 100.0, expectedAmount = 100.0, grossExpectedAmount = 100.0, periodLabel = "Monthly"),
            plan
        )

        assertTrue(db.paymentDao().getById(posted.paymentId) != null)
        assertEquals(1, db.receiptDao().getByPayment(posted.paymentId).first().size)
        assertTrue(db.paymentAllocationDao().getBySubscriber(subscriberId).isNotEmpty())
        assertTrue(db.accountingTransactionDao().getAll().first().any { it.paymentId == posted.paymentId && !it.isReversed })

        service.voidPayment(posted.paymentId, "Incorrect amount")

        assertTrue(db.paymentDao().getById(posted.paymentId)!!.isVoided)
        assertTrue(db.receiptDao().getByPayment(posted.paymentId).first().single().isVoided)
        assertTrue(db.accountingTransactionDao().getAll().first().any { it.reversalOfTransactionId != null })
    }
}
