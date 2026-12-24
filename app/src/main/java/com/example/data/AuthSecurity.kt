package com.example.data

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

object AuthSecurity {
    private const val TOKEN_PREFIX = "basij://member/"
    private const val TOKEN_CHARS = "abcdefghjkmnpqrstuvwxyz23456789"
    private val random = SecureRandom()

    const val DEFAULT_INITIAL_ADMIN_PASS = "1405"
    private const val HIDDEN_ADMIN_SALT = "p5_hidden_admin_v1"
    private const val HIDDEN_ADMIN_HASH = "45ecdf2079cc6467879850a549fe841619534db54c2f84177c74522aed5376d8"

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPassword(password: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$salt:$password".toByteArray(Charsets.UTF_8)
        return digest.digest(input).joinToString("") { "%02x".format(it) }
    }

    fun verifyPassword(input: String, salt: String, expectedHash: String): Boolean {
        if (salt.isBlank() || expectedHash.isBlank()) return false
        val actual = hashPassword(input, salt).toByteArray(Charsets.UTF_8)
        val expected = expectedHash.toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(actual, expected)
    }

    fun isHiddenAdminCode(rawInput: String): Boolean {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return false
        return verifyPassword(trimmed, HIDDEN_ADMIN_SALT, HIDDEN_ADMIN_HASH)
    }

    fun generateMemberAccessAddress(): String {
        val code = buildString(8) {
            repeat(8) {
                append(TOKEN_CHARS[random.nextInt(TOKEN_CHARS.length)])
            }
        }
        return "$TOKEN_PREFIX$code"
    }

    fun normalizeAccessAddress(raw: String): String {
        val trimmed = raw.trim().lowercase()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith(TOKEN_PREFIX)) {
            trimmed
        } else {
            val cleaned = trimmed.removePrefix("https://").removePrefix("http://")
                .removePrefix("member/").removePrefix("u/").trim('/')
            if (cleaned.contains("://")) trimmed else "$TOKEN_PREFIX$cleaned"
        }
    }
}
