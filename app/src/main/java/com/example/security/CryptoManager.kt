package com.example.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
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

data class LockedNotePayload(
    val title: String,
    val content: String,
    val checklistItems: List<LockedChecklistEntry> = emptyList()
)

data class LockedChecklistEntry(
    val text: String,
    val isChecked: Boolean,
    val position: Int,
    val indentLevel: Int
)

object CryptoManager {
    private const val KEYSTORE_ALIAS = "notenode_vault_aes_key"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val AES_GCM = "AES/GCM/NoPadding"
    private const val PBKDF2_ALGO = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 100_000
    private const val GCM_TAG_BITS = 128
    private const val IV_LENGTH = 12

    private val secureRandom = SecureRandom()

    // Fallback in-memory test key used ONLY when AndroidKeyStore provider is unavailable (e.g. JVM unit tests)
    @Volatile
    private var jvmFallbackKey: SecretKey? = null

    fun generateSaltBase64(): String {
        val salt = ByteArray(16)
        secureRandom.nextBytes(salt)
        return Base64.encodeToString(salt, Base64.NO_WRAP)
    }

    fun hashSecret(secret: String, saltBase64: String): String {
        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        val spec = PBEKeySpec(secret.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
        val factory = SecretKeyFactory.getInstance(PBKDF2_ALGO)
        val hash = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return Base64.encodeToString(hash, Base64.NO_WRAP)
    }

    fun verifySecret(secret: String, saltBase64: String, expectedHashBase64: String): Boolean {
        if (saltBase64.isBlank() || expectedHashBase64.isBlank()) return false
        val actual = Base64.decode(hashSecret(secret, saltBase64), Base64.NO_WRAP)
        val expected = Base64.decode(expectedHashBase64, Base64.NO_WRAP)
        return MessageDigest.isEqual(actual, expected)
    }

    private fun getOrCreateVaultKey(): SecretKey {
        return try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGen.init(spec)
            keyGen.generateKey()
        } catch (_: Exception) {
            jvmFallbackKey ?: synchronized(this) {
                jvmFallbackKey ?: ByteArray(32).also {
                    secureRandom.nextBytes(it)
                }.let { SecretKeySpec(it, "AES") }.also { jvmFallbackKey = it }
            }
        }
    }

    fun encryptString(plaintext: String): String {
        val key = getOrCreateVaultKey()
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + encrypted.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    fun decryptString(encoded: String): String? {
        return try {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.isEmpty()) return null
            val ivLen = combined[0].toInt() and 0xFF
            if (ivLen <= 0 || combined.size <= 1 + ivLen) return null
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val cipherBytes = combined.copyOfRange(1 + ivLen, combined.size)
            val cipher = Cipher.getInstance(AES_GCM)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateVaultKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    fun encryptPayload(payload: LockedNotePayload): String {
        val arr = JSONArray()
        payload.checklistItems.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("text", item.text)
                    put("checked", item.isChecked)
                    put("pos", item.position)
                    put("indent", item.indentLevel)
                }
            )
        }
        val root = JSONObject().apply {
            put("title", payload.title)
            put("content", payload.content)
            put("checklist", arr)
        }
        return encryptString(root.toString())
    }

    fun decryptPayload(blob: String): LockedNotePayload? {
        val json = decryptString(blob) ?: return null
        return try {
            val root = JSONObject(json)
            val arr = root.optJSONArray("checklist") ?: JSONArray()
            val items = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        LockedChecklistEntry(
                            text = obj.optString("text", ""),
                            isChecked = obj.optBoolean("checked", false),
                            position = obj.optInt("pos", i),
                            indentLevel = obj.optInt("indent", 0)
                        )
                    )
                }
            }
            LockedNotePayload(
                title = root.optString("title", ""),
                content = root.optString("content", ""),
                checklistItems = items
            )
        } catch (_: Exception) {
            null
        }
    }

    fun encryptBytes(plainBytes: ByteArray): ByteArray {
        val key = getOrCreateVaultKey()
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val cipherText = cipher.doFinal(plainBytes)
        val out = ByteArray(1 + iv.size + cipherText.size)
        out[0] = iv.size.toByte()
        System.arraycopy(iv, 0, out, 1, iv.size)
        System.arraycopy(cipherText, 0, out, 1 + iv.size, cipherText.size)
        return out
    }

    fun decryptBytes(encryptedBytes: ByteArray): ByteArray? {
        return try {
            if (encryptedBytes.isEmpty()) return null
            val ivLen = encryptedBytes[0].toInt() and 0xFF
            if (ivLen <= 0 || encryptedBytes.size <= 1 + ivLen) return null
            val iv = encryptedBytes.copyOfRange(1, 1 + ivLen)
            val data = encryptedBytes.copyOfRange(1 + ivLen, encryptedBytes.size)
            val cipher = Cipher.getInstance(AES_GCM)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateVaultKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(data)
        } catch (_: Exception) {
            null
        }
    }

    fun encryptFileInPlace(file: File): Boolean {
        if (!file.exists()) return false
        return try {
            val plain = file.readBytes()
            val enc = encryptBytes(plain)
            file.writeBytes(enc)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun decryptFileInPlace(file: File): Boolean {
        if (!file.exists()) return false
        return try {
            val enc = file.readBytes()
            val plain = decryptBytes(enc) ?: return false
            file.writeBytes(plain)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun encryptWithPassword(plainBytes: ByteArray, password: String): ByteArray {
        val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_LENGTH).also { secureRandom.nextBytes(it) }
        val key = derivePasswordKey(password, salt)
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val cipherText = cipher.doFinal(plainBytes)
        val magic = "NNENC1".toByteArray(Charsets.US_ASCII)
        val out = ByteArray(magic.size + salt.size + iv.size + cipherText.size)
        var offset = 0
        System.arraycopy(magic, 0, out, offset, magic.size); offset += magic.size
        System.arraycopy(salt, 0, out, offset, salt.size); offset += salt.size
        System.arraycopy(iv, 0, out, offset, iv.size); offset += iv.size
        System.arraycopy(cipherText, 0, out, offset, cipherText.size)
        return out
    }

    fun decryptWithPassword(encryptedBytes: ByteArray, password: String): ByteArray? {
        return try {
            val magic = "NNENC1".toByteArray(Charsets.US_ASCII)
            if (encryptedBytes.size <= magic.size + 16 + IV_LENGTH) return null
            val header = encryptedBytes.copyOfRange(0, magic.size)
            if (!header.contentEquals(magic)) return null
            var offset = magic.size
            val salt = encryptedBytes.copyOfRange(offset, offset + 16); offset += 16
            val iv = encryptedBytes.copyOfRange(offset, offset + IV_LENGTH); offset += IV_LENGTH
            val cipherText = encryptedBytes.copyOfRange(offset, encryptedBytes.size)
            val key = derivePasswordKey(password, salt)
            val cipher = Cipher.getInstance(AES_GCM)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(cipherText)
        } catch (_: Exception) {
            null
        }
    }

    fun isPasswordEncryptedPackage(bytes: ByteArray): Boolean {
        val magic = "NNENC1".toByteArray(Charsets.US_ASCII)
        return bytes.size > magic.size && bytes.copyOfRange(0, magic.size).contentEquals(magic)
    }

    private fun derivePasswordKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
        val factory = SecretKeyFactory.getInstance(PBKDF2_ALGO)
        val keyBytes = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(keyBytes, "AES")
    }
}
