package com.moadok.data.repository.remote

import com.moadok.data.model.AuthProvider
import com.moadok.data.model.User
import com.moadok.data.remote.ApiClient
import com.moadok.data.remote.AuthResponse
import com.moadok.data.remote.GoogleLoginRequest
import com.moadok.data.remote.LoginRequest
import com.moadok.data.remote.MoadokApi
import com.moadok.data.remote.ProfileDto
import com.moadok.data.remote.ProfileRequest
import com.moadok.data.remote.SignUpRequest
import com.moadok.data.repository.AuthRepository
import com.moadok.data.repository.AuthResult
import com.moadok.data.session.SessionManager
import kotlinx.coroutines.CancellationException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * FN-01~03, FN-20, FN-21 서버 연동 버전. MockAuthRepository 와 같은 인터페이스라 화면 코드는 그대로 동작합니다.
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
        // 오프라인이어도 저장된 이름·사진으로 먼저 보여주고, 서버 프로필로 갱신
        cachedUser = User(id, email, name, provider, ApiClient.absoluteUrl(session.profileImage()))
        syncProfile()
        onLoggedIn()
        return AuthResult.Success(cachedUser!!)
    }

    override suspend fun logout() {
        runCatching { api.logout() }   // 서버가 꺼져 있어도 앱에서는 로그아웃
        cachedUser = null
        session.clear()
    }

    override fun currentUser(): User? = cachedUser

    override suspend fun updateProfile(name: String, image: ByteArray?, removeImage: Boolean): AuthResult = try {
        val imageId = when {
            image != null -> {
                val body = image.toRequestBody("image/jpeg".toMediaType())
                api.uploadImage(MultipartBody.Part.createFormData("file", "profile.jpg", body)).id
            }
            removeImage -> null
            // 서버 PUT 은 imageId 를 통째로 덮어쓰므로 기존 사진을 유지하려면 다시 보내야 함
            else -> imageIdOf(session.profileImage())
        }
        apply(api.updateProfile(ProfileRequest(name.trim(), imageId)))
        AuthResult.Success(cachedUser!!)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AuthResult.Failure(ApiClient.errorMessage(e))
    }

    override suspend fun deleteAccount(): Result<Unit> = try {
        val response = api.deleteAccount()
        if (!response.isSuccessful) {
            Result.failure(IllegalStateException(
                if (response.code() == 401) "다시 로그인한 뒤 시도해 주세요" else "회원 탈퇴에 실패했어요. 다시 시도해 주세요"
            ))
        } else {
            cachedUser = null
            session.clear()
            Result.success(Unit)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(IllegalStateException(ApiClient.errorMessage(e)))
    }

    /** 서버 프로필(이름·사진)을 받아 화면용 사용자 정보에 반영. 실패해도 로그인은 유지 */
    private suspend fun syncProfile() {
        runCatching { api.profile() }.getOrNull()?.let { apply(it) }
    }

    private fun apply(profile: ProfileDto) {
        val user = cachedUser ?: return
        val name = profile.name?.takeIf { it.isNotBlank() } ?: user.name
        session.updateName(name)
        session.saveProfileImage(profile.imageUrl)
        cachedUser = user.copy(name = name, profileImageUrl = ApiClient.absoluteUrl(profile.imageUrl))
    }

    private suspend fun call(
        name: String?,
        provider: AuthProvider,
        request: suspend () -> AuthResponse
    ): AuthResult = try {
        val res = request()
        // 로그인 응답에는 이름이 없어서 우선 이메일 앞부분을 쓰고, 바로 서버 프로필로 갱신합니다
        val displayName = name ?: res.email.substringBefore("@")
        session.saveSession(
            userId = res.userId.toString(),
            email = res.email,
            name = displayName,
            provider = provider.name,
            token = res.accessToken,
            refreshToken = res.refreshToken
        )
        cachedUser = User(res.userId.toString(), res.email, displayName, provider)
        syncProfile()
        onLoggedIn()
        AuthResult.Success(cachedUser!!)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AuthResult.Failure(ApiClient.errorMessage(e))
    }

    companion object {
        /** "/api/images/{uuid}" → "{uuid}" */
        internal fun imageIdOf(path: String?): String? =
            path?.substringAfterLast("/")?.takeIf { it.isNotBlank() }
    }
}
