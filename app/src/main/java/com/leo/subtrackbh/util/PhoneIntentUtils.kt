package com.leo.subtrackbh.util

import android.content.Intent
import android.net.Uri

object PhoneIntentUtils {
    fun smsIntent(phoneNumber: String, message: String): Intent =
        Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:${Uri.encode(phoneNumber)}")
            putExtra("sms_body", message)
        }

    fun shareTextIntent(title: String, text: String): Intent =
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
}
