package com.personal.financemanager.data

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DatabaseEncryptionStateTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun detectsMissingPlaintextAndEncryptedFiles() {
        val missing = folder.root.resolve("none.db")
        assertEquals(DatabaseEncryption.FileState.MISSING, DatabaseEncryption.fileState(missing))

        val plain = folder.newFile("plain.db").apply { writeBytes("SQLite format 3\u0000".toByteArray() + ByteArray(84)) }
        assertEquals(DatabaseEncryption.FileState.PLAINTEXT, DatabaseEncryption.fileState(plain))

        val encrypted = folder.newFile("enc.db").apply { writeBytes(ByteArray(100) { (it * 37).toByte() }) }
        assertEquals(DatabaseEncryption.FileState.ENCRYPTED, DatabaseEncryption.fileState(encrypted))
    }

    @Test
    fun keySpecUsesRawHexSyntax() {
        val spec = DatabaseEncryption.keySpec(ByteArray(32) { 0xAB.toByte() })
        assertEquals("x'" + "AB".repeat(32) + "'", spec)
    }
}
