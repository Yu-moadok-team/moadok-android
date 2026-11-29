package com.moadok.data.repository.mock

import com.moadok.data.model.AuthProvider
import com.moadok.data.model.User
import com.moadok.data.repository.AuthRepository
import com.moadok.data.repository.AuthResult
import com.moadok.data.session.SessionManager
import kotlinx.coroutines.delay
import java.util.UUID

class MockAuthRepository(private val session: SessionManager) : AuthRepository {

    // email -> (password, User) — 실제 서버에서는 비밀번호를 암호화 저장·검증함 (FN-01)
    private val registeredUsers = mutableMapOf(
        "demo@moadok.app" to ("demo1234" to User(
            id = "seed-user-1",
            email = "demo@moadok.app",
            name = "모아독",
            provider = AuthProvider.EMAIL
        ))
    )

    private var cachedUser: User? = null

    override suspend fun signUpWithEmail(email: String, password: String, name: String): AuthResult {
        delay(400) // 네트워크 지연 모킹
        if (registeredUsers.containsKey(email)) {
            return AuthResult.Failure("이미 가입된 이메일이에요")
        }
        val user = User(id = UUID.randomUUID().toString(), email = email, name = name, provider = AuthProvider.EMAIL)
        registeredUsers[email] = password to user
        cachedUser = user
        session.saveSession(user.id, user.email, user.name, AuthProvider.EMAIL.name)
        return AuthResult.Success(user)
    }

    override suspend fun signInWithEmail(email: String, password: String): AuthResult {
        delay(400)
        val entry = registeredUsers[email]
        if (entry == null || entry.first != password) {
            return AuthResult.Failure("이메일 또는 비밀번호를 확인해 주세요")
        }
        cachedUser = entry.second
        session.saveSession(entry.second.id, entry.second.email, entry.second.name, AuthProvider.EMAIL.name)
        return AuthResult.Success(entry.second)
    }

    override suspend fun signInWithGoogle(idToken: String, displayName: String?): AuthResult {
        // Mock: 서버 검증 없이 가짜 Google 계정으로 성공 처리 (idToken 은 사용하지 않음)
        delay(500)
        val email = "google.user@gmail.com"
        val user = registeredUsers[email]?.second ?: User(
            id = UUID.randomUUID().toString(),
            email = email,
            name = displayName ?: "구글사용자",
            provider = AuthProvider.GOOGLE
        )
        registeredUsers[email] = "" to user
        cachedUser = user
        session.saveSession(user.id, user.email, user.name, AuthProvider.GOOGLE.name)
        return AuthResult.Success(user)
    }

    override suspend fun tryAutoLogin(): AuthResult {
        delay(200)
        if (!session.hasValidSession()) {
            return AuthResult.Failure("세션 없음")
        }
        val restored = session.restoreUser() ?: return AuthResult.Failure("세션 없음")
        val (id, email, name) = restored
        val provider = session.providerOf()?.let { AuthProvider.valueOf(it) } ?: AuthProvider.EMAIL
        val user = User(id, email, name, provider)
        cachedUser = user
        return AuthResult.Success(user)
    }

    override suspend fun logout() {
        delay(150)
        cachedUser = null
        session.clear()
    }

    override fun currentUser(): User? = cachedUser

    override suspend fun updateProfile(name: String, image: ByteArray?, removeImage: Boolean): AuthResult {
        delay(300)
        // Mock 은 사진을 저장할 곳이 없어 이름만 바꿉니다
        val user = cachedUser?.copy(name = name) ?: return AuthResult.Failure("로그인 정보가 없어요")
        cachedUser = user
        registeredUsers[user.email]?.let { registeredUsers[user.email] = it.first to user }
        session.updateName(name)
        return AuthResult.Success(user)
    }

    override suspend fun deleteAccount(): Result<Unit> {
        delay(300)
        cachedUser?.let { registeredUsers.remove(it.email) }
        cachedUser = null
        session.clear()
        return Result.success(Unit)
    }
}
