package io.docvault.app.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Handles all cryptographic operations for DocVault:
 * - Android Keystore AES-256-GCM master key for local vault files & thumbnails
 * - PBKDF2WithHmacSHA256 + AES-256-GCM for user-controlled encrypted backups
 * - SHA-256 hashing for exact duplicate detection
 * - Secure wiping and cleanup of temporary decrypted files
 */
object VaultCrypto {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val MASTER_KEY_ALIAS = "docvault_master_aes_key_v1"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_IV_LENGTH = 12
    private const val GCM_TAG_BITS = 128

    private const val BACKUP_MAGIC = "DVLT1" // 5 bytes header
    private const val SALT_LENGTH = 16
    private const val PBKDF2_ITERATIONS = 210_000
    private const val KEY_LENGTH_BITS = 256

    private val secureRandom = SecureRandom()

    @Synchronized
    private fun getOrCreateMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(MASTER_KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        val spec = KeyGenParameterSpec.Builder(
            MASTER_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_LENGTH_BITS)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    fun encryptBytes(plainBytes: ByteArray): ByteArray {
        val key = getOrCreateMasterKey()
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plainBytes)

        val out = ByteArrayOutputStream(1 + iv.size + ciphertext.size)
        out.write(iv.size)
        out.write(iv)
        out.write(ciphertext)
        return out.toByteArray()
    }

    fun decryptBytes(encryptedBytes: ByteArray): ByteArray {
        require(encryptedBytes.size > 1 + GCM_IV_LENGTH) { "Invalid encrypted payload" }
        val ivLength = encryptedBytes[0].toInt() and 0xFF
        require(ivLength in 12..16 && encryptedBytes.size > 1 + ivLength) { "Corrupted IV length" }
        val iv = encryptedBytes.copyOfRange(1, 1 + ivLength)
        val ciphertext = encryptedBytes.copyOfRange(1 + ivLength, encryptedBytes.size)

        val key = getOrCreateMasterKey()
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    fun encryptToFile(plainBytes: ByteArray, destFile: File) {
        destFile.parentFile?.mkdirs()
        val encrypted = encryptBytes(plainBytes)
        destFile.writeBytes(encrypted)
    }

    fun decryptFromFile(srcFile: File): ByteArray {
        val encrypted = srcFile.readBytes()
        return decryptBytes(encrypted)
    }

    /**
     * Encrypts backup bytes with a user-supplied passphrase using PBKDF2WithHmacSHA256 + AES-256-GCM.
     * Pure JVM-compatible so it can be unit-tested without Android Keystore.
     */
    fun encryptWithPassphrase(plainBytes: ByteArray, passphrase: CharArray, output: OutputStream) {
        val salt = ByteArray(SALT_LENGTH).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(GCM_IV_LENGTH).also { secureRandom.nextBytes(it) }
        val key = deriveKeyFromPassphrase(passphrase, salt)

        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plainBytes)

        output.write(BACKUP_MAGIC.toByteArray(Charsets.US_ASCII))
        output.write(salt)
        output.write(iv)
        output.write(ciphertext)
        output.flush()
    }

    /**
     * Decrypts a passphrase-protected backup stream. Throws AEADBadTagException on wrong passphrase or tampering.
     */
    fun decryptWithPassphrase(input: InputStream, passphrase: CharArray): ByteArray {
        val allBytes = input.readBytes()
        val headerBytes = BACKUP_MAGIC.toByteArray(Charsets.US_ASCII)
        val minSize = headerBytes.size + SALT_LENGTH + GCM_IV_LENGTH + 16
        require(allBytes.size >= minSize) { "Backup file is too small or corrupted" }

        val magic = allBytes.copyOfRange(0, headerBytes.size)
        require(magic.contentEquals(headerBytes)) { "Unsupported or invalid DocVault backup format" }

        var offset = headerBytes.size
        val salt = allBytes.copyOfRange(offset, offset + SALT_LENGTH)
        offset += SALT_LENGTH
        val iv = allBytes.copyOfRange(offset, offset + GCM_IV_LENGTH)
        offset += GCM_IV_LENGTH
        val ciphertext = allBytes.copyOfRange(offset, allBytes.size)

        val key = deriveKeyFromPassphrase(passphrase, salt)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    private fun deriveKeyFromPassphrase(passphrase: CharArray, salt: ByteArray): SecretKey {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase, salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val secret = factory.generateSecret(spec)
            SecretKeySpec(secret.encoded, "AES")
        } finally {
            spec.clearPassword()
            passphrase.fill('\u0000')
        }
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun secureTempDir(context: Context): File {
        return File(context.cacheDir, "secure_tmp").apply { mkdirs() }
    }

    fun secureWipeFile(file: File?) {
        if (file == null || !file.exists()) return
        try {
            if (file.isFile) {
                val length = file.length()
                if (length > 0 && length <= 16 * 1024 * 1024) {
                    val zeros = ByteArray(minOf(length.toInt(), 8192))
                    file.outputStream().use { out ->
                        var remaining = length
                        while (remaining > 0) {
                            val chunk = minOf(remaining.toInt(), zeros.size)
                            out.write(zeros, 0, chunk)
                            remaining -= chunk
                        }
                    }
                }
            }
        } catch (_: Exception) {
        } finally {
            file.delete()
        }
    }

    fun cleanSecureTempDir(context: Context) {
        val dir = File(context.cacheDir, "secure_tmp")
        if (!dir.exists()) return
        dir.listFiles()?.forEach { secureWipeFile(it) }
    }
}
