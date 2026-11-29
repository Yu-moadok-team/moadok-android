package com.moadok.data.session

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * FN-03: 토큰을 기기 암호화 저장소에 보관.
 * 서버 연동 시 accessToken/refreshToken 을 저장하고, Mock 저장소는 MOCK_TOKEN 을 그대로 씁니다.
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

    fun saveSession(
        userId: String,
        email: String,
        name: String,
        provider: String,
        token: String = MOCK_TOKEN,
        refreshToken: String? = null
    ) {
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putString(KEY_REFRESH, refreshToken)
            .putString(KEY_USER_ID, userId)
            .putString(KEY_EMAIL, email)
            .putString(KEY_NAME, name)
            .putString(KEY_PROVIDER, provider)
            .apply()
    }

    fun hasValidSession(): Boolean = prefs.getString(KEY_TOKEN, null) != null

    /** 서버 API 호출용 액세스 토큰. Mock 세션이면 null */
    fun accessToken(): String? = prefs.getString(KEY_TOKEN, null)?.takeIf { it != MOCK_TOKEN }

    fun refreshToken(): String? = prefs.getString(KEY_REFRESH, null)

    /** 토큰 재발급 후 새 토큰만 갱신 */
    fun saveTokens(accessToken: String, refreshToken: String) {
        prefs.edit()
            .putString(KEY_TOKEN, accessToken)
            .putString(KEY_REFRESH, refreshToken)
            .apply()
    }

    /** 프로필 조회·수정 후 화면에 보일 이름과 사진 경로 갱신 */
    fun updateName(name: String) {
        prefs.edit().putString(KEY_NAME, name).apply()
    }

    fun saveProfileImage(path: String?) {
        prefs.edit().putString(KEY_IMAGE, path).apply()
    }

    fun profileImage(): String? = prefs.getString(KEY_IMAGE, null)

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
        private const val KEY_REFRESH = "refresh_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_EMAIL = "email"
        private const val KEY_NAME = "name"
        private const val KEY_PROVIDER = "provider"
        private const val KEY_IMAGE = "profile_image"
        private const val MOCK_TOKEN = "MOCK_TOKEN"
    }
}
