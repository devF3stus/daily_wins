package dev.example.auth

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object PasswordHasher {
    private const val ITERATIONS = 600_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_LENGTH_BYTES = 16
    private val random = SecureRandom()

    fun hashPassword(password: String): String {
        val salt = ByteArray(SALT_LENGTH_BYTES).also(random::nextBytes)
        val hash = derive(password, salt, ITERATIONS)
        return listOf(
            ITERATIONS.toString(),
            Base64.getEncoder().encodeToString(salt),
            Base64.getEncoder().encodeToString(hash),
        ).joinToString(":")
    }

    fun verifyPassword(password: String, storedHash: String): Boolean {
        val parts = storedHash.split(":")
        if (parts.size != 3) return false

        val iterations = parts[0].toIntOrNull() ?: return false
        if (iterations < 1) return false

        return try {
            val salt = Base64.getDecoder().decode(parts[1])
            val expectedHash = Base64.getDecoder().decode(parts[2])
            val actualHash = derive(password, salt, iterations)
            MessageDigest.isEqual(expectedHash, actualHash)
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    private fun derive(password: String, salt: ByteArray, iterations: Int): ByteArray {
        val passwordSpec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(passwordSpec)
                .encoded
        } finally {
            passwordSpec.clearPassword()
        }
    }
}
