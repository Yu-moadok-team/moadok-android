package com.moadok.ui.mypage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moadok.data.model.User
import com.moadok.data.repository.AuthRepository
import kotlinx.coroutines.launch

class MyPageViewModel(private val authRepository: AuthRepository) : ViewModel() {
    val currentUser: User? get() = authRepository.currentUser()

    fun logout(onComplete: () -> Unit) {
        viewModelScope.launch {
            authRepository.logout() // FN-03: 토큰·로컬 데이터 삭제
            // TODO(4주차/FN-13): 예약된 결제 알림 취소 호출 추가
            onComplete()
        }
    }
}
