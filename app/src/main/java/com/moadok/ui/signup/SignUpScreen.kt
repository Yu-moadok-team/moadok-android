package com.moadok.ui.signup

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moadok.di.AppContainer
import com.moadok.ui.common.ViewModelFactory
import com.moadok.ui.signup.NAME_MAX_LENGTH

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignUpScreen(
    appContainer: AppContainer,
    onBack: () -> Unit,
    onSignUpSuccess: () -> Unit
) {
    val viewModel: SignUpViewModel = viewModel(
        factory = ViewModelFactory { SignUpViewModel(appContainer.authRepository) }
    )
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(state.signUpSucceeded) {
        if (state.signUpSucceeded) {
            viewModel.consumeSuccess()
            onSignUpSuccess()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("이메일로 가입하기") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "뒤로가기")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
        ) {
            OutlinedTextField(
                value = state.email,
                onValueChange = viewModel::onEmailChange,
                label = { Text("이메일") },
                isError = state.emailError != null,
                supportingText = { state.emailError?.let { Text(it, color = MaterialTheme.colorScheme.error) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = state.password,
                onValueChange = viewModel::onPasswordChange,
                label = { Text("비밀번호") },
                placeholder = { Text("8자 이상, 영문·숫자 포함") },
                visualTransformation = PasswordVisualTransformation(),
                isError = state.passwordError != null,
                supportingText = {
                    Text(
                        state.passwordError ?: "8자 이상, 영문·숫자를 포함해 주세요",
                        color = if (state.passwordError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = state.passwordConfirm,
                onValueChange = viewModel::onPasswordConfirmChange,
                label = { Text("비밀번호 확인") },
                visualTransformation = PasswordVisualTransformation(),
                isError = state.passwordConfirmError != null,
                supportingText = { state.passwordConfirmError?.let { Text(it, color = MaterialTheme.colorScheme.error) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = state.name,
                onValueChange = viewModel::onNameChange,
                label = { Text("이름") },
                supportingText = {
                    Text(
                        "${state.name.length}/$NAME_MAX_LENGTH",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = androidx.compose.ui.text.style.TextAlign.End
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(24.dp))
            Button(
                onClick = viewModel::onSignUpClick,
                enabled = state.isSignUpEnabled,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Text("가입하기")
                }
            }
        }
    }
}
