package com.leo.subtrackbh.util

import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberStatus

object CsvImporter {
    /**
     * Expected format (Header optional):
     * Full Name, Phone, Room, Start Date (YYYY-MM-DD), Duration (Days), Notes
     */
    fun parseSubscribers(csvData: String): List<SubscriberEntity> {
        val lines = csvData.lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()

        val subscribers = mutableListOf<SubscriberEntity>()
        
        // Skip header if it contains "Name" or "Phone"
        val startAt = if (lines[0].contains("Name", ignoreCase = true) || lines[0].contains("Phone", ignoreCase = true)) 1 else 0

        for (i in startAt until lines.size) {
            try {
                val parts = parseCsvLine(lines[i])
                if (parts.size < 3) continue

                val fullName = parts.getOrNull(0)?.trim() ?: continue
                val phone = parts.getOrNull(1)?.trim() ?: ""
                val room = parts.getOrNull(2)?.trim() ?: "Unassigned"
                val startDateStr = parts.getOrNull(3)?.trim() ?: ""
                val durationStr = parts.getOrNull(4)?.trim() ?: "30"
                val notes = parts.getOrNull(5)?.trim() ?: ""

                val startMillis = DateUtils.parseIsoDate(startDateStr) ?: System.currentTimeMillis()
                val duration = durationStr.toIntOrNull() ?: 30

                subscribers.add(
                    SubscriberEntity(
                        fullName = fullName,
                        phoneNumber = phone,
                        roomLabel = room,
                        subscriptionStartDateMillis = startMillis,
                        billingDurationDays = duration,
                        status = SubscriberStatus.ACTIVE,
                        notes = notes,
                        importedStatusLabel = "Imported from Excel"
                    )
                )
            } catch (e: Exception) {
                // Skip malformed lines
            }
        }
        return subscribers
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        var currentPart = StringBuilder()
        var inQuotes = false
        
        for (char in line) {
            when {
                char == '\"' -> inQuotes = !inQuotes
                char == ',' && !inQuotes -> {
                    result.add(currentPart.toString())
                    currentPart = StringBuilder()
                }
                else -> currentPart.append(char)
            }
        }
        result.add(currentPart.toString())
        return result
    }
}
