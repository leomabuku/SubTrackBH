package com.leo.subtrackbh.core.domain.model

data class MessageTemplate(
    val id: Long,
    val key: String,
    val title: String,
    val body: String,
    val isDefault: Boolean
)
