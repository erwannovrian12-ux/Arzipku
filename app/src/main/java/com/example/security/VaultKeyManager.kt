package com.example.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VaultKeyManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "arzipku_db_master_key"
        private const val PREFS_NAME = "arzipku_keystore_wrap"
        private const val KEY_WRAPPED_DB_PASS = "wrapped_db_pass"
        private const val KEY_DB_PASS_IV = "db_pass_iv"
        private const val AES_GCM_MODE = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val PASSPHRASE_BYTE_LEN = 32
        private const val PBKDF2_ITERATIONS = 120_000
    }

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    @Synchronized
    fun getOrCreateDatabasePassphrase(): ByteArray {
        val wrappedB64 = prefs.getString(KEY_WRAPPED_DB_PASS, null)
        val ivB64 = prefs.getString(KEY_DB_PASS_IV, null)

        if (wrappedB64 != null && ivB64 != null) {
            return runCatching {
                val encrypted = Base64.decode(wrappedB64, Base64.NO_WRAP)
                val iv = Base64.decode(ivB64, Base64.NO_WRAP)
                val cipher = Cipher.getInstance(AES_GCM_MODE)
                cipher.init(Cipher.DECRYPT_MODE, getOrCreateAesKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
                cipher.doFinal(encrypted)
            }.getOrElse {
                generateAndStorePassphrase()
            }
        }
        return generateAndStorePassphrase()
    }

    private fun generateAndStorePassphrase(): ByteArray {
        val rawPassphrase = ByteArray(PASSPHRASE_BYTE_LEN)
        SecureRandom().nextBytes(rawPassphrase)
        // Encode as hex/base64 ASCII bytes for predictable SQLCipher key compatibility
        val passphraseString = Base64.encodeToString(rawPassphrase, Base64.NO_WRAP)
        val passphraseBytes = passphraseString.toByteArray(Charsets.UTF_8)

        val cipher = Cipher.getInstance(AES_GCM_MODE)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateAesKey())
        val encrypted = cipher.doFinal(passphraseBytes)
        val iv = cipher.iv

        prefs.edit {
            putString(KEY_WRAPPED_DB_PASS, Base64.encodeToString(encrypted, Base64.NO_WRAP))
            putString(KEY_DB_PASS_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
        }
        rawPassphrase.fill(0)
        return passphraseBytes
    }

    private fun getOrCreateAesKey(): SecretKey {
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
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    fun generatePinSalt(): String {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        return Base64.encodeToString(salt, Base64.NO_WRAP)
    }

    fun hashPin(pin: String, saltB64: String): String {
        val salt = Base64.decode(saltB64, Base64.NO_WRAP)
        val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val hash = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return Base64.encodeToString(hash, Base64.NO_WRAP)
    }

    fun verifyPin(pin: String, saltB64: String, expectedHashB64: String): Boolean {
        val actual = hashPin(pin, saltB64)
        return java.security.MessageDigest.isEqual(
            actual.toByteArray(Charsets.UTF_8),
            expectedHashB64.toByteArray(Charsets.UTF_8)
        )
    }
}
