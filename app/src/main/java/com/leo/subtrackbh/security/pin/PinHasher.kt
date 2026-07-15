package com.leo.subtrackbh.security.pin

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

object PinHasher {
    private const val VERSION = "v2"
    private const val LEGACY_PREFIX = "subtrack-bh:"

    fun hash(pin: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val bytes = digest(salt, pin)
        return listOf(
            VERSION,
            Base64.getEncoder().withoutPadding().encodeToString(salt),
            bytes.joinToString("") { "%02x".format(it) }
        ).joinToString("$")
    }

    fun verify(pin: String, hash: String): Boolean {
        if (hash.isBlank()) return false
        val parts = hash.split("$")
        if (parts.size == 3 && parts[0] == VERSION) {
            val salt = runCatching { Base64.getDecoder().decode(parts[1]) }.getOrNull() ?: return false
            return digest(salt, pin).joinToString("") { "%02x".format(it) } == parts[2]
        }
        return legacyHash(pin) == hash
    }

    private fun digest(salt: ByteArray, pin: String): ByteArray =
        MessageDigest.getInstance("SHA-256")
            .digest(salt + pin.toByteArray(Charsets.UTF_8))

    private fun legacyHash(pin: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest("$LEGACY_PREFIX$pin".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
