package com.leo.subtrackbh.core.data.local.converter

import androidx.room.TypeConverter
import com.leo.subtrackbh.core.data.local.entity.BillingCycle
import com.leo.subtrackbh.core.data.local.entity.DeviceStatus
import com.leo.subtrackbh.core.data.local.entity.DeviceType
import com.leo.subtrackbh.core.data.local.entity.ExpenseCategory
import com.leo.subtrackbh.core.data.local.entity.ExpenseStatus
import com.leo.subtrackbh.core.data.local.entity.NotificationTargetRole
import com.leo.subtrackbh.core.data.local.entity.NotificationType
import com.leo.subtrackbh.core.data.local.entity.PaymentAllocationType
import com.leo.subtrackbh.core.data.local.entity.PaymentMethod
import com.leo.subtrackbh.core.data.local.entity.RecurrenceType
import com.leo.subtrackbh.core.data.local.entity.ReminderChannel
import com.leo.subtrackbh.core.data.local.entity.ReminderStatus
import com.leo.subtrackbh.core.data.local.entity.SubscriberStatus
import com.leo.subtrackbh.core.data.local.entity.SubscriptionWindowSource
import com.leo.subtrackbh.core.data.local.entity.SyncState
import com.leo.subtrackbh.core.data.local.entity.WindowDateStatus
import com.leo.subtrackbh.core.data.local.entity.WindowPaymentStatus

class Converters {

    @TypeConverter
    fun fromSubscriberStatus(value: SubscriberStatus): String = value.name

    @TypeConverter
    fun toSubscriberStatus(value: String): SubscriberStatus = SubscriberStatus.valueOf(value)

    @TypeConverter
    fun fromBillingCycle(value: BillingCycle): String = value.name

    @TypeConverter
    fun toBillingCycle(value: String): BillingCycle = BillingCycle.valueOf(value)

    @TypeConverter
    fun fromPaymentMethod(value: PaymentMethod): String = value.name

    @TypeConverter
    fun toPaymentMethod(value: String): PaymentMethod = PaymentMethod.valueOf(value)

    @TypeConverter
    fun fromExpenseCategory(value: ExpenseCategory): String = value.name

    @TypeConverter
    fun toExpenseCategory(value: String): ExpenseCategory = ExpenseCategory.valueOf(value)

    @TypeConverter
    fun fromDeviceType(value: DeviceType): String = value.name

    @TypeConverter
    fun toDeviceType(value: String): DeviceType = DeviceType.valueOf(value)

    @TypeConverter
    fun fromDeviceStatus(value: DeviceStatus): String = value.name

    @TypeConverter
    fun toDeviceStatus(value: String): DeviceStatus = DeviceStatus.valueOf(value)

    @TypeConverter
    fun fromReminderChannel(value: ReminderChannel): String = value.name

    @TypeConverter
    fun toReminderChannel(value: String): ReminderChannel = ReminderChannel.valueOf(value)

    @TypeConverter
    fun fromReminderStatus(value: ReminderStatus): String = value.name

    @TypeConverter
    fun toReminderStatus(value: String): ReminderStatus = ReminderStatus.valueOf(value)

    @TypeConverter
    fun fromSyncState(value: SyncState): String = value.name

    @TypeConverter
    fun toSyncState(value: String): SyncState = SyncState.valueOf(value)

    @TypeConverter
    fun fromNotificationTargetRole(value: NotificationTargetRole): String = value.name

    @TypeConverter
    fun toNotificationTargetRole(value: String): NotificationTargetRole =
        NotificationTargetRole.valueOf(value)

    @TypeConverter
    fun fromNotificationType(value: NotificationType): String = value.name

    @TypeConverter
    fun toNotificationType(value: String): NotificationType =
        NotificationType.valueOf(value)

    @TypeConverter
    fun fromWindowPaymentStatus(value: WindowPaymentStatus): String = value.name

    @TypeConverter
    fun toWindowPaymentStatus(value: String): WindowPaymentStatus =
        WindowPaymentStatus.valueOf(value)

    @TypeConverter
    fun fromWindowDateStatus(value: WindowDateStatus): String = value.name

    @TypeConverter
    fun toWindowDateStatus(value: String): WindowDateStatus =
        WindowDateStatus.valueOf(value)

    @TypeConverter
    fun fromSubscriptionWindowSource(value: SubscriptionWindowSource): String = value.name

    @TypeConverter
    fun toSubscriptionWindowSource(value: String): SubscriptionWindowSource =
        SubscriptionWindowSource.valueOf(value)

    @TypeConverter
    fun fromPaymentAllocationType(value: PaymentAllocationType): String = value.name

    @TypeConverter
    fun toPaymentAllocationType(value: String): PaymentAllocationType =
        PaymentAllocationType.valueOf(value)

    @TypeConverter
    fun fromAccountCategory(value: com.leo.subtrackbh.core.data.local.entity.AccountCategory): String = value.name

    @TypeConverter
    fun toAccountCategory(value: String): com.leo.subtrackbh.core.data.local.entity.AccountCategory =
        com.leo.subtrackbh.core.data.local.entity.AccountCategory.valueOf(value)

    @TypeConverter
    fun fromAccountingTransactionType(value: com.leo.subtrackbh.core.data.local.entity.AccountingTransactionType): String = value.name

    @TypeConverter
    fun toAccountingTransactionType(value: String): com.leo.subtrackbh.core.data.local.entity.AccountingTransactionType =
        com.leo.subtrackbh.core.data.local.entity.AccountingTransactionType.valueOf(value)

