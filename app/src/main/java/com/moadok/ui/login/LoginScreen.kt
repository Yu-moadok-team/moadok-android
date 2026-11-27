package com.moadok.ui.login

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moadok.R
import com.moadok.di.AppContainer
import com.moadok.ui.common.ViewModelFactory
import kotlinx.coroutines.launch

// 디자인 토큰 (스크린샷에서 추정한 값 - Figma Dev Mode 값으로 교체 후 ui/theme 로 이동 권장)
private val Brand = Color(0xFF665AEA)
private val TextPrimary = Color(0xFF1F1F23)
private val TextSecondary = Color(0xFF6B6B73)
private val TextHint = Color(0xFF9A9AA2)
private val BorderLight = Color(0xFFE2E2E8)
private val ChipBg = Color(0xFFF6F6F9)

private val FieldShape = RoundedCornerShape(16.dp)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoginScreen(
    appContainer: AppContainer,
    onLoginSuccess: () -> Unit,
    onNavigateToSignUp: () -> Unit
) {
    val viewModel: LoginViewModel = viewModel(
        factory = ViewModelFactory { LoginViewModel(appContainer.authRepository) }
    )
    val state by viewModel.uiState.collectAsState()

    // Google 계정 선택 창은 Activity 가 필요해서 화면 scope 에서 띄우고, 결과만 ViewModel 로 넘겨요
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val onGoogleClick: () -> Unit = {
        viewModel.onGoogleLoginStart()
        scope.launch { viewModel.onGoogleSignInResult(appContainer.googleSignInClient.signIn(context)) }
    }

    LaunchedEffect(state.loginSucceeded) {
        if (state.loginSucceeded) {
            viewModel.consumeLoginSuccess()
            onLoginSuccess()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(48.dp))

        // 로고 + 타이틀
        Image(
            painter = painterResource(R.drawable.ic_app_logo),
            contentDescription = null,
            modifier = Modifier.size(64.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text(
            "모아독",
            fontSize = 26.sp,
            fontWeight = FontWeight.Medium,
            color = TextPrimary
        )
        Spacer(Modifier.height(8.dp))
        Text("구독을 한눈에 관리하세요", fontSize = 14.sp, color = TextSecondary)

        // 서비스 칩
        Spacer(Modifier.height(24.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            ServiceChip("Netflix", Color.Black) {
                Text("N", color = Color(0xFFE50914), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            ServiceChip("YouTube", Color(0xFFFDECEC)) {
                Icon(Icons.Filled.PlayArrow, null, tint = Color(0xFFE53935), modifier = Modifier.size(14.dp))
            }
            ServiceChip("Disney+", Color(0xFFE8EEFF)) {
                Text("D+", color = Color(0xFF1E3FA8), fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            ServiceChip("Claude", Color(0xFFF3E4D8)) {
                Text("AI", color = Color(0xFFC2603A), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            ServiceChip("Google AI", Color(0xFFE8F0FE)) {
                Text("✦", color = Color(0xFF4285F4), fontSize = 12.sp)
            }
        }

        // Google 로그인
        Spacer(Modifier.height(20.dp))
        OutlinedButton(
            onClick = onGoogleClick,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            enabled = !state.isLoading,
            shape = FieldShape,
            border = BorderStroke(1.5.dp, TextPrimary),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_google),
                contentDescription = null,
                tint = Color.Unspecified,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text("Google로 계속하기", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }

        // 또는 구분선
        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            HorizontalDivider(Modifier.weight(1f), color = BorderLight)
            Text(
                "또는",
                fontSize = 12.sp,
                color = TextHint,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            HorizontalDivider(Modifier.weight(1f), color = BorderLight)
        }
        Spacer(Modifier.height(20.dp))

        // 이메일 / 비밀번호
        AuthTextField(
            value = state.email,
            onValueChange = viewModel::onEmailChange,
            label = "이메일",
            placeholder = "이메일을 입력해 주세요",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            trailing = {
                Icon(
                    Icons.Outlined.Email,
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier.padding(end = 10.dp).size(24.dp)
                )
            }
        )
        Spacer(Modifier.height(12.dp))
        AuthTextField(
            value = state.password,
            onValueChange = viewModel::onPasswordChange,
            label = "비밀번호",
            placeholder = "비밀번호를 입력해 주세요",
            isError = state.errorMessage != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            visualTransformation = if (state.isPasswordVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailing = {
                IconButton(onClick = viewModel::onTogglePasswordVisibility) {
                    Icon(
                        imageVector = if (state.isPasswordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = "비밀번호 표시 전환",
                        tint = TextPrimary
                    )
                }
            }
        )
        state.errorMessage?.let { message ->
            Spacer(Modifier.height(6.dp))
            Text(
                message,
                color = MaterialTheme.colorScheme.error,
                fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
            )
        }

        // 로그인 버튼
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = viewModel::onLoginClick,
            enabled = state.isLoginEnabled,
            shape = FieldShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = Brand,
                contentColor = Color.White,
                disabledContainerColor = Brand.copy(alpha = 0.4f),
                disabledContentColor = Color.White
            ),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            if (state.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = Color.White
                )
            } else {
                Text("로그인", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }

        // 회원가입 / 약관
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onNavigateToSignUp) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = TextSecondary)) { append("아직 회원이 아니신가요? ") }
                    withStyle(SpanStyle(color = Brand, fontWeight = FontWeight.Bold)) { append("이메일로 가입하기") }
                },
                fontSize = 14.sp
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "계속하면 모아독의 이용약관 및 개인정보처리방침에 동의하게 돼요.",
            fontSize = 11.sp,
            color = TextHint,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(24.dp))
    }
}

/** 라벨이 위에 고정되고 아래에 입력/플레이스홀더가 오는 목업 스타일 입력창 */
@Composable
private fun AuthTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: @Composable () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val borderColor = when {
        isError -> MaterialTheme.colorScheme.error
        focused -> Brand
        else -> BorderLight
    }

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused },
        singleLine = true,
        textStyle = TextStyle(fontSize = 16.sp, color = TextPrimary),
        cursorBrush = SolidColor(Brand),
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
        decorationBox = { innerTextField ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .border(1.dp, borderColor, FieldShape)
                    .padding(start = 16.dp, end = 6.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text(label, fontSize = 12.sp, color = TextSecondary)
                    Box {
                        if (value.isEmpty()) {
                            Text(placeholder, fontSize = 16.sp, color = TextHint)
                        }
                        innerTextField()
                    }
                }
                trailing()
            }
        }
    )
}

@Composable
private fun ServiceChip(
    label: String,
    badgeBackground: Color,
    badgeContent: @Composable () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(CircleShape)
            .background(ChipBg)
            .border(1.dp, BorderLight, CircleShape)
            .padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(badgeBackground)
        ) { badgeContent() }
        Spacer(Modifier.width(6.dp))
        Text(label, fontSize = 13.sp, color = TextPrimary)
    }
}