package com.athuls.xiaomismarthome

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Small encrypted credential store. The AES key is generated in Android Keystore
 * and never leaves the device. Tokens are not written to ordinary preferences.
 */
class DeviceCredentialStore(context: Context) {
    private val prefs = context.getSharedPreferences("device_credentials", Context.MODE_PRIVATE)
    private val alias = "xiaomi_home_panel_credentials_v1"

    fun save(device: String, ip: String, token: String) {
        require(ip.matches(Regex("""^(?:\\d{1,3}\\.){3}\\d{1,3}$"""))) { "Enter a valid IPv4 address." }
        require(token.matches(Regex("^[0-9a-fA-F]{32}$"))) { "Token must contain exactly 32 hexadecimal characters." }
        val plain = JSONObject().put("ip", ip).put("token", token.lowercase()).toString().toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getKey())
        val encrypted = cipher.doFinal(plain)
        val payload = JSONObject()
            .put("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .put("data", Base64.encodeToString(encrypted, Base64.NO_WRAP))
        prefs.edit().putString(device, payload.toString()).apply()
    }

    fun getIp(device: String): String? = decrypt(device)?.optString("ip")?.takeIf { it.isNotBlank() }
    fun isConfigured(device: String): Boolean = prefs.contains(device)
    fun clear(device: String) { prefs.edit().remove(device).apply() }

    private fun decrypt(device: String): JSONObject? = runCatching {
        val payload = JSONObject(prefs.getString(device, null) ?: return null)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getKey(), GCMParameterSpec(128, Base64.decode(payload.getString("iv"), Base64.NO_WRAP)))
        JSONObject(String(cipher.doFinal(Base64.decode(payload.getString("data"), Base64.NO_WRAP)), Charsets.UTF_8))
    }.getOrNull()

    private fun getKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }
}
