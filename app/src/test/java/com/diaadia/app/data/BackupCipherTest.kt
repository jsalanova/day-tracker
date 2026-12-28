package com.diaadia.app.data

import java.security.GeneralSecurityException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupCipherTest {
    @Test fun rotationPreservesLastSevenAndSkipsReusedDocumentIds() {
        val history = listOf("old file9") + (1..9).map { "hash$it file$it" }
        val deleted = mutableListOf<String>()
        val kept = rotateBackups(history) { hash, uri -> deleted.add("$hash $uri") }
        assertEquals(listOf("hash1 file1", "hash2 file2"), deleted)
        assertEquals(history.takeLast(7), kept)
    }

    @Test fun incompleteCopyFailsFingerprintComparison() {
        val data = ByteArray(8193) { it.toByte() }
        assertFalse(fingerprint(data.inputStream()) == fingerprint(data.copyOf(8192).inputStream()))
    }

    private val password = "contraseña larga 🔑".toCharArray()
    private val payload = "Diario\n¡Un buen día!".toByteArray()

    @Test
    fun eachCopyIsRandomizedAndCanBeDecrypted() {
        val file = BackupCipher.encrypt(payload, password)
        assertFalse(file.contentEquals(BackupCipher.encrypt(payload, password)))
        assertArrayEquals(payload, BackupCipher.decrypt(file.inputStream(), password))
    }

    @Test
    fun rejectsWrongPasswordAndChangedOrTruncatedFiles() {
        val file = BackupCipher.encrypt(payload, password)
        assertThrows(GeneralSecurityException::class.java) {
            BackupCipher.decrypt(file.inputStream(), "incorrecta".toCharArray())
        }
        assertThrows(GeneralSecurityException::class.java) {
            BackupCipher.decrypt(file.copyOf(file.size - 1).inputStream(), password)
        }
        file[file.lastIndex] = (file.last().toInt() xor 1).toByte()
        assertThrows(GeneralSecurityException::class.java) {
            BackupCipher.decrypt(file.inputStream(), password)
        }
    }
}
