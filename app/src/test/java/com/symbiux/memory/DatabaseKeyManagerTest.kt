package com.symbiux.memory

import com.symbiux.memory.data.security.DatabaseKeyManager
import com.symbiux.memory.data.security.KeyLoadResult
import com.symbiux.memory.data.security.KeyWrapper
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

// Tests key generation, wrapped storage, and refusal to wipe an existing database on key error.
class DatabaseKeyManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    // Simple reversible XOR fake used only in this unit test to stand in for Android Keystore.
    private class TestWrapper(var shouldFailDecrypt: Boolean = false) : KeyWrapper {
        override fun encrypt(plainBytes: ByteArray): ByteArray =
            ByteArray(plainBytes.size) { i -> (plainBytes[i].toInt() xor 0x5A).toByte() }

        override fun decrypt(blob: ByteArray): ByteArray {
            if (shouldFailDecrypt) throw IllegalStateException("Keystore key lost")
            return ByteArray(blob.size) { i -> (blob[i].toInt() xor 0x5A).toByte() }
        }
    }

    @Test
    fun `creates 256 bit key wrapped on disk and reloads identical key`() {
        val keyFile = tempFolder.root.resolve("memory_db_key.bin")
        val dbFile = tempFolder.root.resolve("memory_encrypted.db")
        val wrapper = TestWrapper()
        val manager = DatabaseKeyManager(keyFile, dbFile, wrapper)

        val first = manager.loadOrCreateKey() as KeyLoadResult.Ready
        assertEquals(32, first.keyBytes.size)
        assertTrue(keyFile.exists())
        // Wrapped file must not store the plain key bytes directly.
        assertFalse(keyFile.readBytes().contentEquals(first.keyBytes))

        val second = manager.loadOrCreateKey() as KeyLoadResult.Ready
        assertArrayEquals(first.keyBytes, second.keyBytes)
    }

    @Test
    fun `key unwrap failure returns error and never deletes database or key file`() {
        val keyFile = tempFolder.root.resolve("memory_db_key.bin")
        val dbFile = tempFolder.root.resolve("memory_encrypted.db")
        val wrapper = TestWrapper()
        val manager = DatabaseKeyManager(keyFile, dbFile, wrapper)

        // Create key first while no database exists yet, then simulate a saved database.
        assertTrue(manager.loadOrCreateKey() is KeyLoadResult.Ready)
        dbFile.writeText("encrypted-data")

        // Simulate Keystore invalidation or lost hardware key.
        wrapper.shouldFailDecrypt = true
        val result = manager.loadOrCreateKey()
        assertTrue(result is KeyLoadResult.Error)
        assertTrue("Existing database must remain untouched", dbFile.exists())
        assertTrue("Existing key file must remain untouched", keyFile.exists())
        assertEquals("encrypted-data", dbFile.readText())
    }

    @Test
    fun `missing key file with existing database refuses silent recreation`() {
        val keyFile = tempFolder.root.resolve("memory_db_key.bin")
        val dbFile = tempFolder.root.resolve("memory_encrypted.db").apply { writeText("existing-db") }
        val manager = DatabaseKeyManager(keyFile, dbFile, TestWrapper())

        val result = manager.loadOrCreateKey()
        assertTrue(result is KeyLoadResult.Error)
        assertFalse("Must not create a new key file", keyFile.exists())
        assertEquals("existing-db", dbFile.readText())
    }
}
