package com.moadok.ui.mypage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moadok.data.mail.MailAuthManager
import com.moadok.data.model.User
import com.moadok.data.notification.PaymentAlertScheduler
import com.moadok.data.repository.AuthRepository
import com.moadok.data.repository.AuthResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class MyPageViewModel(
    private val authRepository: AuthRepository,
    private val alertScheduler: PaymentAlertScheduler,
    private val mailAuthManager: MailAuthManager
) : ViewModel() {

    private val _user = MutableStateFlow(authRepository.currentUser())
    val user: StateFlow<User?> = _user

    /** 프로필 저장·탈퇴 요청 중이면 true (버튼 중복 클릭 방지) */
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    fun logout(onComplete: () -> Unit) {
        viewModelScope.launch {
            authRepository.logout() // FN-03: 토큰·로컬 데이터 삭제
            onComplete()
        }
    }

    /** FN-20: image 는 ImageCompressor 로 변환한 JPEG. null 이면 기존 사진 유지 */
    fun saveProfile(name: String, image: ByteArray?, removeImage: Boolean, onSaved: () -> Unit) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            _message.value = "이름을 입력해 주세요"   // FN-20 명세 문구
            return
        }
        if (trimmed.length > 20) {
            _message.value = "이름은 20자 이하로 입력해 주세요"
            return
        }
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            when (val result = authRepository.updateProfile(trimmed, image, removeImage)) {
                is AuthResult.Success -> {
                    _user.value = result.user
                    _message.value = "프로필을 저장했어요"
                    onSaved()
                }
                is AuthResult.Failure -> _message.value = result.message
            }
            _busy.value = false
        }
    }

    /** FN-21: 서버 데이터 삭제 → 기기의 예약 알림·Gmail 권한 정리 → 로그인 화면 */
    fun deleteAccount(onDeleted: () -> Unit) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            authRepository.deleteAccount()
                .onSuccess {
                    alertScheduler.cancelAll()
                    // Gmail 연동돼 있으면 Google 쪽 권한도 회수 (실패해도 탈퇴는 이미 끝남)
                    if (mailAuthManager.isLinked()) mailAuthManager.unlink { }
                    onDeleted()
                }
                .onFailure { _message.value = it.message ?: "회원 탈퇴에 실패했어요" }
            _busy.value = false
        }
    }

    fun showMessage(text: String) { _message.value = text }
    fun clearMessage() { _message.value = null }
}
