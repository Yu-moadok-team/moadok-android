package com.moadok.ui.signup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moadok.data.repository.AuthRepository
import com.moadok.data.repository.AuthResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
private val PASSWORD_REGEX = Regex("^(?=.*[A-Za-z])(?=.*\\d).{8,}$")
const val NAME_MAX_LENGTH = 20

data class SignUpUiState(
    val email: String = "",
    val password: String = "",
    val passwordConfirm: String = "",
    val name: String = "",
    val isLoading: Boolean = false,
    val emailError: String? = null,
    val passwordError: String? = null,
    val passwordConfirmError: String? = null,
    val signUpSucceeded: Boolean = false
) {
    private val isEmailValid get() = EMAIL_REGEX.matches(email)
    private val isPasswordValid get() = PASSWORD_REGEX.matches(password)
    private val isPasswordConfirmValid get() = password == passwordConfirm && passwordConfirm.isNotEmpty()
    private val isNameValid get() = name.isNotBlank() && name.length <= NAME_MAX_LENGTH

    // 가입하기 버튼: 모든 칸이 유효할 때만 활성화 (FN-01)
    val isSignUpEnabled: Boolean
        get() = isEmailValid && isPasswordValid && isPasswordConfirmValid && isNameValid && !isLoading
}

class SignUpViewModel(private val authRepository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(SignUpUiState())
    val uiState: StateFlow<SignUpUiState> = _uiState.asStateFlow()

    fun onEmailChange(value: String) {
        _uiState.update { it.copy(email = value, emailError = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update {
            val error = if (value.isNotEmpty() && !PASSWORD_REGEX.matches(value)) "8자 이상, 영문·숫자를 포함해 주세요" else null
            it.copy(password = value, passwordError = error)
        }
    }

    fun onPasswordConfirmChange(value: String) {
        _uiState.update {
            val error = if (value.isNotEmpty() && value != it.password) "비밀번호가 일치하지 않아요" else null
            it.copy(passwordConfirm = value, passwordConfirmError = error)
        }
    }

    fun onNameChange(value: String) {
        if (value.length <= NAME_MAX_LENGTH) {
            _uiState.update { it.copy(name = value) }
        }
    }

    fun onSignUpClick() {
        val state = _uiState.value
        if (!state.isSignUpEnabled) return
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            when (val result = authRepository.signUpWithEmail(state.email, state.password, state.name)) {
                is AuthResult.Success -> _uiState.update { it.copy(isLoading = false, signUpSucceeded = true) }
                is AuthResult.Failure -> _uiState.update {
                    it.copy(isLoading = false, emailError = result.message)
                }
            }
        }
    }

    fun consumeSuccess() {
        _uiState.update { it.copy(signUpSucceeded = false) }
    }
}
