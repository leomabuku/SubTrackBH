package com.leo.subtrackbh.core.domain.sync

enum class SyncDecision { APPLY_REMOTE, KEEP_LOCAL, CONFLICT }

object SyncConflictPolicy {
    fun decide(
        localExists: Boolean,
        localUpdatedAt: Long,
        localHasPendingChanges: Boolean,
        remoteUpdatedAt: Long,
        financialRecord: Boolean
    ): SyncDecision {
        if (!localExists) return SyncDecision.APPLY_REMOTE
        if (localHasPendingChanges && financialRecord && remoteUpdatedAt != localUpdatedAt) return SyncDecision.CONFLICT
        if (localHasPendingChanges && localUpdatedAt >= remoteUpdatedAt) return SyncDecision.KEEP_LOCAL
        return if (remoteUpdatedAt > localUpdatedAt) SyncDecision.APPLY_REMOTE else SyncDecision.KEEP_LOCAL
    }
}
