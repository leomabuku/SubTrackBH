package com.leo.subtrackbh.core.domain.model

import com.leo.subtrackbh.core.data.local.entity.ReminderChannel
import com.leo.subtrackbh.core.data.local.entity.ReminderStatus

data class ReminderLog(
    val id: Long,
    val subscriberId: Long,
    val templateKey: String,
    val channel: ReminderChannel,
    val status: ReminderStatus,
    val messagePreview: String,
    val createdAt: Long
)
