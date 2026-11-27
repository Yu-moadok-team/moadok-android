package com.moadok.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moadok.data.auth.GoogleSignInClient
import com.moadok.data.repository.AuthRepository
import com.moadok.data.repository.AuthResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val isPasswordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val loginSucceeded: Boolean = false
) {
    // 로그인 버튼: 두 칸 모두 입력 시 활성화 (FN-01)
    val isLoginEnabled: Boolean get() = email.isNotBlank() && password.isNotBlank() && !isLoading
}

class LoginViewModel(private val authRepository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onEmailChange(value: String) {
        _uiState.update { it.copy(email = value, errorMessage = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, errorMessage = null) }
    }

    fun onTogglePasswordVisibility() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun onLoginClick() {
        val state = _uiState.value
        if (!state.isLoginEnabled) return
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            when (val result = authRepository.signInWithEmail(state.email, state.password)) {
                is AuthResult.Success -> _uiState.update { it.copy(isLoading = false, loginSucceeded = true) }
                is AuthResult.Failure -> _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
            }
        }
    }

    /** 1단계 시작: 화면이 Google 계정 선택 창을 띄우기 직전 */
    fun onGoogleLoginStart() {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
    }

    /** 1단계 결과 → 성공이면 2단계(서버 로그인) */
    fun onGoogleSignInResult(result: GoogleSignInClient.Result) {
        when (result) {
            is GoogleSignInClient.Result.Cancelled -> _uiState.update { it.copy(isLoading = false) }
            is GoogleSignInClient.Result.Failure ->
                _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
            is GoogleSignInClient.Result.Success -> viewModelScope.launch {
                when (val r = authRepository.signInWithGoogle(result.idToken, result.displayName)) {
                    is AuthResult.Success -> _uiState.update { it.copy(isLoading = false, loginSucceeded = true) }
                    is AuthResult.Failure -> _uiState.update { it.copy(isLoading = false, errorMessage = r.message) }
                }
            }
        }
    }

    fun consumeLoginSuccess() {
        _uiState.update { it.copy(loginSucceeded = false) }
    }
}
