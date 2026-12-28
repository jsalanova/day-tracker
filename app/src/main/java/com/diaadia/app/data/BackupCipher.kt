package com.diaadia.app.data

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

internal object BackupCipher {
    // Version 1 fixes the KDF cost, header sizes and payload layout.
    private val magic = "DIAADIA\u0001".toByteArray()
    private const val SALT = 16
    private const val NONCE = 12
    private const val TAG = 16
    private val headerSize = magic.size + SALT + NONCE
    const val MAX_PAYLOAD = 8 * 1024 * 1024

    fun encrypt(payload: ByteArray, password: CharArray): ByteArray {
        require(payload.size <= MAX_PAYLOAD)
        val header = magic + ByteArray(SALT + NONCE).also { SecureRandom().nextBytes(it) }
        return header + cipher(Cipher.ENCRYPT_MODE, password, header).doFinal(payload)
    }

    fun decrypt(input: InputStream, password: CharArray): ByteArray {
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count == -1) break
            require(count > 0 && bytes.size() + count <= MAX_PAYLOAD + headerSize + TAG)
            bytes.write(buffer, 0, count)
        }
        val file = bytes.toByteArray()
        require(file.size >= headerSize + TAG && file.copyOf(magic.size).contentEquals(magic))
        val header = file.copyOf(headerSize)
        // Do not expose any plaintext until the whole file has authenticated.
        return cipher(Cipher.DECRYPT_MODE, password, header).doFinal(file, headerSize, file.size - headerSize)
    }

    private fun cipher(mode: Int, password: CharArray, header: ByteArray): Cipher {
        require(password.isNotEmpty())
        val salt = header.copyOfRange(magic.size, magic.size + SALT)
        val nonce = header.copyOfRange(magic.size + SALT, headerSize)
        val spec = PBEKeySpec(password, salt, 600_000, 256)
        val key = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
        return try {
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG * 8, nonce))
                updateAAD(header)
            }
        } finally {
            key.fill(0)
        }
    }
}
