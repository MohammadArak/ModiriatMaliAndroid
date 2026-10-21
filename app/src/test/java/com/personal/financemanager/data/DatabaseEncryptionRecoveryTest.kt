package com.personal.financemanager.data

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class DatabaseEncryptionRecoveryTest {
    @Test fun unavailableKeyPreservesEncryptedFileSidecarsAndWrappedKey() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val name = "unavailable-key.db"
        val file = context.getDatabasePath(name)
        file.parentFile!!.mkdirs()
        val bytes = ByteArray(128) { (it * 17).toByte() }
        file.writeBytes(bytes)
        val wal = java.io.File(file.path + "-wal").apply { writeText("retained WAL") }
        val prefs = context.getSharedPreferences("finance_db_key", Context.MODE_PRIVATE)
        prefs.edit().putString("wrapped_key_v1", "unavailable-test-key").commit()

        assertThrows(IllegalStateException::class.java) { DatabaseEncryption.openHelperFactory(context, name) }

        assertArrayEquals(bytes, file.readBytes())
        assertEquals("retained WAL", wal.readText())
        assertEquals("unavailable-test-key", prefs.getString("wrapped_key_v1", null))
        assertEquals(DatabaseEncryption.FileState.ENCRYPTED, DatabaseEncryption.fileState(file))
    }
}
