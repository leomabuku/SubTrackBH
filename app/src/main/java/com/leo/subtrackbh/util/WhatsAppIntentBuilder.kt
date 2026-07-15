package com.leo.subtrackbh.util

import android.content.Intent
import android.net.Uri
import com.leo.subtrackbh.core.util.ValidationUtils

object WhatsAppIntentBuilder {
    fun build(phoneNumber: String, message: String): Intent {
        val phone = ValidationUtils.normalizePhone(phoneNumber)
            .removePrefix("+")
            .filter { it.isDigit() }
        return Intent(Intent.ACTION_VIEW).apply {
            data = Uri.parse("https://wa.me/$phone?text=${Uri.encode(message)}")
        }
    }
}
