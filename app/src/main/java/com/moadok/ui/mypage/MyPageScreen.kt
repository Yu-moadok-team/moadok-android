package com.moadok.ui.mypage

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.moadok.data.image.ImageCompressor
import com.moadok.di.AppContainer
import com.moadok.ui.common.ViewModelFactory
import com.moadok.ui.theme.MoadokColors
import kotlinx.coroutines.launch

// 상세 화면과 같은 위험 동작 색 (탈퇴 버튼)
private val Negative = androidx.compose.ui.graphics.Color(0xFFE53935)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyPageScreen(
    appContainer: AppContainer,
    onLoggedOut: () -> Unit,
    onOpenMailReview: () -> Unit = {}
) {
    val context = LocalContext.current
    val viewModel: MyPageViewModel = viewModel(
        factory = ViewModelFactory {
            MyPageViewModel(appContainer.authRepository, appContainer.paymentAlertScheduler, appContainer.mailAuthManager)
        }
    )
    val mailViewModel: MailLinkViewModel = viewModel(
        factory = ViewModelFactory { MailLinkViewModel(appContainer.mailAuthManager) }
    )

    var showLogoutDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showEditSheet by remember { mutableStateOf(false) }
    val user by viewModel.user.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val message by viewModel.message.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    // FN-13: 알림 권한 상태. 권한이 없으면 예약하지 않고 여기서 안내
    var notifEnabled by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notifEnabled = granted
        if (granted) {
            appContainer.paymentAlertScheduler.rescheduleAll(appContainer.subscriptionRepository.subscriptions.value)
        }
    }
    val openNotificationSettings = {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        )
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("마이페이지") }) },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize().padding(20.dp)) {
            // FN-20: 프로필 (눌러서 수정)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clickable { showEditSheet = true }.padding(vertical = 4.dp)
            ) {
                ProfileAvatar(user?.profileImageUrl, user?.name, 56.dp)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(user?.name ?: "회원", style = MaterialTheme.typography.titleMedium)
                    Text(user?.email ?: "", style = MaterialTheme.typography.bodySmall)
                }
                Text("수정", style = MaterialTheme.typography.labelLarge, color = MoadokColors.Brand)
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

            // FN-13: 알림 권한 안내 (임시 문구. 명세에 문구 없음)
            if (!notifEnabled) {
                ListItemRow(
                    title = "알림이 꺼져 있어요. 눌러서 켜기",
                    enabled = true,
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            openNotificationSettings()
                        }
                    }
                )
            }

            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = { showLogoutDialog = true }, modifier = Modifier.fillMaxWidth()) {
                Text("로그아웃")
            }
            // FN-21: 회원 탈퇴
            TextButton(
                onClick = { showDeleteDialog = true },
                enabled = !busy,
                colors = ButtonDefaults.textButtonColors(contentColor = Negative),
                modifier = Modifier.fillMaxWidth()
            ) { Text("회원 탈퇴") }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("로그아웃 하시겠어요?") },
            confirmButton = {
                TextButton(onClick = {
                    showLogoutDialog = false
                    // FN-03: 로그아웃 시 예약 알림 취소
                    appContainer.paymentAlertScheduler.cancelAll()
                    viewModel.logout(onLoggedOut)
                }) { Text("로그아웃") }
            },
            dismissButton = { TextButton(onClick = { showLogoutDialog = false }) { Text("취소") } }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { if (!busy) showDeleteDialog = false },
            title = { Text("정말 탈퇴하시겠어요?") },
            text = {
                // FN-21 명세 문구
                Text("모든 구독 정보가 삭제되며 되돌릴 수 없어요")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteAccount {
                            showDeleteDialog = false
                            // FN-21: 로그인 화면(SCR-01)으로 이동하며 완료 안내
                            Toast.makeText(context, "탈퇴가 완료됐어요", Toast.LENGTH_SHORT).show()
                            onLoggedOut()
                        }
                    },
                    enabled = !busy,
                    colors = ButtonDefaults.textButtonColors(contentColor = Negative)
                ) { Text(if (busy) "탈퇴 중…" else "탈퇴") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }, enabled = !busy) { Text("취소") }
            }
        )
    }

    if (showEditSheet) {
        ProfileEditSheet(
            initialName = user?.name.orEmpty(),
            currentImageUrl = user?.profileImageUrl,
            busy = busy,
            onDismiss = { showEditSheet = false },
            onSave = { name, picked, removeImage ->
                if (picked == null) {
                    viewModel.saveProfile(name, null, removeImage) { showEditSheet = false }
                } else scope.launch {
                    // 서버 조건(PNG·JPEG, 5MB 이하)에 맞게 변환한 뒤 업로드
                    val bytes = ImageCompressor.toJpeg(context.applicationContext, picked)
                    if (bytes == null) viewModel.showMessage("사진을 불러오지 못했어요. 다른 사진을 골라 주세요")
                    else viewModel.saveProfile(name, bytes, removeImage = false) { showEditSheet = false }
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileEditSheet(
    initialName: String,
    currentImageUrl: String?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, picked: Uri?, removeImage: Boolean) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var nameError by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<Uri?>(null) }
    var removeImage by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            picked = uri
            removeImage = false
        }
    }
    val preview: Any? = picked ?: currentImageUrl.takeUnless { removeImage }

    // FN-20 명세: 프로필 수정 바텀시트 (저장 중에는 끌어서 닫히지 않게)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { !busy }
    )
    ModalBottomSheet(
        onDismissRequest = { if (!busy) onDismiss() },
        sheetState = sheetState
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .imePadding()
        ) {
            Text("프로필 수정", style = MaterialTheme.typography.titleLarge, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(20.dp))
            ProfileAvatar(preview, name, 88.dp)
            Row {
                TextButton(onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }, enabled = !busy) { Text("사진 선택") }
                if (preview != null) {
                    TextButton(onClick = { picked = null; removeImage = true }, enabled = !busy) { Text("사진 삭제") }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 20) { name = it; nameError = false } },
                label = { Text("이름") },
                // FN-20 명세: 이름 공백이면 "이름을 입력해 주세요"
                isError = nameError,
                supportingText = { Text(if (nameError) "이름을 입력해 주세요" else "${name.length}/20") },
                singleLine = true,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { if (name.isBlank()) nameError = true else onSave(name, picked, removeImage) },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text(if (busy) "저장 중…" else "저장") }
            TextButton(onClick = onDismiss, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("취소") }
        }
    }
}

/** image: 서버 이미지 주소(String) 또는 방금 고른 사진(Uri). 없으면 이름 첫 글자 */
@Composable
private fun ProfileAvatar(image: Any?, name: String?, size: Dp) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(size)) {
        Box(contentAlignment = Alignment.Center) {
            Text(name?.trim()?.take(1)?.ifEmpty { null } ?: "?", style = MaterialTheme.typography.titleLarge)
            if (image != null) {
                AsyncImage(
                    model = image,
                    contentDescription = "프로필 사진",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                )
            }
        }
    }
}

@Composable
private fun ListItemRow(title: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
        Text(title, modifier = Modifier.fillMaxWidth())
    }
}
