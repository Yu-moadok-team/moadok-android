//토글 상태 관리

package com.moadok.ui.mypage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.moadok.data.mail.MailAuthManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class MailLinkViewModel(private val authManager: MailAuthManager) : ViewModel() {

    private val _isLinked = MutableStateFlow(authManager.isLinked())
    val isLinked: StateFlow<Boolean> = _isLinked

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    val signInIntent get() = authManager.signInClient.signInIntent

    fun onSignInResult(success: Boolean) {
        val linked = success && authManager.isLinked()
        _isLinked.value = linked
        if (linked) checkMails()
        else _message.value = "연동에 실패했어요"
    }

    fun unlink() {
        authManager.unlink { success ->
            if (success) _isLinked.value = false
            else _message.value = "연동 해제에 실패했어요"
        }
    }

    // 완료 조건 확인용: 연동 직후 메일이 조회되는지 확인
    private fun checkMails() {
        viewModelScope.launch {
            runCatching { authManager.fetchMailIds() }
                .onSuccess { _message.value = "메일 ${it.size}건 조회됨" }
                .onFailure { _message.value = "메일 조회 실패: ${it.message}" }
        }
    }

    fun clearMessage() { _message.value = null }

    fun onSignInError(msg: String) {
        _isLinked.value = false
        _message.value = msg
    }
}