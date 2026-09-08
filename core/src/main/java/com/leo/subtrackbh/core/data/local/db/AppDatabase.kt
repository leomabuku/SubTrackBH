package com.leo.subtrackbh.core.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.leo.subtrackbh.core.data.local.converter.Converters
import com.leo.subtrackbh.core.data.local.dao.*
import com.leo.subtrackbh.core.data.local.entity.*

@Database(
    entities = [
        SubscriberEntity::class,
        PlanEntity::class,
        PaymentEntity::class,
        ExpenseEntity::class,
        DeviceRecordEntity::class,
        ReminderLogEntity::class,
        MessageTemplateEntity::class,
        AppSettingEntity::class,
        RoomEntity::class,
        SubscriberContactEntity::class,
        AppNotificationEntity::class,
        PushDeviceTokenEntity::class,
        SubscriptionWindowEntity::class,
        PaymentAllocationEntity::class,
        DowntimeRecordEntity::class,
        AccountEntity::class,
        AccountingTransactionEntity::class,
        InvoiceEntity::class,
        ReceiptEntity::class,
        CreditNoteEntity::class,
        DocumentCounterEntity::class,
        AuditLogEntity::class,
        DailyClosingEntity::class,
        MonthlyClosingEntity::class,
        ReconciliationSessionEntity::class,
        ReconciliationLineEntity::class,
        AssetEntity::class,
        SupportTicketEntity::class,
        PaymentIntentEntity::class,
        PaymentProviderTransactionEntity::class,
        PaymentWebhookLogEntity::class,
        SettlementEntity::class,
        ServiceEventEntity::class,
        RecordReconciliationBatchEntity::class,
        UserAccountEntity::class,
        SubscriberAccountLinkEntity::class,
        AccountDeviceEntity::class,
        ConversationEntity::class,
        ConversationMessageEntity::class,
        MessageReadStateEntity::class,
        AnnouncementEntity::class,
        OperatingPeriodEntity::class,
        NetworkDeviceEntity::class,
        RouterCommandEntity::class
    ],
    version = 14,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun subscriberDao(): SubscriberDao
    abstract fun planDao(): PlanDao
    abstract fun paymentDao(): PaymentDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun deviceRecordDao(): DeviceRecordDao
    abstract fun reminderLogDao(): ReminderLogDao
    abstract fun messageTemplateDao(): MessageTemplateDao
    abstract fun appSettingDao(): AppSettingDao
    abstract fun roomDao(): RoomDao
    abstract fun subscriberContactDao(): SubscriberContactDao
    abstract fun appNotificationDao(): AppNotificationDao
    abstract fun pushDeviceTokenDao(): PushDeviceTokenDao
    abstract fun subscriptionWindowDao(): SubscriptionWindowDao
    abstract fun paymentAllocationDao(): PaymentAllocationDao
    abstract fun downtimeRecordDao(): DowntimeRecordDao
    abstract fun accountDao(): AccountDao
    abstract fun accountingTransactionDao(): AccountingTransactionDao
    abstract fun invoiceDao(): InvoiceDao
    abstract fun receiptDao(): ReceiptDao
    abstract fun creditNoteDao(): CreditNoteDao
    abstract fun documentCounterDao(): DocumentCounterDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun closingDao(): ClosingDao
    abstract fun reconciliationDao(): ReconciliationDao
    abstract fun assetDao(): AssetDao
    abstract fun supportTicketDao(): SupportTicketDao
    abstract fun paymentIntegrationDao(): PaymentIntegrationDao
    abstract fun serviceEventDao(): ServiceEventDao
    abstract fun recordReconciliationBatchDao(): RecordReconciliationBatchDao
    abstract fun platformV2Dao(): PlatformV2Dao
}
