package com.leo.subtrackbh.core.data.local.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object DatabaseMigrations {
    val MIGRATION_1_4 = object : Migration(1, 4) {
        override fun migrate(db: SupportSQLiteDatabase) = migrateTo4(db)
    }

    val MIGRATION_2_4 = object : Migration(2, 4) {
        override fun migrate(db: SupportSQLiteDatabase) = migrateTo4(db)
    }

    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) = migrateTo4(db)
    }

    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            safeExec(db, "ALTER TABLE payments ADD COLUMN paymentDateSpecified INTEGER NOT NULL DEFAULT 0")
            safeExec(db, "ALTER TABLE payments ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
            safeExec(db, "UPDATE payments SET updatedAt = createdAt WHERE updatedAt = 0")

            safeExec(db, "ALTER TABLE expenses ADD COLUMN customCategory TEXT NOT NULL DEFAULT ''")

            createSubscriberContactsTable(db)
            createAppNotificationsTable(db)
            createPushDeviceTokensTable(db)
        }
    }

    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            safeExec(db, "ALTER TABLE subscribers ADD COLUMN suspensionPausesCountdown INTEGER NOT NULL DEFAULT 0")
            safeExec(db, "ALTER TABLE subscribers ADD COLUMN suspendedAtMillis INTEGER")
            safeExec(db, "ALTER TABLE subscribers ADD COLUMN suspendedRemainingDays INTEGER")
            createSubscriptionWindowsTable(db)
            createPaymentAllocationsTable(db)
            createDowntimeRecordsTable(db)
        }
    }

    val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            safeExec(db, "ALTER TABLE payments ADD COLUMN invoiceId INTEGER")
            safeExec(db, "ALTER TABLE payments ADD COLUMN isConfirmed INTEGER NOT NULL DEFAULT 1")
            safeExec(db, "ALTER TABLE payments ADD COLUMN isVoided INTEGER NOT NULL DEFAULT 0")
            safeExec(db, "ALTER TABLE payments ADD COLUMN voidReason TEXT")
            safeExec(db, "ALTER TABLE payments ADD COLUMN reversedAt INTEGER")
            safeExec(db, "ALTER TABLE payments ADD COLUMN reversalTransactionId INTEGER")

            safeExec(db, "ALTER TABLE expenses ADD COLUMN expenseNumber TEXT NOT NULL DEFAULT ''")
            safeExec(db, "ALTER TABLE expenses ADD COLUMN accountId INTEGER")
            safeExec(db, "ALTER TABLE expenses ADD COLUMN paymentMethod TEXT NOT NULL DEFAULT 'CASH'")
            safeExec(db, "ALTER TABLE expenses ADD COLUMN supplier TEXT NOT NULL DEFAULT ''")
            safeExec(db, "ALTER TABLE expenses ADD COLUMN receiptPhotoUri TEXT")
            safeExec(db, "ALTER TABLE expenses ADD COLUMN recurringExpense INTEGER NOT NULL DEFAULT 0")
            safeExec(db, "ALTER TABLE expenses ADD COLUMN recurrenceType TEXT NOT NULL DEFAULT 'NONE'")
            safeExec(db, "ALTER TABLE expenses ADD COLUMN approvedBy TEXT NOT NULL DEFAULT ''")
            safeExec(db, "ALTER TABLE expenses ADD COLUMN paidBy TEXT NOT NULL DEFAULT ''")
            safeExec(db, "ALTER TABLE expenses ADD COLUMN status TEXT NOT NULL DEFAULT 'PAID'")
            safeExec(db, "ALTER TABLE expenses ADD COLUMN isVoided INTEGER NOT NULL DEFAULT 0")
            safeExec(db, "ALTER TABLE expenses ADD COLUMN voidReason TEXT")
            safeExec(db, "ALTER TABLE expenses ADD COLUMN reversedAt INTEGER")
            safeExec(db, "ALTER TABLE expenses ADD COLUMN reversalTransactionId INTEGER")

            safeExec(db, "ALTER TABLE plans ADD COLUMN allowedDevices INTEGER NOT NULL DEFAULT 1")
            safeExec(db, "ALTER TABLE plans ADD COLUMN extraDeviceFee REAL NOT NULL DEFAULT 0")
            safeExec(db, "ALTER TABLE plans ADD COLUMN maxDevices INTEGER")

            safeExec(db, "ALTER TABLE device_records ADD COLUMN billable INTEGER NOT NULL DEFAULT 0")
            safeExec(db, "ALTER TABLE device_records ADD COLUMN monthlyFee REAL NOT NULL DEFAULT 0")
            safeExec(db, "ALTER TABLE device_records ADD COLUMN requestedBySubscriber INTEGER NOT NULL DEFAULT 0")
            safeExec(db, "ALTER TABLE device_records ADD COLUMN approvedAt INTEGER")
            safeExec(db, "ALTER TABLE device_records ADD COLUMN approvedBy TEXT NOT NULL DEFAULT ''")

            createAccountingTables(db)
        }
    }

    // Version 8 introduced no additional table columns. Keep the explicit hop so
    // existing version-7 installations can upgrade safely instead of being wiped.
    val MIGRATION_7_8 = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) = Unit
    }

    val MIGRATION_8_9 = object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            safeExec(db, "ALTER TABLE subscribers ADD COLUMN deviceName TEXT")
            safeExec(db, "ALTER TABLE subscribers ADD COLUMN macAddress TEXT")
            safeExec(db, "ALTER TABLE subscribers ADD COLUMN routerUsername TEXT")
            safeExec(db, "ALTER TABLE subscribers ADD COLUMN routerProfile TEXT")

            safeExec(db, "ALTER TABLE plans ADD COLUMN downloadSpeedMbps INTEGER")
            safeExec(db, "ALTER TABLE plans ADD COLUMN uploadSpeedMbps INTEGER")
            safeExec(db, "ALTER TABLE plans ADD COLUMN routerProfileName TEXT")

            safeExec(db, "ALTER TABLE payments ADD COLUMN packageId INTEGER")
            safeExec(db, "ALTER TABLE payments ADD COLUMN receivedBy TEXT NOT NULL DEFAULT ''")
            safeExec(db, "ALTER TABLE payments ADD COLUMN oldExpiryDateMillis INTEGER")
            safeExec(db, "ALTER TABLE payments ADD COLUMN newExpiryDateMillis INTEGER")

            safeExec(db, "ALTER TABLE downtime_records ADD COLUMN title TEXT NOT NULL DEFAULT 'Service outage'")
            safeExec(db, "ALTER TABLE downtime_records ADD COLUMN creditHours INTEGER NOT NULL DEFAULT 0")

            safeExec(db, "ALTER TABLE audit_logs ADD COLUMN performedBy TEXT NOT NULL DEFAULT 'Admin'")
            safeExec(db, "ALTER TABLE audit_logs ADD COLUMN deviceInfo TEXT")
            safeExec(db, "ALTER TABLE audit_logs ADD COLUMN remoteId TEXT")
            safeExec(db, "ALTER TABLE audit_logs ADD COLUMN ownerId TEXT")
            safeExec(db, "ALTER TABLE audit_logs ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC'")
            safeExec(db, "ALTER TABLE audit_logs ADD COLUMN lastSyncedAt INTEGER")
            safeExec(db, "ALTER TABLE audit_logs ADD COLUMN deletedAt INTEGER")
            safeExec(db, "ALTER TABLE audit_logs ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
            safeExec(db, "UPDATE audit_logs SET updatedAt = createdAt WHERE updatedAt = 0")
        }
    }

    val MIGRATION_9_10 = object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
            safeExec(db, "ALTER TABLE subscribers ADD COLUMN subscriberEmail TEXT NOT NULL DEFAULT ''")
            safeExec(db, "ALTER TABLE subscribers ADD COLUMN inactiveAt INTEGER")
            safeExec(db, "ALTER TABLE subscribers ADD COLUMN inactiveReason TEXT NOT NULL DEFAULT ''")
            safeExec(db, "ALTER TABLE subscribers ADD COLUMN archivedBy TEXT NOT NULL DEFAULT ''")
            safeExec(db, "ALTER TABLE subscribers ADD COLUMN archiveNote TEXT NOT NULL DEFAULT ''")
            safeExec(db, "CREATE INDEX IF NOT EXISTS index_subscribers_subscriberEmail ON subscribers (subscriberEmail)")
            db.execSQL("UPDATE subscribers SET syncStatus = 'PENDING_SYNC'")
            db.execSQL("UPDATE payments SET syncStatus = 'PENDING_SYNC'")
            db.execSQL("UPDATE invoices SET syncStatus = 'PENDING_SYNC'")
            db.execSQL("UPDATE receipts SET syncStatus = 'PENDING_SYNC'")
        }
    }

    val MIGRATION_10_11 = object : Migration(10, 11) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS service_events (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    subscriberId INTEGER NOT NULL,
                    type TEXT NOT NULL,
                    effectiveAt INTEGER NOT NULL,
                    reason TEXT NOT NULL,
                    performedBy TEXT NOT NULL,
                    notes TEXT NOT NULL,
                    remoteId TEXT NOT NULL,
                    ownerId TEXT,
                    syncStatus TEXT NOT NULL,
                    lastSyncedAt INTEGER,
                    createdAt INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL,
                    FOREIGN KEY(subscriberId) REFERENCES subscribers(id) ON UPDATE CASCADE ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_service_events_subscriberId ON service_events (subscriberId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_service_events_effectiveAt ON service_events (effectiveAt)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_service_events_remoteId ON service_events (remoteId)")
            db.execSQL(
                """
                INSERT INTO service_events
                    (subscriberId, type, effectiveAt, reason, performedBy, notes, remoteId, ownerId, syncStatus, lastSyncedAt, createdAt, updatedAt)
                SELECT id,
                    CASE WHEN status = 'INACTIVE' THEN 'ARCHIVED'
                         WHEN status IN ('DISCONNECTED', 'DISCONNECTED_MANUALLY', 'SUSPENDED') THEN 'ADMIN_DISCONNECTED'
                         ELSE 'CONNECTED' END,
                    CASE WHEN status = 'INACTIVE' THEN COALESCE(inactiveAt, updatedAt) ELSE updatedAt END,
                    CASE WHEN status = 'INACTIVE' THEN COALESCE(NULLIF(inactiveReason, ''), 'Migrated archived status')
                         WHEN status IN ('DISCONNECTED', 'DISCONNECTED_MANUALLY', 'SUSPENDED') THEN 'Migrated disconnected status'
                         ELSE 'Migrated current service status' END,
                    COALESCE(NULLIF(archivedBy, ''), 'Migration'), archiveNote,
                    'SVC-MIG-' || id, ownerId, 'PENDING_SYNC', NULL, updatedAt, updatedAt
                FROM subscribers
                """.trimIndent()
            )
        }
    }

    val MIGRATION_11_12 = object : Migration(11, 12) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS record_reconciliation_batches (
                    id TEXT NOT NULL PRIMARY KEY,
                    subscriberId INTEGER NOT NULL,
                    reason TEXT NOT NULL,
                    beforeJson TEXT NOT NULL,
                    afterJson TEXT NOT NULL,
                    status TEXT NOT NULL,
                    performedBy TEXT NOT NULL,
                    createdAt INTEGER NOT NULL,
                    reversedAt INTEGER,
                    reversalReason TEXT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_record_reconciliation_batches_subscriberId ON record_reconciliation_batches (subscriberId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_record_reconciliation_batches_createdAt ON record_reconciliation_batches (createdAt)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_record_reconciliation_batches_status ON record_reconciliation_batches (status)")
        }
    }

    val MIGRATION_12_13 = object : Migration(12, 13) {
        override fun migrate(db: SupportSQLiteDatabase) {
            safeExec(db, "ALTER TABLE subscribers ADD COLUMN roomId INTEGER")
            safeExec(db, "ALTER TABLE subscribers ADD COLUMN lifecycleStatus TEXT NOT NULL DEFAULT 'CURRENT'")
            safeExec(db, "ALTER TABLE subscribers ADD COLUMN accessStatus TEXT NOT NULL DEFAULT 'CONNECTED'")
            safeExec(db, "ALTER TABLE subscribers ADD COLUMN accessChangedAtMillis INTEGER")
            safeExec(db, "ALTER TABLE subscribers ADD COLUMN accessReason TEXT NOT NULL DEFAULT ''")
            safeExec(db, "ALTER TABLE subscribers ADD COLUMN accessChangedBy TEXT NOT NULL DEFAULT ''")
            safeExec(db, "ALTER TABLE subscribers ADD COLUMN accessPausesBilling INTEGER NOT NULL DEFAULT 0")
            safeExec(db, "ALTER TABLE subscribers ADD COLUMN terminatedAtMillis INTEGER")
            safeExec(db, "ALTER TABLE subscribers ADD COLUMN terminationReason TEXT NOT NULL DEFAULT ''")
            safeExec(db, "ALTER TABLE subscribers ADD COLUMN terminatedBy TEXT NOT NULL DEFAULT ''")
            safeExec(db, "ALTER TABLE subscribers ADD COLUMN terminationNote TEXT NOT NULL DEFAULT ''")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_subscribers_roomId ON subscribers (roomId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_subscribers_lifecycleStatus ON subscribers (lifecycleStatus)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_subscribers_accessStatus ON subscribers (accessStatus)")
            db.execSQL(
                """
                UPDATE subscribers
                SET roomId = (
                    SELECT rooms.id FROM rooms
                    WHERE lower(rooms.label) = lower(subscribers.roomLabel)
                    ORDER BY rooms.id LIMIT 1
                )
                WHERE roomId IS NULL
                """.trimIndent()
            )
            db.execSQL(
                """
                UPDATE subscribers SET
                    lifecycleStatus = CASE WHEN status = 'INACTIVE' OR inactiveAt IS NOT NULL THEN 'TERMINATED' ELSE 'CURRENT' END,
                    accessStatus = CASE WHEN status IN ('SUSPENDED','DISCONNECTED','DISCONNECTED_MANUALLY') THEN 'BLOCKED' ELSE 'CONNECTED' END,
                    accessChangedAtMillis = CASE WHEN status IN ('SUSPENDED','DISCONNECTED','DISCONNECTED_MANUALLY') THEN COALESCE(suspendedAtMillis, updatedAt) ELSE NULL END,
                    accessReason = CASE WHEN status IN ('SUSPENDED','DISCONNECTED','DISCONNECTED_MANUALLY') THEN 'Migrated manual service restriction' ELSE '' END,
                    accessChangedBy = CASE WHEN status IN ('SUSPENDED','DISCONNECTED','DISCONNECTED_MANUALLY') THEN 'Migration' ELSE '' END,
                    accessPausesBilling = suspensionPausesCountdown,
                    terminatedAtMillis = CASE WHEN status = 'INACTIVE' OR inactiveAt IS NOT NULL THEN COALESCE(inactiveAt, updatedAt) ELSE NULL END,
                    terminationReason = CASE WHEN status = 'INACTIVE' OR inactiveAt IS NOT NULL THEN COALESCE(NULLIF(inactiveReason, ''), 'Migrated terminated account') ELSE '' END,
                    terminatedBy = CASE WHEN status = 'INACTIVE' OR inactiveAt IS NOT NULL THEN COALESCE(NULLIF(archivedBy, ''), 'Migration') ELSE '' END,
                    terminationNote = CASE WHEN status = 'INACTIVE' OR inactiveAt IS NOT NULL THEN archiveNote ELSE '' END
                """.trimIndent()
            )

            safeExec(db, "ALTER TABLE subscription_windows ADD COLUMN isVoided INTEGER NOT NULL DEFAULT 0")
            safeExec(db, "ALTER TABLE subscription_windows ADD COLUMN voidReason TEXT")
            safeExec(db, "ALTER TABLE subscription_windows ADD COLUMN voidedAt INTEGER")
            safeExec(db, "ALTER TABLE subscription_windows ADD COLUMN voidBatchId TEXT")

            safeExec(db, "ALTER TABLE message_templates ADD COLUMN category TEXT NOT NULL DEFAULT 'GENERAL'")
            safeExec(db, "ALTER TABLE message_templates ADD COLUMN audience TEXT NOT NULL DEFAULT 'SUBSCRIBER'")
            safeExec(db, "ALTER TABLE message_templates ADD COLUMN channel TEXT NOT NULL DEFAULT 'ANY'")
            safeExec(db, "ALTER TABLE message_templates ADD COLUMN templateVersion INTEGER NOT NULL DEFAULT 1")
            safeExec(db, "ALTER TABLE message_templates ADD COLUMN isUserModified INTEGER NOT NULL DEFAULT 0")

            db.execSQL("UPDATE subscribers SET syncStatus = 'PENDING_SYNC'")
            db.execSQL("UPDATE subscription_windows SET syncStatus = 'PENDING_SYNC'")
            db.execSQL("UPDATE message_templates SET syncStatus = 'PENDING_SYNC'")
        }
    }

    private fun migrateTo4(db: SupportSQLiteDatabase) {
        createRoomsTable(db)

        safeExec(db, "ALTER TABLE subscribers ADD COLUMN subscriptionStartDateMillis INTEGER NOT NULL DEFAULT 0")
        safeExec(db, "ALTER TABLE subscribers ADD COLUMN originalExpiryDateMillis INTEGER")
        safeExec(db, "ALTER TABLE subscribers ADD COLUMN billingDurationDays INTEGER NOT NULL DEFAULT 30")
        safeExec(db, "ALTER TABLE subscribers ADD COLUMN downtimeDaysApplied INTEGER NOT NULL DEFAULT 0")
        safeExec(db, "ALTER TABLE subscribers ADD COLUMN extraCreditDays INTEGER NOT NULL DEFAULT 0")
        safeExec(db, "ALTER TABLE subscribers ADD COLUMN importedStatusLabel TEXT NOT NULL DEFAULT ''")
        safeExec(db, "ALTER TABLE subscribers ADD COLUMN subscriberPinHash TEXT NOT NULL DEFAULT ''")
        safeExec(db, "ALTER TABLE subscribers ADD COLUMN mustChangeSubscriberPin INTEGER NOT NULL DEFAULT 1")
        addSyncColumns(db, "subscribers")
        db.execSQL("UPDATE subscribers SET subscriptionStartDateMillis = joinDateMillis WHERE subscriptionStartDateMillis = 0")
        db.execSQL("DROP INDEX IF EXISTS index_subscribers_phoneNumber")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_subscribers_phoneNumber ON subscribers (phoneNumber)")

        safeExec(db, "ALTER TABLE plans ADD COLUMN billingDurationDays INTEGER NOT NULL DEFAULT 30")
        addSyncColumns(db, "plans")

        safeExec(db, "ALTER TABLE payments ADD COLUMN expectedAmount REAL NOT NULL DEFAULT 0")
        safeExec(db, "ALTER TABLE payments ADD COLUMN grossExpectedAmount REAL NOT NULL DEFAULT 0")
        safeExec(db, "ALTER TABLE payments ADD COLUMN discountAmount REAL NOT NULL DEFAULT 0")
        safeExec(db, "ALTER TABLE payments ADD COLUMN discountReason TEXT NOT NULL DEFAULT ''")
        safeExec(db, "ALTER TABLE payments ADD COLUMN netExpectedAmount REAL NOT NULL DEFAULT 0")
        safeExec(db, "ALTER TABLE payments ADD COLUMN periodStartMillis INTEGER NOT NULL DEFAULT 0")
        safeExec(db, "ALTER TABLE payments ADD COLUMN periodEndMillis INTEGER NOT NULL DEFAULT 0")
        safeExec(db, "ALTER TABLE payments ADD COLUMN cycleDays INTEGER NOT NULL DEFAULT 30")
        safeExec(db, "ALTER TABLE payments ADD COLUMN carriedBalanceBefore REAL NOT NULL DEFAULT 0")
        safeExec(db, "ALTER TABLE payments ADD COLUMN balanceAfter REAL NOT NULL DEFAULT 0")
        safeExec(db, "ALTER TABLE payments ADD COLUMN createdAt INTEGER NOT NULL DEFAULT 0")
        safeExec(db, "ALTER TABLE payments ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
        safeExec(db, "ALTER TABLE payments ADD COLUMN paymentDateSpecified INTEGER NOT NULL DEFAULT 0")
        addSyncColumns(db, "payments")
        db.execSQL("UPDATE payments SET expectedAmount = amount WHERE expectedAmount = 0")
        db.execSQL("UPDATE payments SET grossExpectedAmount = expectedAmount WHERE grossExpectedAmount = 0")
        db.execSQL("UPDATE payments SET netExpectedAmount = expectedAmount WHERE netExpectedAmount = 0")
        db.execSQL("UPDATE payments SET periodStartMillis = paidAt WHERE periodStartMillis = 0")
        db.execSQL("UPDATE payments SET periodEndMillis = paidAt + 2592000000 WHERE periodEndMillis = 0")
        db.execSQL("UPDATE payments SET createdAt = paidAt WHERE createdAt = 0")
        db.execSQL("UPDATE payments SET updatedAt = createdAt WHERE updatedAt = 0")

        safeExec(db, "ALTER TABLE expenses ADD COLUMN customCategory TEXT NOT NULL DEFAULT ''")
        safeExec(db, "ALTER TABLE expenses ADD COLUMN createdAt INTEGER NOT NULL DEFAULT 0")
        safeExec(db, "ALTER TABLE expenses ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
        addSyncColumns(db, "expenses")
        db.execSQL("UPDATE expenses SET createdAt = spentAt WHERE createdAt = 0")
        db.execSQL("UPDATE expenses SET updatedAt = spentAt WHERE updatedAt = 0")

        safeExec(db, "ALTER TABLE device_records ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
        addSyncColumns(db, "device_records")
        db.execSQL("UPDATE device_records SET updatedAt = addedAt WHERE updatedAt = 0")

        addSyncColumns(db, "rooms")
        safeExec(db, "ALTER TABLE rooms ADD COLUMN createdAt INTEGER NOT NULL DEFAULT 0")
        safeExec(db, "ALTER TABLE rooms ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE rooms SET updatedAt = createdAt WHERE updatedAt = 0")

        addSyncColumns(db, "message_templates")

        safeExec(db, "ALTER TABLE reminder_logs ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
        addSyncColumns(db, "reminder_logs")
        db.execSQL("UPDATE reminder_logs SET updatedAt = createdAt WHERE updatedAt = 0")

        createSubscriberContactsTable(db)
        createAppNotificationsTable(db)
        createPushDeviceTokensTable(db)
        createSubscriptionWindowsTable(db)
        createPaymentAllocationsTable(db)
        createDowntimeRecordsTable(db)
    }

    private fun createRoomsTable(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS rooms (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                label TEXT NOT NULL,
                isActive INTEGER NOT NULL DEFAULT 1,
                remoteId TEXT,
                ownerId TEXT,
                syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC',
                lastSyncedAt INTEGER,
                deletedAt INTEGER,
                createdAt INTEGER NOT NULL DEFAULT 0,
                updatedAt INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_rooms_label ON rooms (label)")
    }

    private fun createSubscriberContactsTable(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS subscriber_contacts (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                subscriberId INTEGER NOT NULL,
                displayName TEXT NOT NULL DEFAULT '',
                phoneNumber TEXT NOT NULL,
                normalizedPhone TEXT NOT NULL,
                label TEXT NOT NULL DEFAULT 'Other',
                isPrimary INTEGER NOT NULL DEFAULT 0,
                remoteId TEXT,
                ownerId TEXT,
                syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC',
                lastSyncedAt INTEGER,
                deletedAt INTEGER,
                createdAt INTEGER NOT NULL DEFAULT 0,
                updatedAt INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(subscriberId) REFERENCES subscribers(id) ON UPDATE CASCADE ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_subscriber_contacts_subscriberId ON subscriber_contacts (subscriberId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_subscriber_contacts_normalizedPhone ON subscriber_contacts (normalizedPhone)")
    }

    private fun createAppNotificationsTable(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS app_notifications (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                subscriberId INTEGER,
                targetRole TEXT NOT NULL DEFAULT 'ADMIN',
                type TEXT NOT NULL DEFAULT 'ADMIN_ACTION',
                title TEXT NOT NULL,
                message TEXT NOT NULL,
                actionRoute TEXT NOT NULL DEFAULT '',
                readAt INTEGER,
                remoteId TEXT,
                ownerId TEXT,
                syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC',
                lastSyncedAt INTEGER,
                deletedAt INTEGER,
                createdAt INTEGER NOT NULL DEFAULT 0,
                updatedAt INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_app_notifications_targetRole ON app_notifications (targetRole)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_app_notifications_subscriberId ON app_notifications (subscriberId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_app_notifications_type ON app_notifications (type)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_app_notifications_createdAt ON app_notifications (createdAt)")
    }

    private fun createPushDeviceTokensTable(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS push_device_tokens (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                subscriberId INTEGER,
                targetRole TEXT NOT NULL DEFAULT 'ADMIN',
                token TEXT NOT NULL,
                deviceName TEXT NOT NULL DEFAULT '',
                platform TEXT NOT NULL DEFAULT 'android',
                lastSeenAt INTEGER NOT NULL DEFAULT 0,
                remoteId TEXT,
                ownerId TEXT,
                syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC',
                lastSyncedAt INTEGER,
                deletedAt INTEGER,
                createdAt INTEGER NOT NULL DEFAULT 0,
                updatedAt INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_push_device_tokens_token ON push_device_tokens (token)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_push_device_tokens_targetRole ON push_device_tokens (targetRole)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_push_device_tokens_subscriberId ON push_device_tokens (subscriberId)")
    }

    private fun createSubscriptionWindowsTable(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS subscription_windows (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                subscriberId INTEGER NOT NULL,
                planId INTEGER,
                planName TEXT NOT NULL,
                startDateMillis INTEGER NOT NULL,
                endDateMillis INTEGER NOT NULL,
                durationDays INTEGER NOT NULL,
                baseAmount REAL NOT NULL,
                amountPaid REAL NOT NULL DEFAULT 0,
                discountAmount REAL NOT NULL DEFAULT 0,
                balance REAL NOT NULL DEFAULT 0,
                paymentStatus TEXT NOT NULL DEFAULT 'UNPAID',
                dateStatus TEXT NOT NULL DEFAULT 'QUEUED',
                source TEXT NOT NULL DEFAULT 'MANUAL',
                sourceNotes TEXT NOT NULL DEFAULT '',
                remoteId TEXT,
                ownerId TEXT,
                syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC',
                lastSyncedAt INTEGER,
                deletedAt INTEGER,
                createdAt INTEGER NOT NULL DEFAULT 0,
                updatedAt INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(subscriberId) REFERENCES subscribers(id) ON UPDATE CASCADE ON DELETE CASCADE,
                FOREIGN KEY(planId) REFERENCES plans(id) ON UPDATE CASCADE ON DELETE SET NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_subscription_windows_subscriberId ON subscription_windows (subscriberId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_subscription_windows_planId ON subscription_windows (planId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_subscription_windows_startDateMillis ON subscription_windows (startDateMillis)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_subscription_windows_endDateMillis ON subscription_windows (endDateMillis)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_subscription_windows_paymentStatus ON subscription_windows (paymentStatus)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_subscription_windows_dateStatus ON subscription_windows (dateStatus)")
    }

    private fun createPaymentAllocationsTable(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS payment_allocations (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                subscriberId INTEGER NOT NULL,
                paymentId INTEGER NOT NULL,
                subscriptionWindowId INTEGER,
                allocationType TEXT NOT NULL,
                amount REAL NOT NULL,
                notes TEXT NOT NULL DEFAULT '',
                remoteId TEXT,
                ownerId TEXT,
                syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC',
                lastSyncedAt INTEGER,
                deletedAt INTEGER,
                createdAt INTEGER NOT NULL DEFAULT 0,
                updatedAt INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(subscriberId) REFERENCES subscribers(id) ON UPDATE CASCADE ON DELETE CASCADE,
                FOREIGN KEY(paymentId) REFERENCES payments(id) ON UPDATE CASCADE ON DELETE CASCADE,
                FOREIGN KEY(subscriptionWindowId) REFERENCES subscription_windows(id) ON UPDATE CASCADE ON DELETE SET NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_allocations_subscriberId ON payment_allocations (subscriberId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_allocations_paymentId ON payment_allocations (paymentId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_allocations_subscriptionWindowId ON payment_allocations (subscriptionWindowId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_allocations_allocationType ON payment_allocations (allocationType)")
    }

    private fun createDowntimeRecordsTable(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS downtime_records (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                startDateMillis INTEGER NOT NULL,
                endDateMillis INTEGER NOT NULL,
                durationDays INTEGER NOT NULL,
                reason TEXT NOT NULL,
                notes TEXT NOT NULL DEFAULT '',
                appliedBy TEXT NOT NULL DEFAULT '',
                includeSuspended INTEGER NOT NULL DEFAULT 0,
                isConfirmed INTEGER NOT NULL DEFAULT 1,
                isApplied INTEGER NOT NULL DEFAULT 0,
                affectedSubscriberIds TEXT NOT NULL DEFAULT '',
                affectedWindowIds TEXT NOT NULL DEFAULT '',
                remoteId TEXT,
                ownerId TEXT,
                syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC',
                lastSyncedAt INTEGER,
                deletedAt INTEGER,
                createdAt INTEGER NOT NULL DEFAULT 0,
                updatedAt INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_downtime_records_startDateMillis ON downtime_records (startDateMillis)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_downtime_records_endDateMillis ON downtime_records (endDateMillis)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_downtime_records_isConfirmed ON downtime_records (isConfirmed)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_downtime_records_isApplied ON downtime_records (isApplied)")
    }

    private fun createAccountingTables(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS accounts (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                code TEXT NOT NULL,
                name TEXT NOT NULL,
                category TEXT NOT NULL,
                description TEXT NOT NULL DEFAULT '',
                isSystem INTEGER NOT NULL DEFAULT 1,
                isActive INTEGER NOT NULL DEFAULT 1,
                remoteId TEXT,
                ownerId TEXT,
                syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC',
                lastSyncedAt INTEGER,
                deletedAt INTEGER,
                createdAt INTEGER NOT NULL DEFAULT 0,
                updatedAt INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_accounts_code ON accounts (code)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_accounts_category ON accounts (category)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_accounts_isActive ON accounts (isActive)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS accounting_transactions (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                transactionNumber TEXT NOT NULL,
                transactionType TEXT NOT NULL,
                subscriberId INTEGER,
                invoiceId INTEGER,
                receiptId INTEGER,
                paymentId INTEGER,
                expenseId INTEGER,
                creditNoteId INTEGER,
                amount REAL NOT NULL,
                debitAccountId INTEGER NOT NULL,
                creditAccountId INTEGER NOT NULL,
                description TEXT NOT NULL,
                reference TEXT NOT NULL DEFAULT '',
                transactionDate INTEGER NOT NULL DEFAULT 0,
                createdBy TEXT NOT NULL DEFAULT 'SYSTEM',
                isReversed INTEGER NOT NULL DEFAULT 0,
                reversalOfTransactionId INTEGER,
                voidReason TEXT,
                remoteId TEXT,
                ownerId TEXT,
                syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC',
                lastSyncedAt INTEGER,
                deletedAt INTEGER,
                createdAt INTEGER NOT NULL DEFAULT 0,
                updatedAt INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(debitAccountId) REFERENCES accounts(id) ON UPDATE CASCADE ON DELETE NO ACTION,
                FOREIGN KEY(creditAccountId) REFERENCES accounts(id) ON UPDATE CASCADE ON DELETE NO ACTION
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_accounting_transactions_transactionNumber ON accounting_transactions (transactionNumber)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_accounting_transactions_transactionType ON accounting_transactions (transactionType)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_accounting_transactions_subscriberId ON accounting_transactions (subscriberId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_accounting_transactions_invoiceId ON accounting_transactions (invoiceId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_accounting_transactions_paymentId ON accounting_transactions (paymentId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_accounting_transactions_expenseId ON accounting_transactions (expenseId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_accounting_transactions_transactionDate ON accounting_transactions (transactionDate)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_accounting_transactions_debitAccountId ON accounting_transactions (debitAccountId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_accounting_transactions_creditAccountId ON accounting_transactions (creditAccountId)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS invoices (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                invoiceNumber TEXT NOT NULL,
                subscriberId INTEGER NOT NULL,
                subscriptionWindowId INTEGER,
                billingPeriodStart INTEGER NOT NULL,
                billingPeriodEnd INTEGER NOT NULL,
                grossAmount REAL NOT NULL,
                discountAmount REAL NOT NULL DEFAULT 0,
                creditAmount REAL NOT NULL DEFAULT 0,
                taxAmount REAL NOT NULL DEFAULT 0,
                netAmount REAL NOT NULL,
                amountPaid REAL NOT NULL DEFAULT 0,
                balance REAL NOT NULL,
                status TEXT NOT NULL DEFAULT 'ISSUED',
                issuedAt INTEGER NOT NULL DEFAULT 0,
                dueAt INTEGER NOT NULL,
                notes TEXT NOT NULL DEFAULT '',
                isVoided INTEGER NOT NULL DEFAULT 0,
                voidReason TEXT,
                reversedAt INTEGER,
                remoteId TEXT,
                ownerId TEXT,
                syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC',
                lastSyncedAt INTEGER,
                deletedAt INTEGER,
                createdAt INTEGER NOT NULL DEFAULT 0,
                updatedAt INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_invoices_invoiceNumber ON invoices (invoiceNumber)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_invoices_subscriberId ON invoices (subscriberId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_invoices_subscriptionWindowId ON invoices (subscriptionWindowId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_invoices_status ON invoices (status)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_invoices_dueAt ON invoices (dueAt)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS receipts (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                receiptNumber TEXT NOT NULL,
                subscriberId INTEGER NOT NULL,
                paymentId INTEGER NOT NULL,
                invoiceId INTEGER,
                amount REAL NOT NULL,
                method TEXT NOT NULL,
                reference TEXT NOT NULL DEFAULT '',
                receivedBy TEXT NOT NULL DEFAULT 'ADMIN',
                receivedAt INTEGER NOT NULL DEFAULT 0,
                balanceAfterPayment REAL NOT NULL DEFAULT 0,
                notes TEXT NOT NULL DEFAULT '',
                pdfPath TEXT,
                isVoided INTEGER NOT NULL DEFAULT 0,
                voidReason TEXT,
                reversedAt INTEGER,
                remoteId TEXT,
                ownerId TEXT,
                syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC',
                lastSyncedAt INTEGER,
                deletedAt INTEGER,
                createdAt INTEGER NOT NULL DEFAULT 0,
                updatedAt INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_receipts_receiptNumber ON receipts (receiptNumber)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_receipts_subscriberId ON receipts (subscriberId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_receipts_paymentId ON receipts (paymentId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_receipts_invoiceId ON receipts (invoiceId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_receipts_receivedAt ON receipts (receivedAt)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS credit_notes (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                creditNoteNumber TEXT NOT NULL,
                subscriberId INTEGER NOT NULL,
                invoiceId INTEGER,
                amount REAL NOT NULL,
                reason TEXT NOT NULL,
                source TEXT NOT NULL,
                appliedAt INTEGER NOT NULL DEFAULT 0,
                isVoided INTEGER NOT NULL DEFAULT 0,
                voidReason TEXT,
                reversedAt INTEGER,
                remoteId TEXT,
                ownerId TEXT,
                syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC',
                lastSyncedAt INTEGER,
                deletedAt INTEGER,
                createdAt INTEGER NOT NULL DEFAULT 0,
                updatedAt INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_credit_notes_creditNoteNumber ON credit_notes (creditNoteNumber)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_credit_notes_subscriberId ON credit_notes (subscriberId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_credit_notes_invoiceId ON credit_notes (invoiceId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_credit_notes_source ON credit_notes (source)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_credit_notes_appliedAt ON credit_notes (appliedAt)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS document_counters (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                documentType TEXT NOT NULL,
                year INTEGER NOT NULL,
                nextSequence INTEGER NOT NULL DEFAULT 1,
                createdAt INTEGER NOT NULL DEFAULT 0,
                updatedAt INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_document_counters_documentType_year ON document_counters (documentType, year)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS audit_logs (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                actorType TEXT NOT NULL,
                actorId INTEGER,
                action TEXT NOT NULL,
                entityType TEXT NOT NULL,
                entityId INTEGER NOT NULL,
                oldValueJson TEXT,
                newValueJson TEXT,
                reason TEXT,
                createdAt INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_audit_logs_actorType ON audit_logs (actorType)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_audit_logs_entityType_entityId ON audit_logs (entityType, entityId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_audit_logs_createdAt ON audit_logs (createdAt)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS daily_closings (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                closingDate INTEGER NOT NULL,
                openingCash REAL NOT NULL DEFAULT 0,
                cashReceived REAL NOT NULL DEFAULT 0,
                mobileMoneyReceived REAL NOT NULL DEFAULT 0,
                bankReceived REAL NOT NULL DEFAULT 0,
                expensesPaid REAL NOT NULL DEFAULT 0,
                expectedClosingBalance REAL NOT NULL DEFAULT 0,
                actualClosingBalance REAL NOT NULL DEFAULT 0,
                difference REAL NOT NULL DEFAULT 0,
                notes TEXT NOT NULL DEFAULT '',
                closedBy TEXT NOT NULL DEFAULT 'ADMIN',
                closedAt INTEGER NOT NULL DEFAULT 0,
                status TEXT NOT NULL DEFAULT 'CLOSED'
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_daily_closings_closingDate ON daily_closings (closingDate)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_daily_closings_status ON daily_closings (status)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS monthly_closings (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                year INTEGER NOT NULL,
                month INTEGER NOT NULL,
                totalBilled REAL NOT NULL DEFAULT 0,
                totalCollected REAL NOT NULL DEFAULT 0,
                totalExpenses REAL NOT NULL DEFAULT 0,
                netProfit REAL NOT NULL DEFAULT 0,
                outstandingBalance REAL NOT NULL DEFAULT 0,
                discountsGranted REAL NOT NULL DEFAULT 0,
                downtimeCredits REAL NOT NULL DEFAULT 0,
                newSubscribers INTEGER NOT NULL DEFAULT 0,
                lostSubscribers INTEGER NOT NULL DEFAULT 0,
                closedBy TEXT NOT NULL DEFAULT 'ADMIN',
                closedAt INTEGER NOT NULL DEFAULT 0,
                status TEXT NOT NULL DEFAULT 'CLOSED',
                notes TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_monthly_closings_year_month ON monthly_closings (year, month)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_monthly_closings_status ON monthly_closings (status)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS reconciliation_sessions (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                startDate INTEGER NOT NULL,
                endDate INTEGER NOT NULL,
                status TEXT NOT NULL DEFAULT 'OPEN',
                notes TEXT NOT NULL DEFAULT '',
                createdBy TEXT NOT NULL DEFAULT 'ADMIN',
                createdAt INTEGER NOT NULL DEFAULT 0,
                closedAt INTEGER
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_reconciliation_sessions_startDate_endDate ON reconciliation_sessions (startDate, endDate)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_reconciliation_sessions_status ON reconciliation_sessions (status)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS reconciliation_lines (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                sessionId INTEGER NOT NULL,
                paymentMethod TEXT NOT NULL,
                appRecordedAmount REAL NOT NULL,
                actualAmount REAL NOT NULL,
                difference REAL NOT NULL,
                notes TEXT NOT NULL DEFAULT '',
                FOREIGN KEY(sessionId) REFERENCES reconciliation_sessions(id) ON UPDATE CASCADE ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_reconciliation_lines_sessionId ON reconciliation_lines (sessionId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_reconciliation_lines_paymentMethod ON reconciliation_lines (paymentMethod)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS assets (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                assetName TEXT NOT NULL,
                category TEXT NOT NULL,
                purchaseDate INTEGER NOT NULL,
                purchasePrice REAL NOT NULL,
                currentCondition TEXT NOT NULL,
                location TEXT NOT NULL,
                assignedRoom TEXT,
                serialNumber TEXT,
                warrantyEndDate INTEGER,
                notes TEXT NOT NULL DEFAULT '',
                status TEXT NOT NULL DEFAULT 'ACTIVE',
                remoteId TEXT,
                ownerId TEXT,
                syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC',
                lastSyncedAt INTEGER,
                deletedAt INTEGER,
                createdAt INTEGER NOT NULL DEFAULT 0,
                updatedAt INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_assets_assetName ON assets (assetName)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_assets_category ON assets (category)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_assets_status ON assets (status)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_assets_assignedRoom ON assets (assignedRoom)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS support_tickets (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                subscriberId INTEGER NOT NULL,
                category TEXT NOT NULL,
                priority TEXT NOT NULL DEFAULT 'NORMAL',
                status TEXT NOT NULL DEFAULT 'OPEN',
                message TEXT NOT NULL,
                adminResponse TEXT NOT NULL DEFAULT '',
                createdAt INTEGER NOT NULL DEFAULT 0,
                updatedAt INTEGER NOT NULL DEFAULT 0,
                resolvedAt INTEGER,
                remoteId TEXT,
                ownerId TEXT,
                syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC',
                lastSyncedAt INTEGER,
                deletedAt INTEGER
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_support_tickets_subscriberId ON support_tickets (subscriberId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_support_tickets_category ON support_tickets (category)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_support_tickets_priority ON support_tickets (priority)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_support_tickets_status ON support_tickets (status)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_support_tickets_createdAt ON support_tickets (createdAt)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS payment_intents (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                subscriberId INTEGER NOT NULL,
                invoiceId INTEGER,
                amount REAL NOT NULL,
                currency TEXT NOT NULL DEFAULT 'ZMW',
                provider TEXT NOT NULL DEFAULT 'MANUAL',
                status TEXT NOT NULL DEFAULT 'DRAFT',
                checkoutReference TEXT NOT NULL,
                providerReference TEXT,
                createdAt INTEGER NOT NULL DEFAULT 0,
                expiresAt INTEGER,
                completedAt INTEGER,
                failureReason TEXT,
                remoteId TEXT,
                ownerId TEXT,
                syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC',
                lastSyncedAt INTEGER,
                deletedAt INTEGER,
                updatedAt INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_intents_subscriberId ON payment_intents (subscriberId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_intents_invoiceId ON payment_intents (invoiceId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_intents_status ON payment_intents (status)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_payment_intents_checkoutReference ON payment_intents (checkoutReference)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS payment_provider_transactions (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                paymentIntentId INTEGER NOT NULL,
                provider TEXT NOT NULL,
                externalTransactionId TEXT NOT NULL,
                providerReference TEXT NOT NULL,
                amount REAL NOT NULL,
                fees REAL NOT NULL DEFAULT 0,
                netAmount REAL NOT NULL,
                status TEXT NOT NULL,
                rawProviderResponseJson TEXT NOT NULL DEFAULT '',
                remoteId TEXT,
                ownerId TEXT,
                syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC',
                lastSyncedAt INTEGER,
                deletedAt INTEGER,
                createdAt INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(paymentIntentId) REFERENCES payment_intents(id) ON UPDATE CASCADE ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_provider_transactions_paymentIntentId ON payment_provider_transactions (paymentIntentId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_provider_transactions_provider ON payment_provider_transactions (provider)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_provider_transactions_externalTransactionId ON payment_provider_transactions (externalTransactionId)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS payment_webhook_logs (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                provider TEXT NOT NULL,
                eventType TEXT NOT NULL,
                payloadJson TEXT NOT NULL,
                signature TEXT NOT NULL,
                verified INTEGER NOT NULL DEFAULT 0,
                processed INTEGER NOT NULL DEFAULT 0,
                createdAt INTEGER NOT NULL DEFAULT 0,
                processedAt INTEGER,
                errorMessage TEXT
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_webhook_logs_provider ON payment_webhook_logs (provider)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_webhook_logs_eventType ON payment_webhook_logs (eventType)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_webhook_logs_processed ON payment_webhook_logs (processed)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_webhook_logs_createdAt ON payment_webhook_logs (createdAt)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS settlements (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                provider TEXT NOT NULL,
                grossAmount REAL NOT NULL,
                fees REAL NOT NULL DEFAULT 0,
                netSettledAmount REAL NOT NULL,
                settlementDate INTEGER NOT NULL,
                reference TEXT NOT NULL,
                status TEXT NOT NULL DEFAULT 'PENDING',
                remoteId TEXT,
                ownerId TEXT,
                syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC',
                lastSyncedAt INTEGER,
                deletedAt INTEGER,
                createdAt INTEGER NOT NULL DEFAULT 0,
                updatedAt INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_settlements_provider ON settlements (provider)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_settlements_settlementDate ON settlements (settlementDate)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_settlements_status ON settlements (status)")
    }

    val MIGRATION_13_14 = object : Migration(13, 14) {
        override fun migrate(db: SupportSQLiteDatabase) {
            safeExec(db, "ALTER TABLE subscribers ADD COLUMN servicePolicyState TEXT NOT NULL DEFAULT 'ACTIVE'")
            safeExec(db, "ALTER TABLE subscribers ADD COLUMN graceEndsAtMillis INTEGER")
            safeExec(db, "ALTER TABLE subscribers ADD COLUMN operatingPeriodId TEXT")
            safeExec(db, "ALTER TABLE subscription_windows ADD COLUMN operatingPeriodId TEXT")
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS user_accounts (
                    uid TEXT NOT NULL PRIMARY KEY, email TEXT NOT NULL, emailVerified INTEGER NOT NULL DEFAULT 0,
                    fullName TEXT NOT NULL DEFAULT '', phoneNumber TEXT NOT NULL DEFAULT '', rolesCsv TEXT NOT NULL DEFAULT 'SUBSCRIBER',
                    status TEXT NOT NULL DEFAULT 'UNLINKED', disabled INTEGER NOT NULL DEFAULT 0, remoteId TEXT,
                    syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC', createdAt INTEGER NOT NULL DEFAULT 0, updatedAt INTEGER NOT NULL DEFAULT 0
                )
            """.trimIndent())
            db.execSQL("CREATE INDEX IF NOT EXISTS index_user_accounts_email ON user_accounts (email)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_user_accounts_status ON user_accounts (status)")
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS subscriber_account_links (
                    userUid TEXT NOT NULL PRIMARY KEY, subscriberId INTEGER, subscriberRemoteId TEXT, status TEXT NOT NULL DEFAULT 'PENDING_APPROVAL',
                    claimedEmail TEXT NOT NULL DEFAULT '', claimedPhone TEXT NOT NULL DEFAULT '', requestedAt INTEGER NOT NULL DEFAULT 0,
                    approvedAt INTEGER, approvedBy TEXT, remoteId TEXT, syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC', updatedAt INTEGER NOT NULL DEFAULT 0
                )
            """.trimIndent())
            db.execSQL("CREATE INDEX IF NOT EXISTS index_subscriber_account_links_subscriberId ON subscriber_account_links (subscriberId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_subscriber_account_links_status ON subscriber_account_links (status)")
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS account_devices (
                    installationId TEXT NOT NULL PRIMARY KEY, userUid TEXT NOT NULL, subscriberId INTEGER, subscriberRemoteId TEXT,
                    manufacturer TEXT NOT NULL DEFAULT '', model TEXT NOT NULL DEFAULT '', platform TEXT NOT NULL DEFAULT 'ANDROID',
                    osVersion TEXT NOT NULL DEFAULT '', sdkVersion INTEGER, appVersion TEXT NOT NULL DEFAULT '', appBuild TEXT NOT NULL DEFAULT '',
                    locale TEXT NOT NULL DEFAULT '', timezone TEXT NOT NULL DEFAULT '', fcmToken TEXT, sessionStatus TEXT NOT NULL DEFAULT 'ACTIVE',
                    firstSeenAt INTEGER NOT NULL DEFAULT 0, lastSeenAt INTEGER NOT NULL DEFAULT 0, lastAuthenticatedAt INTEGER NOT NULL DEFAULT 0,
                    revokedAt INTEGER, revokedBy TEXT, remoteId TEXT, syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC', updatedAt INTEGER NOT NULL DEFAULT 0
                )
            """.trimIndent())
            db.execSQL("CREATE INDEX IF NOT EXISTS index_account_devices_userUid ON account_devices (userUid)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_account_devices_subscriberId ON account_devices (subscriberId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_account_devices_sessionStatus ON account_devices (sessionStatus)")
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS conversations (
                    id TEXT NOT NULL PRIMARY KEY, subscriberId INTEGER, subscriberRemoteId TEXT, userUid TEXT NOT NULL,
                    category TEXT NOT NULL, subject TEXT NOT NULL, status TEXT NOT NULL DEFAULT 'WAITING_FOR_ADMIN', priority TEXT NOT NULL DEFAULT 'NORMAL',
                    latestMessagePreview TEXT NOT NULL DEFAULT '', unreadByAdmin INTEGER NOT NULL DEFAULT 0, unreadBySubscriber INTEGER NOT NULL DEFAULT 0,
                    resolvedAt INTEGER, remoteId TEXT, syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC', createdAt INTEGER NOT NULL DEFAULT 0, updatedAt INTEGER NOT NULL DEFAULT 0
                )
            """.trimIndent())
            db.execSQL("CREATE INDEX IF NOT EXISTS index_conversations_subscriberId ON conversations (subscriberId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_conversations_userUid ON conversations (userUid)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_conversations_status ON conversations (status)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_conversations_updatedAt ON conversations (updatedAt)")
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS conversation_messages (
                    id TEXT NOT NULL PRIMARY KEY, conversationId TEXT NOT NULL, senderUid TEXT NOT NULL, senderRole TEXT NOT NULL,
                    body TEXT NOT NULL, attachmentName TEXT, attachmentMimeType TEXT, attachmentRemotePath TEXT, editedAt INTEGER, deletedAt INTEGER,
                    remoteId TEXT, syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC', createdAt INTEGER NOT NULL DEFAULT 0, updatedAt INTEGER NOT NULL DEFAULT 0
                )
            """.trimIndent())
            db.execSQL("CREATE INDEX IF NOT EXISTS index_conversation_messages_conversationId ON conversation_messages (conversationId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_conversation_messages_senderUid ON conversation_messages (senderUid)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_conversation_messages_createdAt ON conversation_messages (createdAt)")
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS message_read_states (
                    messageId TEXT NOT NULL, userUid TEXT NOT NULL, readAt INTEGER NOT NULL,
                    PRIMARY KEY(messageId, userUid)
                )
            """.trimIndent())
            db.execSQL("CREATE INDEX IF NOT EXISTS index_message_read_states_userUid ON message_read_states (userUid)")
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS announcements (
                    id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, body TEXT NOT NULL, audience TEXT NOT NULL, targetIdsCsv TEXT NOT NULL DEFAULT '',
                    createdBy TEXT NOT NULL, sendPush INTEGER NOT NULL DEFAULT 1, remoteId TEXT, syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC',
                    createdAt INTEGER NOT NULL DEFAULT 0, updatedAt INTEGER NOT NULL DEFAULT 0
                )
            """.trimIndent())
            db.execSQL("CREATE INDEX IF NOT EXISTS index_announcements_audience ON announcements (audience)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_announcements_createdAt ON announcements (createdAt)")
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS operating_periods (
                    id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, status TEXT NOT NULL, startsAt INTEGER NOT NULL, endsAt INTEGER,
                    previousPeriodId TEXT, backupId TEXT NOT NULL, carrySubscribers INTEGER NOT NULL DEFAULT 0, carryRooms INTEGER NOT NULL DEFAULT 1,
                    carryPlans INTEGER NOT NULL DEFAULT 1, carryTemplates INTEGER NOT NULL DEFAULT 1, carrySettings INTEGER NOT NULL DEFAULT 1,
                    carryActiveSubscriptions INTEGER NOT NULL DEFAULT 0, createdBy TEXT NOT NULL, remoteId TEXT,
                    syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC', createdAt INTEGER NOT NULL DEFAULT 0, updatedAt INTEGER NOT NULL DEFAULT 0
                )
            """.trimIndent())
            db.execSQL("CREATE INDEX IF NOT EXISTS index_operating_periods_status ON operating_periods (status)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_operating_periods_startsAt ON operating_periods (startsAt)")
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS network_devices (
                    id TEXT NOT NULL PRIMARY KEY, subscriberId INTEGER, subscriberRemoteId TEXT, macAddress TEXT NOT NULL, ipAddress TEXT NOT NULL DEFAULT '',
                    hostname TEXT NOT NULL DEFAULT '', connectionState TEXT NOT NULL DEFAULT 'DISCONNECTED', firstSeenAt INTEGER NOT NULL DEFAULT 0,
                    lastSeenAt INTEGER NOT NULL DEFAULT 0, downloadBytes INTEGER NOT NULL DEFAULT 0, uploadBytes INTEGER NOT NULL DEFAULT 0,
                    simulated INTEGER NOT NULL DEFAULT 1, remoteId TEXT, syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC', updatedAt INTEGER NOT NULL DEFAULT 0
                )
            """.trimIndent())
            db.execSQL("CREATE INDEX IF NOT EXISTS index_network_devices_subscriberId ON network_devices (subscriberId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_network_devices_connectionState ON network_devices (connectionState)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_network_devices_simulated ON network_devices (simulated)")
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS router_commands (
                    id TEXT NOT NULL PRIMARY KEY, subscriberId INTEGER, subscriberRemoteId TEXT, action TEXT NOT NULL, status TEXT NOT NULL DEFAULT 'PENDING',
                    routerMode TEXT NOT NULL DEFAULT 'MOCK', reason TEXT NOT NULL, failureReason TEXT, requestedBy TEXT NOT NULL,
                    requestedAt INTEGER NOT NULL DEFAULT 0, completedAt INTEGER, remoteId TEXT, syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC', updatedAt INTEGER NOT NULL DEFAULT 0
                )
            """.trimIndent())
            db.execSQL("CREATE INDEX IF NOT EXISTS index_router_commands_subscriberId ON router_commands (subscriberId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_router_commands_status ON router_commands (status)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_router_commands_requestedAt ON router_commands (requestedAt)")
        }
    }

    private fun addSyncColumns(db: SupportSQLiteDatabase, table: String) {
        safeExec(db, "ALTER TABLE $table ADD COLUMN remoteId TEXT")
        safeExec(db, "ALTER TABLE $table ADD COLUMN ownerId TEXT")
        safeExec(db, "ALTER TABLE $table ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC'")
        safeExec(db, "ALTER TABLE $table ADD COLUMN lastSyncedAt INTEGER")
        safeExec(db, "ALTER TABLE $table ADD COLUMN deletedAt INTEGER")
    }

    private fun safeExec(db: SupportSQLiteDatabase, sql: String) {
        runCatching { db.execSQL(sql) }
            .onFailure { error ->
                val message = error.message.orEmpty()
                val duplicateOrExisting = message.contains("duplicate column", ignoreCase = true) ||
                    message.contains("already exists", ignoreCase = true)
                if (!duplicateOrExisting) throw error
            }
    }
}
