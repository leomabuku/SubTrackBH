package com.leo.subtrackbh.core.util

object ValidationUtils {
    fun required(value: String, fieldName: String): String? =
        if (value.isBlank()) "$fieldName is required" else null

    fun money(value: String, fieldName: String): String? {
        val parsed = value.toDoubleOrNull()
        return when {
            value.isBlank() -> "$fieldName is required"
            parsed == null -> "$fieldName must be a valid number"
            parsed < 0.0 -> "$fieldName cannot be negative"
            else -> null
        }
    }

    fun positiveDays(value: String): String? {
        val parsed = value.toIntOrNull()
        return when {
            value.isBlank() -> "Billing days are required"
            parsed == null -> "Billing days must be a whole number"
            parsed <= 0 -> "Billing days must be at least 1"
            parsed > 365 -> "Billing days cannot exceed 365"
            else -> null
        }
    }

    fun normalizePhone(value: String): String =
        value.trim().replace(" ", "").replace("-", "")

    fun displayName(value: String): String =
        value.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .joinToString(" ") { part ->
                part.lowercase().replaceFirstChar { char -> char.uppercase() }
            }

    fun normalizeZambianPhone(value: String): String {
        val compact = normalizePhone(value)
            .replace("(", "")
            .replace(")", "")
        val digits = compact.filter { it.isDigit() }
        return when {
            compact.startsWith("+") -> "+$digits"
            digits.startsWith("260") && digits.length >= 12 -> "+$digits"
            digits.startsWith("0") && digits.length == 10 -> "+260${digits.drop(1)}"
            digits.length == 9 -> "+260$digits"
            else -> compact
        }
    }

    fun isUsablePhone(value: String): Boolean {
        val normalized = normalizePhone(value)
        return normalized.length >= 7 && normalized.any { it.isDigit() }
    }

    fun optionalPhone(value: String): String? =
        if (value.isBlank() || isUsablePhone(normalizeZambianPhone(value))) null else "Enter a usable phone number or leave it blank"
}
