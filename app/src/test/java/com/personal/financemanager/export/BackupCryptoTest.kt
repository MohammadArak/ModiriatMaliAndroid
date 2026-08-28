package com.personal.financemanager.export

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class BackupCryptoTest {
    @Test
    fun encryptedBackupRoundTripsPersianData() {
        val source = "{\"title\":\"مدیریت مالی\",\"amount\":1250000}"
        val password = "strong-pass-123".toCharArray()
        val encrypted = BackupCrypto.encrypt(source, password)

        assertNotEquals(source, encrypted)
        assertEquals(source, BackupCrypto.decrypt(encrypted, password))
    }

    @Test(expected = Exception::class)
    fun wrongPasswordCannotDecryptBackup() {
        val encrypted = BackupCrypto.encrypt("sensitive", "correct-pass".toCharArray())
        BackupCrypto.decrypt(encrypted, "wrong-pass-1".toCharArray())
    }

    @Test(expected = IllegalArgumentException::class)
    fun shortPasswordIsRejected() {
        BackupCrypto.encrypt("sensitive", "short".toCharArray())
    }
}
