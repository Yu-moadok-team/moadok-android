package com.moadok.data.repository.remote

import com.moadok.data.model.AuthProvider
import com.moadok.data.model.User
import com.moadok.data.remote.ApiClient
import com.moadok.data.remote.AuthResponse
import com.moadok.data.remote.GoogleLoginRequest
import com.moadok.data.remote.LoginRequest
import com.moadok.data.remote.MoadokApi
import com.moadok.data.remote.SignUpRequest
import com.moadok.data.repository.AuthRepository
import com.moadok.data.repository.AuthResult
import com.moadok.data.session.SessionManager
import kotlinx.coroutines.CancellationException

/**
 * FN-01~03 서버 연동 버전. MockAuthRepository 와 같은 인터페이스라 화면 코드는 그대로 동작합니다.
 * onLoggedIn: 로그인·자동 로그인 직후 내 구독·파티를 서버에서 불러오게 AppContainer 가 연결합니다.
 */
class RemoteAuthRepository(
    private val api: MoadokApi,
    private val session: SessionManager,
    private val onLoggedIn: suspend () -> Unit = {}
) : AuthRepository {

    private var cachedUser: User? = null

    override suspend fun signUpWithEmail(email: String, password: String, name: String): AuthResult =
        call(name, AuthProvider.EMAIL) {
            // 화면에서 비밀번호 확인을 이미 검사하므로 같은 값을 보냅니다
            api.signUp(SignUpRequest(email, password, password, name))
        }

    override suspend fun signInWithEmail(email: String, password: String): AuthResult =
        call(null, AuthProvider.EMAIL) { api.login(LoginRequest(email, password)) }

    // FN-02: 서버가 ID 토큰을 검증하고, 처음 보는 계정이면 가입까지 처리해요 (응답의 newUser)
    override suspend fun signInWithGoogle(idToken: String, displayName: String?): AuthResult =
        call(displayName?.takeIf { it.isNotBlank() }, AuthProvider.GOOGLE) {
            api.google(GoogleLoginRequest(idToken))
        }

    override suspend fun tryAutoLogin(): AuthResult {
        if (session.refreshToken() == null) return AuthResult.Failure("세션 없음")
        val (id, email, name) = session.restoreUser() ?: return AuthResult.Failure("세션 없음")
        val provider = session.providerOf()
            ?.let { runCatching { AuthProvider.valueOf(it) }.getOrNull() }
            ?: AuthProvider.EMAIL
        val user = User(id, email, name, provider)
        cachedUser = user
        onLoggedIn()
        return AuthResult.Success(user)
    }

    override suspend fun logout() {
        runCatching { api.logout() }   // 서버가 꺼져 있어도 앱에서는 로그아웃
        cachedUser = null
        session.clear()
    }

    override fun currentUser(): User? = cachedUser

    private suspend fun call(
        name: String?,
        provider: AuthProvider,
        request: suspend () -> AuthResponse
    ): AuthResult = try {
        val res = request()
        // 로그인 응답에는 이름이 없어서 이메일 앞부분을 임시 이름으로 씁니다
        val displayName = name ?: res.email.substringBefore("@")
        session.saveSession(
            userId = res.userId.toString(),
            email = res.email,
            name = displayName,
            provider = provider.name,
            token = res.accessToken,
            refreshToken = res.refreshToken
        )
        val user = User(res.userId.toString(), res.email, displayName, provider)
        cachedUser = user
        onLoggedIn()
        AuthResult.Success(user)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AuthResult.Failure(ApiClient.errorMessage(e))
    }
}
