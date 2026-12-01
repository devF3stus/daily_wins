package dev.example.dailywins

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class TokenStore(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = EncryptedSharedPreferences.create(
        appContext,
        PREFERENCES_NAME,
        MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    init {
        val legacyPreferences = appContext.getSharedPreferences(LEGACY_PREFERENCES_NAME, Context.MODE_PRIVATE)
        val legacyToken = legacyPreferences.getString(LEGACY_TOKEN_KEY, null)
        if (getToken() == null && !legacyToken.isNullOrBlank()) {
            saveToken(legacyToken)
        }
        legacyPreferences.edit().clear().apply()
    }

    fun saveToken(token: String) {
        preferences.edit().putString(TOKEN_KEY, token).apply()
    }

    fun getToken(): String? = preferences.getString(TOKEN_KEY, null)

    fun clear() {
        preferences.edit().clear().apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "daily_wins_secure_session"
        const val TOKEN_KEY = "accessToken"
        const val LEGACY_PREFERENCES_NAME = "daily_wins_session"
        const val LEGACY_TOKEN_KEY = "accessToken"
    }
}
