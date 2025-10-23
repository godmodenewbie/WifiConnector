// File: /Users/nobin/AndroidStudioProjects/WifiConnector/app/src/main/java/com/jinom/wificonnector/EncryptedStore.kt

package com.jinom.wificonnector

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys // <-- Import ini sudah benar

object EncryptedStore {
    private const val PREF_FILE = "wifi_credentials_encrypted" // Ganti nama file agar tidak bentrok dengan SharedPreferences lama

    // Ini adalah cara yang benar untuk mendapatkan master key di versi 1.0.0
    private val masterKeyAlias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)

    fun getPrefs(context: Context): EncryptedSharedPreferences {
        // Perhatikan urutan argumen yang sudah diperbaiki
        return EncryptedSharedPreferences.create(
            PREF_FILE, // 1. Nama File (String)
            masterKeyAlias, // 2. Alias Master Key (String)
            context, // 3. Context
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        ) as EncryptedSharedPreferences
    }

    fun savePassword(context: Context, ssid: String, password: String) {
        val prefs = getPrefs(context)
        prefs.edit().putString("ssid:$ssid", password).apply()
    }

    fun getPassword(context: Context, ssid: String): String? {
        val prefs = getPrefs(context)
        return prefs.getString("ssid:$ssid", null)
    }
}
