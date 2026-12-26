package com.example.linkpad.data.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Hardened Vault PIN hasher using PBKDF2WithHmacSHA256 (65,536 iterations, 16-byte random salt).
 * Keeps transparent verification for legacy SHA-256 hashes so existing users can upgrade smoothly.
 */
object PinHasher {

    private const val SALT_BYTES = 16
    private const val PIN_LENGTH = 4
    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 65_536
    private const val PBKDF2_KEY_BITS = 256
    const val PBKDF2_PREFIX = "pbkdf2_sha256$"

    const val MAX_FAILED_ATTEMPTS = 5
    const val LOCKOUT_DURATION_MS = 30_000L

    fun isValidPinFormat(pin: String): Boolean =
        pin.length == PIN_LENGTH && pin.all { it.isDigit() }

    fun generateSaltHex(): String {
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        return salt.toHex()
    }

    fun hashPin(pin: String, saltHex: String): String {
        val saltBytes = hexToBytes(saltHex)
        val spec = PBEKeySpec(pin.toCharArray(), saltBytes, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
            val hash = factory.generateSecret(spec).encoded
            "$PBKDF2_PREFIX$PBKDF2_ITERATIONS$${hash.toHex()}"
        } finally {
            spec.clearPassword()
        }
    }

    fun hashPinLegacySha256(pin: String, saltHex: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$saltHex:$pin".toByteArray(Charsets.UTF_8)
        return digest.digest(input).toHex()
    }

    fun isLegacyHash(expectedHash: String): Boolean =
        !expectedHash.startsWith(PBKDF2_PREFIX)

    fun verifyPin(pin: String, saltHex: String, expectedHash: String): Boolean {
        if (saltHex.isBlank() || expectedHash.isBlank()) return false
        return if (expectedHash.startsWith(PBKDF2_PREFIX)) {
            val actual = verifyPbkdf2(pin, saltHex, expectedHash)
            actual
        } else {
            val actual = hashPinLegacySha256(pin, saltHex).toByteArray(Charsets.UTF_8)
            val expected = expectedHash.toByteArray(Charsets.UTF_8)
            MessageDigest.isEqual(actual, expected)
        }
    }

    private fun verifyPbkdf2(pin: String, saltHex: String, stored: String): Boolean {
        val parts = stored.split("$")
        if (parts.size != 3) return false
        val iterations = parts[1].toIntOrNull() ?: return false
        val expectedHex = parts[2]
        val saltBytes = hexToBytes(saltHex)
        val spec = PBEKeySpec(pin.toCharArray(), saltBytes, iterations, PBKDF2_KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
            val computed = factory.generateSecret(spec).encoded.toHex().toByteArray(Charsets.UTF_8)
            MessageDigest.isEqual(computed, expectedHex.toByteArray(Charsets.UTF_8))
        } catch (_: Exception) {
            false
        } finally {
            spec.clearPassword()
        }
    }

    fun computeLockoutRemainingMs(lockoutUntilMs: Long, nowMs: Long = System.currentTimeMillis()): Long =
        (lockoutUntilMs - nowMs).coerceAtLeast(0L)

    private fun ByteArray.toHex(): String = joinToString(separator = "") { byte ->
        "%02x".format(byte)
    }

    private fun hexToBytes(hex: String): ByteArray {
        val isValidHex = hex.isNotEmpty() && hex.length % 2 == 0 && hex.all {
            it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F'
        }
        return if (isValidHex) {
            ByteArray(hex.length / 2) { i ->
                hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        } else {
            hex.toByteArray(Charsets.UTF_8)
        }
    }
}
