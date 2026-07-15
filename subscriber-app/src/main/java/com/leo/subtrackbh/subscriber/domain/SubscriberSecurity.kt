package com.leo.subtrackbh.subscriber.domain

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

object SubscriberPinHasher {
    private const val VERSION = "v2"

    fun hash(pin: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val digest = digest(salt, pin)
        return "$VERSION${'$'}${Base64.getEncoder().withoutPadding().encodeToString(salt)}${'$'}${hex(digest)}"
    }

    fun verify(pin: String, stored: String): Boolean {
        val parts = stored.split("$")
        if (parts.size != 3 || parts[0] != VERSION) return false
        val salt = runCatching { Base64.getDecoder().decode(parts[1]) }.getOrNull() ?: return false
        return hex(digest(salt, pin)) == parts[2]
    }

    fun validPin(pin: String): Boolean =
        pin.length in 4..6 && pin.all { it.isDigit() }

    private fun digest(salt: ByteArray, pin: String): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(salt + pin.toByteArray(Charsets.UTF_8))

    private fun hex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02x".format(it) }
}

object SubscriberPhoneNormalizer {
    fun normalize(value: String): String {
        val compact = value.trim().replace(" ", "").replace("-", "").replace("(", "").replace(")", "")
        val digits = compact.filter { it.isDigit() }
        return when {
            compact.startsWith("+") -> "+$digits"
            digits.startsWith("260") && digits.length >= 12 -> "+$digits"
            digits.startsWith("0") && digits.length == 10 -> "+260${digits.drop(1)}"
            digits.length == 9 -> "+260$digits"
            else -> compact
        }
    }
}
