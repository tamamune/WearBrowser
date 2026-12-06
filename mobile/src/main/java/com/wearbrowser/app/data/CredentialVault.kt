package com.wearbrowser.app.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class SavedCredential(
    val id: String,
    val label: String,
    val url: String,
    val username: String,
    val password: String
)

/**
 * Android Keystore (AES/GCM/NoPadding) を用いてログイン情報を暗号化保存するボールト。
 */
object CredentialVault {
    private const val KEY_ALIAS = "wearbrowser_cred_vault_key"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val PREFS_NAME = "credential_vault_prefs"
    private const val KEY_CIPHERTEXT = "encrypted_credentials"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private val _credentials = MutableStateFlow<List<SavedCredential>>(emptyList())
    val credentials: StateFlow<List<SavedCredential>> = _credentials.asStateFlow()

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            _credentials.value = load(context)
            initialized = true
        }
    }

    fun saveCredential(context: Context, label: String, url: String, username: String, password: String) {
        init(context)
        val current = _credentials.value.toMutableList()
        val existingIdx = current.indexOfFirst {
            it.url.equals(url, ignoreCase = true) && it.username == username
        }
        val entry = SavedCredential(
            id = if (existingIdx >= 0) current[existingIdx].id else UUID.randomUUID().toString(),
            label = label.ifBlank { url.ifBlank { username } },
            url = url,
            username = username,
            password = password
        )
        if (existingIdx >= 0) {
            current[existingIdx] = entry
        } else {
            current.add(0, entry)
        }
        persist(context, current)
    }

    fun deleteCredential(context: Context, id: String) {
        init(context)
        val updated = _credentials.value.filterNot { it.id == id }
        persist(context, updated)
    }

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
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun persist(context: Context, list: List<SavedCredential>) {
        val arr = JSONArray()
        list.forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("label", c.label)
                put("url", c.url)
                put("username", c.username)
                put("password", c.password)
            })
        }
        val plainBytes = arr.toString().toByteArray(StandardCharsets.UTF_8)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plainBytes)

        val combined = ByteArray(1 + iv.size + encrypted.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)

        val encoded = Base64.encodeToString(combined, Base64.NO_WRAP)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CIPHERTEXT, encoded)
            .apply()
        _credentials.value = list
    }

    private fun load(context: Context): List<SavedCredential> {
        val encoded = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CIPHERTEXT, null) ?: return emptyList()
        return try {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            val ivLen = combined[0].toInt() and 0xFF
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val encrypted = combined.copyOfRange(1 + ivLen, combined.size)

            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            val plain = String(cipher.doFinal(encrypted), StandardCharsets.UTF_8)
            val arr = JSONArray(plain)
            val result = ArrayList<SavedCredential>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                result.add(
                    SavedCredential(
                        id = obj.optString("id"),
                        label = obj.optString("label"),
                        url = obj.optString("url"),
                        username = obj.optString("username"),
                        password = obj.optString("password")
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }
}
