package io.docvault.app.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.crypto.AEADBadTagException

class VaultCryptoBackupTest {

    @Test
    fun `passphrase backup encryption and decryption roundtrip succeeds`() {
        val payload = "Sensitive Aadhaar & Tax PDF Bytes".toByteArray(Charsets.UTF_8)
        val passphrase = "correct-horse-battery-staple".toCharArray()

        val out = ByteArrayOutputStream()
        VaultCrypto.encryptWithPassphrase(payload, passphrase, out)

        val decrypted = VaultCrypto.decryptWithPassphrase(
            ByteArrayInputStream(out.toByteArray()),
            "correct-horse-battery-staple".toCharArray()
        )
        assertArrayEquals(payload, decrypted)
    }

    @Test
    fun `wrong passphrase throws AEADBadTagException`() {
        val payload = "Private Document".toByteArray(Charsets.UTF_8)
        val out = ByteArrayOutputStream()
        VaultCrypto.encryptWithPassphrase(payload, "my-secret-pass".toCharArray(), out)

        assertThrows(AEADBadTagException::class.java) {
            VaultCrypto.decryptWithPassphrase(
                ByteArrayInputStream(out.toByteArray()),
                "wrong-passphrase".toCharArray()
            )
        }
    }

    @Test
    fun `sha256Hex is deterministic`() {
        val h1 = VaultCrypto.sha256Hex("hello".toByteArray())
        val h2 = VaultCrypto.sha256Hex("hello".toByteArray())
        assertEquals(64, h1.length)
        assertEquals(h1, h2)
    }
}
