package com.leo.subtrackbh.core.security.pin

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

object PinHasher {
    private const val SALT_LENGTH = 16
    private const val ITERATIONS = 1000

    fun hash(pin: String): String {
        val random = SecureRandom()
        val salt = ByteArray(SALT_LENGTH)
        random.nextBytes(salt)
        
        val saltedHash = performHash(pin, salt)
        val saltBase64 = Base64.getEncoder().encodeToString(salt)
        val hashBase64 = Base64.getEncoder().encodeToString(saltedHash)
        
        return "$saltBase64:$hashBase64"
    }

    fun verify(pin: String, storedHash: String): Boolean {
        if (!storedHash.contains(":")) {
            // Legacy unsalted SHA-256 for transition
            return legacySha256(pin) == storedHash
        }
        
        return try {
            val parts = storedHash.split(":")
            val salt = Base64.getDecoder().decode(parts[0])
            val hash = Base64.getDecoder().decode(parts[1])
            
            val computedHash = performHash(pin, salt)
            computedHash.contentEquals(hash)
        } catch (e: Exception) {
            false
        }
    }

    private fun performHash(pin: String, salt: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        var result = md.digest(pin.toByteArray())
        
        repeat(ITERATIONS - 1) {
            md.update(result)
            result = md.digest()
        }
        return result
    }

    private fun legacySha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
