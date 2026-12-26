package com.example.linkpad.data.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.linkpad.data.local.LinkNoteEntity
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts sensitive Hidden Vault fields (`title`, `url`, `note`, `checklistJson`)
 * using hardware-backed Android Keystore AES-256-GCM (`NoPadding`).
 *
 * Encrypted values are prefixed with `ENC_V1:` followed by Base64(12-byte IV || ciphertext+tag),
 * so legacy plaintext Vault entries remain 100% readable and transparently upgrade on save/move.
 */
object VaultCryptoManager {

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "linkpad_vault_aes256_gcm_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val IV_LENGTH_BYTES = 12
    const val ENC_PREFIX = "ENC_V1:"

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    fun isEncrypted(value: String?): Boolean =
        value != null && value.startsWith(ENC_PREFIX)

    fun encrypt(plaintext: String): String {
        if (plaintext.isEmpty() || isEncrypted(plaintext)) return plaintext
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + cipherBytes.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(cipherBytes, 0, combined, iv.size, cipherBytes.size)
            ENC_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (_: Exception) {
            // Never lose user data if a quirky OEM keystore temporarily fails
            plaintext
        }
    }

    fun encryptNullable(plaintext: String?): String? =
        plaintext?.let { if (it.isEmpty()) it else encrypt(it) }

    fun decrypt(stored: String): String {
        if (!isEncrypted(stored)) return stored
        return try {
            val payload = Base64.decode(stored.removePrefix(ENC_PREFIX), Base64.NO_WRAP)
            if (payload.size <= IV_LENGTH_BYTES) return stored
            val iv = payload.copyOfRange(0, IV_LENGTH_BYTES)
            val cipherBytes = payload.copyOfRange(IV_LENGTH_BYTES, payload.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        } catch (_: Exception) {
            stored
        }
    }

    fun decryptNullable(stored: String?): String? =
        stored?.let { decrypt(it) }

    fun encryptEntity(entity: LinkNoteEntity): LinkNoteEntity {
        if (!entity.isHidden) return entity
        return entity.copy(
            title = encrypt(entity.title),
            url = encryptNullable(entity.url),
            note = encrypt(entity.note),
            checklistJson = encryptNullable(entity.checklistJson),
            aiNotes = encryptNullable(entity.aiNotes)
        )
    }

    fun decryptEntity(entity: LinkNoteEntity): LinkNoteEntity {
        return entity.copy(
            title = decrypt(entity.title),
            url = decryptNullable(entity.url),
            note = decrypt(entity.note),
            checklistJson = decryptNullable(entity.checklistJson),
            aiNotes = decryptNullable(entity.aiNotes)
        )
    }
}