    @TypeConverter
    fun fromInvoiceStatus(value: com.leo.subtrackbh.core.data.local.entity.InvoiceStatus): String = value.name

    @TypeConverter
    fun toInvoiceStatus(value: String): com.leo.subtrackbh.core.data.local.entity.InvoiceStatus =
        com.leo.subtrackbh.core.data.local.entity.InvoiceStatus.valueOf(value)

    @TypeConverter
    fun fromCreditNoteSource(value: com.leo.subtrackbh.core.data.local.entity.CreditNoteSource): String = value.name

    @TypeConverter
    fun toCreditNoteSource(value: String): com.leo.subtrackbh.core.data.local.entity.CreditNoteSource =
        com.leo.subtrackbh.core.data.local.entity.CreditNoteSource.valueOf(value)

    @TypeConverter
    fun fromDocumentNumberType(value: com.leo.subtrackbh.core.data.local.entity.DocumentNumberType): String = value.name

    @TypeConverter
    fun toDocumentNumberType(value: String): com.leo.subtrackbh.core.data.local.entity.DocumentNumberType =
        com.leo.subtrackbh.core.data.local.entity.DocumentNumberType.valueOf(value)

    @TypeConverter
    fun fromAuditActorType(value: com.leo.subtrackbh.core.data.local.entity.AuditActorType): String = value.name

    @TypeConverter
    fun toAuditActorType(value: String): com.leo.subtrackbh.core.data.local.entity.AuditActorType =
        com.leo.subtrackbh.core.data.local.entity.AuditActorType.valueOf(value)

    @TypeConverter
    fun fromClosingStatus(value: com.leo.subtrackbh.core.data.local.entity.ClosingStatus): String = value.name

    @TypeConverter
    fun toClosingStatus(value: String): com.leo.subtrackbh.core.data.local.entity.ClosingStatus =
        com.leo.subtrackbh.core.data.local.entity.ClosingStatus.valueOf(value)

    @TypeConverter
    fun fromReconciliationStatus(value: com.leo.subtrackbh.core.data.local.entity.ReconciliationStatus): String = value.name

    @TypeConverter
    fun toReconciliationStatus(value: String): com.leo.subtrackbh.core.data.local.entity.ReconciliationStatus =
        com.leo.subtrackbh.core.data.local.entity.ReconciliationStatus.valueOf(value)

    @TypeConverter
    fun fromAssetStatus(value: com.leo.subtrackbh.core.data.local.entity.AssetStatus): String = value.name

    @TypeConverter
    fun toAssetStatus(value: String): com.leo.subtrackbh.core.data.local.entity.AssetStatus =
        com.leo.subtrackbh.core.data.local.entity.AssetStatus.valueOf(value)

    @TypeConverter
    fun fromSupportTicketCategory(value: com.leo.subtrackbh.core.data.local.entity.SupportTicketCategory): String = value.name

    @TypeConverter
    fun toSupportTicketCategory(value: String): com.leo.subtrackbh.core.data.local.entity.SupportTicketCategory =
        com.leo.subtrackbh.core.data.local.entity.SupportTicketCategory.valueOf(value)

    @TypeConverter
    fun fromSupportTicketPriority(value: com.leo.subtrackbh.core.data.local.entity.SupportTicketPriority): String = value.name

    @TypeConverter
    fun toSupportTicketPriority(value: String): com.leo.subtrackbh.core.data.local.entity.SupportTicketPriority =
        com.leo.subtrackbh.core.data.local.entity.SupportTicketPriority.valueOf(value)

    @TypeConverter
    fun fromSupportTicketStatus(value: com.leo.subtrackbh.core.data.local.entity.SupportTicketStatus): String = value.name

    @TypeConverter
    fun toSupportTicketStatus(value: String): com.leo.subtrackbh.core.data.local.entity.SupportTicketStatus =
        com.leo.subtrackbh.core.data.local.entity.SupportTicketStatus.valueOf(value)

    @TypeConverter
    fun fromPaymentProvider(value: com.leo.subtrackbh.core.data.local.entity.PaymentProvider): String = value.name

    @TypeConverter
    fun toPaymentProvider(value: String): com.leo.subtrackbh.core.data.local.entity.PaymentProvider =
        com.leo.subtrackbh.core.data.local.entity.PaymentProvider.valueOf(value)

    @TypeConverter
    fun fromPaymentIntentStatus(value: com.leo.subtrackbh.core.data.local.entity.PaymentIntentStatus): String = value.name

    @TypeConverter
    fun toPaymentIntentStatus(value: String): com.leo.subtrackbh.core.data.local.entity.PaymentIntentStatus =
        com.leo.subtrackbh.core.data.local.entity.PaymentIntentStatus.valueOf(value)

    @TypeConverter
    fun fromSettlementStatus(value: com.leo.subtrackbh.core.data.local.entity.SettlementStatus): String = value.name

    @TypeConverter
    fun toSettlementStatus(value: String): com.leo.subtrackbh.core.data.local.entity.SettlementStatus =
        com.leo.subtrackbh.core.data.local.entity.SettlementStatus.valueOf(value)

    @TypeConverter
    fun fromRecurrenceType(value: RecurrenceType): String = value.name

    @TypeConverter
    fun toRecurrenceType(value: String): RecurrenceType = RecurrenceType.valueOf(value)

    @TypeConverter
    fun fromExpenseStatus(value: ExpenseStatus): String = value.name

    @TypeConverter
    fun toExpenseStatus(value: String): ExpenseStatus = ExpenseStatus.valueOf(value)
}
