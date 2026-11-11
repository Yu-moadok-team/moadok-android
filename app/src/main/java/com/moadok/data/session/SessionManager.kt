package com.moadok.data.session

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * FN-03: 토큰을 기기 암호화 저장소에 보관.
 * 지금은 토큰 대신 "세션이 있다"는 사실과 사용자 정보만 저장하는 모킹 버전입니다.
 * BE 연동 시 accessToken/refreshToken 을 이 클래스에 그대로 저장하면 됩니다.
 */
class SessionManager(context: Context) {

    private val prefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            PREF_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun saveSession(userId: String, email: String, name: String, provider: String, token: String = MOCK_TOKEN) {
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putString(KEY_USER_ID, userId)
            .putString(KEY_EMAIL, email)
            .putString(KEY_NAME, name)
            .putString(KEY_PROVIDER, provider)
            .apply()
    }

    fun hasValidSession(): Boolean = prefs.getString(KEY_TOKEN, null) != null

    fun restoreUser(): Triple<String, String, String>? {
        val id = prefs.getString(KEY_USER_ID, null) ?: return null
        val email = prefs.getString(KEY_EMAIL, null) ?: return null
        val name = prefs.getString(KEY_NAME, null) ?: return null
        return Triple(id, email, name)
    }

    fun providerOf(): String? = prefs.getString(KEY_PROVIDER, null)

    fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREF_NAME = "moadok_session"
        private const val KEY_TOKEN = "token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_EMAIL = "email"
        private const val KEY_NAME = "name"
        private const val KEY_PROVIDER = "provider"
        private const val MOCK_TOKEN = "MOCK_TOKEN"
    }
}
