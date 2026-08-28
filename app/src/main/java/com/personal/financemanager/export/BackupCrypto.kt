package com.personal.financemanager.export

import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

internal object BackupCrypto {
    private const val ITERATIONS = 210_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private const val HEADER = "MODIRIATMALI-BACKUP:1"

    fun encrypt(plainText: String, passphrase: CharArray): String {
        require(passphrase.size >= 8) { "رمز پشتیبان باید حداقل ۸ نویسه باشد" }
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val key = deriveKey(passphrase, salt, ITERATIONS)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(HEADER.toByteArray(StandardCharsets.UTF_8))
        val encrypted = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
        val encoder = Base64.getEncoder()
        return listOf(
            HEADER,
            "AES-256-GCM",
            "PBKDF2-HMAC-SHA256",
            ITERATIONS.toString(),
            encoder.encodeToString(salt),
            encoder.encodeToString(iv),
            encoder.encodeToString(encrypted)
        ).joinToString("\n")
    }

    fun decrypt(envelope: String, passphrase: CharArray): String {
        require(passphrase.size >= 8) { "رمز پشتیبان باید حداقل ۸ نویسه باشد" }
        val parts = envelope.trim().lineSequence().toList()
        require(parts.size == 7 && parts[0] == HEADER) { "فرمت فایل پشتیبان پشتیبانی نمی‌شود" }
        require(parts[1] == "AES-256-GCM" && parts[2] == "PBKDF2-HMAC-SHA256") {
            "تنظیمات رمزگذاری فایل معتبر نیست"
        }
        val iterations = parts[3].toIntOrNull() ?: error("تعداد تکرار KDF معتبر نیست")
        require(iterations in 100_000..1_000_000) { "تنظیمات رمزگذاری فایل معتبر نیست" }
        val decoder = Base64.getDecoder()
        val salt = decoder.decode(parts[4])
        val iv = decoder.decode(parts[5])
        val encrypted = decoder.decode(parts[6])
        require(salt.size == SALT_BYTES && iv.size == IV_BYTES) { "ساختار فایل پشتیبان معتبر نیست" }
        val key = deriveKey(passphrase, salt, iterations)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(HEADER.toByteArray(StandardCharsets.UTF_8))
        return String(cipher.doFinal(encrypted), StandardCharsets.UTF_8)
    }

    private fun deriveKey(passphrase: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(passphrase, salt, iterations, KEY_BITS)
        return try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            SecretKeySpec(bytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
