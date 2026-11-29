package com.moadok.data.repository

import com.moadok.data.model.User

sealed class AuthResult {
    data class Success(val user: User) : AuthResult()
    data class Failure(val message: String) : AuthResult()
}

/**
 * FE1 2주차 범위: FN-01(이메일 가입/로그인), FN-02(구글 로그인), FN-03(로그인 유지/로그아웃)
 *
 * 지금은 MockAuthRepository 가 메모리 내 데이터로 동작합니다.
 * BE API 가 준비되면 이 인터페이스를 그대로 구현하는 RemoteAuthRepository(Retrofit)
 * 를 만들어 AppContainer 에서 교체하기만 하면 됩니다. ViewModel/화면 코드는 변경할 필요가 없습니다.
 */
interface AuthRepository {
    suspend fun signUpWithEmail(email: String, password: String, name: String): AuthResult
    suspend fun signInWithEmail(email: String, password: String): AuthResult
    /** idToken: GoogleSignInClient 로 받은 Google ID 토큰, displayName: Google 계정 이름 (서버 응답에 이름이 없어서 사용) */
    suspend fun signInWithGoogle(idToken: String, displayName: String?): AuthResult
    suspend fun tryAutoLogin(): AuthResult
    suspend fun logout()
    fun currentUser(): User?

    /**
     * FN-20: 이름·프로필 사진 수정.
     * image: 새 사진(JPEG 바이트). null 이면 기존 사진 유지, removeImage=true 면 사진 삭제
     */
    suspend fun updateProfile(name: String, image: ByteArray?, removeImage: Boolean = false): AuthResult

    /** FN-21: 서버에서 계정과 내 데이터를 모두 삭제하고 로컬 세션도 지움 */
    suspend fun deleteAccount(): Result<Unit>
}
