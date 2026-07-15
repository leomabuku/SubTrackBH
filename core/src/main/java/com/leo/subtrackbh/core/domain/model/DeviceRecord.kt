package com.leo.subtrackbh.core.domain.model

import com.leo.subtrackbh.core.data.local.entity.DeviceStatus
import com.leo.subtrackbh.core.data.local.entity.DeviceType

data class DeviceRecord(
    val id: Long,
    val subscriberId: Long,
    val deviceName: String,
    val macAddress: String,
    val deviceType: DeviceType,
    val status: DeviceStatus,
    val notes: String
)
