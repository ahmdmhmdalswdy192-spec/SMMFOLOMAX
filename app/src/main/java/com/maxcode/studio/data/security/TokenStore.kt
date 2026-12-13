package com.maxcode.studio.data.security

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class TokenStore(context: Context) {
    private val preferences = EncryptedSharedPreferences.create(
        context,
        "github_credentials",
        MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun readToken(): String = preferences.getString(TOKEN_KEY, "").orEmpty()

    fun saveToken(token: String) {
        check(preferences.edit().putString(TOKEN_KEY, token.trim()).commit()) {
            "Unable to save the GitHub token securely."
        }
    }

    companion object {
        private const val TOKEN_KEY = "github_token"
    }
}
