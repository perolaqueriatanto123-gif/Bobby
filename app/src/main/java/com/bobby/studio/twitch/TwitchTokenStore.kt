package com.bobby.studio.twitch

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal class TwitchTokenStore(context: Context) {
    private val preferences = context.getSharedPreferences("bobby_twitch", Context.MODE_PRIVATE)

    @Synchronized
    fun save(token: TwitchToken) {
        val json = JSONObject()
            .put("access_token", token.accessToken)
            .put("refresh_token", token.refreshToken)
            .put("client_id", token.clientId)
            .put("login", token.login)
            .put("user_id", token.userId)
            .put("scopes", JSONArray(token.scopes.toList()))
            .toString()
            .toByteArray(Charsets.UTF_8)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val ciphertext = cipher.doFinal(json)
        val packed = cipher.iv + ciphertext
        preferences.edit().putString(KEY_TOKEN, Base64.encodeToString(packed, Base64.NO_WRAP)).apply()
    }

    @Synchronized
    fun load(): TwitchToken? {
        val encoded = preferences.getString(KEY_TOKEN, null) ?: return null
        val packed = Base64.decode(encoded, Base64.NO_WRAP)
        require(packed.size > GCM_IV_BYTES) { "El token guardado está incompleto." }
        val iv = packed.copyOfRange(0, GCM_IV_BYTES)
        val ciphertext = packed.copyOfRange(GCM_IV_BYTES, packed.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        val json = JSONObject(String(cipher.doFinal(ciphertext), Charsets.UTF_8))
        val scopesJson = json.getJSONArray("scopes")
        val scopes = buildSet {
            for (index in 0 until scopesJson.length()) add(scopesJson.getString(index))
        }
        return TwitchToken(
            accessToken = json.getString("access_token"),
            refreshToken = json.optString("refresh_token"),
            clientId = json.getString("client_id"),
            login = json.getString("login"),
            userId = json.getString("user_id"),
            scopes = scopes,
        )
    }

    @Synchronized
    fun clear() {
        preferences.edit().remove(KEY_TOKEN).apply()
    }

    fun saveClientId(clientId: String) {
        preferences.edit().putString(KEY_CLIENT_ID, clientId).apply()
    }

    fun loadClientId(): String = preferences.getString(KEY_CLIENT_ID, "").orEmpty()

    fun hasStreamKey(): Boolean = preferences.contains(KEY_STREAM_KEY)

    @Synchronized
    fun saveStreamKey(streamKey: String) {
        val trimmed = streamKey.trim()
        if (trimmed.isEmpty()) {
            preferences.edit().remove(KEY_STREAM_KEY).apply()
            return
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))
        preferences.edit().putString(
            KEY_STREAM_KEY,
            Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP),
        ).apply()
    }

    @Synchronized
    fun loadStreamKey(): String? {
        val encoded = preferences.getString(KEY_STREAM_KEY, null) ?: return null
        val packed = Base64.decode(encoded, Base64.NO_WRAP)
        require(packed.size > GCM_IV_BYTES) { "La clave de emisión guardada está incompleta." }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            secretKey(),
            GCMParameterSpec(GCM_TAG_BITS, packed.copyOfRange(0, GCM_IV_BYTES)),
        )
        return String(cipher.doFinal(packed.copyOfRange(GCM_IV_BYTES, packed.size)), Charsets.UTF_8)
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val KEY_ALIAS = "bobby.twitch.token"
        const val KEY_TOKEN = "encrypted_access_token"
        const val KEY_CLIENT_ID = "client_id"
        const val KEY_STREAM_KEY = "encrypted_stream_key"
        const val GCM_IV_BYTES = 12
        const val GCM_TAG_BITS = 128
    }
}
