package com.moadok.ui.mypage

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moadok.di.AppContainer
import com.moadok.ui.common.ViewModelFactory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyPageScreen(
    appContainer: AppContainer,
    onLoggedOut: () -> Unit,
    onOpenMailReview: () -> Unit = {}
) {
    val viewModel: MyPageViewModel = viewModel(
        factory = ViewModelFactory { MyPageViewModel(appContainer.authRepository) }
    )
    val mailViewModel: MailLinkViewModel = viewModel(
        factory = ViewModelFactory { MailLinkViewModel(appContainer.mailAuthManager) }
    )

    var showLogoutDialog by remember { mutableStateOf(false) }
    val user = viewModel.currentUser

    Scaffold(topBar = { TopAppBar(title = { Text("마이페이지") }) }) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(56.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(shape = androidx.compose.foundation.shape.CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                        Box(modifier = Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                            Text(user?.name?.take(1) ?: "?", style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(user?.name ?: "회원", style = MaterialTheme.typography.titleMedium)
                    Text(user?.email ?: "", style = MaterialTheme.typography.bodySmall)
                }
            }

            Spacer(Modifier.height(32.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))

            // FN-04: Gmail 연동 토글
            MailLinkToggle(mailViewModel)
            // FN-05~07: 결제 메일에서 구독 불러오기 (임시 진입점. 정식 진입은 SCR-02 "시작하기", FN-20 "다시 불러오기")
            ListItemRow(title = "결제 메일에서 구독 불러오기", enabled = true, onClick = onOpenMailReview)

            Spacer(Modifier.height(8.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))

            // FN-20(프로필·연동 계정 관리), FN-21(회원 탈퇴)은 5주차 범위라 이번 빌드엔 로그아웃만 제공
            ListItemRow(title = "프로필 관리 (5주차 예정)", enabled = false, onClick = {})
            ListItemRow(title = "연동 계정 관리 (5주차 예정)", enabled = false, onClick = {})

            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = { showLogoutDialog = true }, modifier = Modifier.fillMaxWidth()) {
                Text("로그아웃")
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("로그아웃 하시겠어요?") },
            confirmButton = {
                TextButton(onClick = {
                    showLogoutDialog = false
                    viewModel.logout(onLoggedOut)
                }) { Text("로그아웃") }
            },
            dismissButton = { TextButton(onClick = { showLogoutDialog = false }) { Text("취소") } }
        )
    }
}

@Composable
private fun ListItemRow(title: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
        Text(title, modifier = Modifier.fillMaxWidth())
    }
}