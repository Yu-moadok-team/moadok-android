package com.moadok.ui.subscription.form

import android.app.DatePickerDialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moadok.data.model.PaymentCycle
import com.moadok.data.model.SubscriptionCategory
import com.moadok.data.image.ImageCompressor
import com.moadok.data.repository.UPLOADED_ICON_PREFIX
import com.moadok.di.AppContainer
import com.moadok.ui.common.ServiceAvatar
import com.moadok.ui.theme.MoadokColors
import com.moadok.ui.common.ViewModelFactory
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionFormScreen(
    appContainer: AppContainer,
    subscriptionId: String?,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val viewModel: SubscriptionFormViewModel = viewModel(
        factory = ViewModelFactory { SubscriptionFormViewModel(subscriptionId, appContainer.subscriptionRepository, appContainer.serviceIconRepository) }
    )
    val state by viewModel.uiState.collectAsState()
    val formatter = remember { DateTimeFormatter.ofPattern("yyyy.M.d") }

    LaunchedEffect(state.saved) {
        if (state.saved) onSaved()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.isEditMode) "구독 수정" else "구독 추가") },
                navigationIcon = {
                    IconButton(onClick = { viewModel.onBackPressed(onBack) }) {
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
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            OutlinedTextField(
                value = state.serviceName,
                onValueChange = viewModel::onServiceNameChange,
                label = { Text("서비스명 *") },
                supportingText = {
                    Text("${state.serviceName.length}/$SERVICE_NAME_MAX", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End)
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            // FN-23: 서비스 아이콘
            IconPicker(
                state = state,
                onSelect = viewModel::onIconSelect,
                onModeChange = viewModel::onIconModeChange,
                onImagePicked = viewModel::onIconImagePicked
            )
            Spacer(Modifier.height(12.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = state.amountText,
                    onValueChange = viewModel::onAmountChange,
                    label = { Text("금액 (${state.currencyCode}) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = state.amountError != null,
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            state.amountError?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(12.dp))

            Text("결제 주기", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(4.dp))
            SingleChoiceRow(
                options = PaymentCycle.entries.toList(),
                selected = state.cycle,
                label = { it.label },
                onSelect = viewModel::onCycleChange
            )
            Spacer(Modifier.height(16.dp))

            // 무료 체험: 종료일을 첫 결제일로 저장하고, 결제 알림 대신 체험 종료 알림을 보냄
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("무료 체험 중", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "체험이 끝나기 3일 전과 당일에 알려드려요",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = state.isFreeTrial, onCheckedChange = viewModel::onFreeTrialChange)
            }
            Spacer(Modifier.height(8.dp))

            DatePickerField(
                label = if (state.isFreeTrial) "체험 종료일 (첫 결제일) *" else "다음 결제일 *",
                date = state.nextPaymentDate,
                error = state.nextPaymentDateError,
                formatter = formatter,
                onDateSelected = viewModel::onNextPaymentDateChange
            )
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = state.paymentMethod,
                onValueChange = viewModel::onPaymentMethodChange,
                label = { Text("결제 수단") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))

            DatePickerField(
                label = "시작일",
                date = state.startDate,
                error = null,
                formatter = formatter,
                maxDate = LocalDate.now(),
                onDateSelected = viewModel::onStartDateChange
            )
            Spacer(Modifier.height(16.dp))

            Text("카테고리", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(4.dp))
            CategoryDropdown(selected = state.category, onSelect = viewModel::onCategoryChange)
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = state.memo,
                onValueChange = viewModel::onMemoChange,
                label = { Text("메모") },
                supportingText = {
                    Text("${state.memo.length}/$MEMO_MAX", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End)
                },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(24.dp))
            Button(
                onClick = viewModel::onSaveClick,
                enabled = state.isSaveEnabled,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Text(if (state.isEditMode) "저장" else "추가")
                }
            }
        }
    }

    if (state.showDiscardDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissDiscardDialog,
            title = { Text("작성 중인 내용이 사라져요") },
            text = { Text("그래도 이 화면에서 나갈까요?") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.dismissDiscardDialog()
                    onBack()
                }) { Text("나가기") }
            },
            dismissButton = { TextButton(onClick = viewModel::dismissDiscardDialog) { Text("계속 작성") } }
        )
    }
}

@Composable
private fun <T> SingleChoiceRow(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                label = { Text(label(option)) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryDropdown(selected: SubscriptionCategory, onSelect: (SubscriptionCategory) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected.label,
            onValueChange = {},
            readOnly = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor().fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            SubscriptionCategory.entries.forEach { category ->
                DropdownMenuItem(
                    text = { Text(category.label) },
                    onClick = {
                        onSelect(category)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun DatePickerField(
    label: String,
    date: LocalDate?,
    error: String?,
    formatter: DateTimeFormatter,
    maxDate: LocalDate? = null,
    onDateSelected: (LocalDate) -> Unit
) {
    val context = LocalContext.current
    val base = date ?: LocalDate.now()

    OutlinedTextField(
        value = date?.format(formatter) ?: "",
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        placeholder = { Text("날짜를 선택해 주세요") },
        isError = error != null,
        supportingText = { error?.let { Text(it, color = MaterialTheme.colorScheme.error) } },
        trailingIcon = {
            TextButton(onClick = {
                DatePickerDialog(
                    context,
                    { _, year, month, dayOfMonth -> onDateSelected(LocalDate.of(year, month + 1, dayOfMonth)) },
                    base.year, base.monthValue - 1, base.dayOfMonth
                ).apply {
                    maxDate?.let { datePicker.maxDate = it.toEpochMillisCompat() }
                }.show()
            }) { Text("선택") }
        },
        modifier = Modifier.fillMaxWidth()
    )
}

private fun LocalDate.toEpochMillisCompat(): Long =
    this.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()


/**
 * FN-23 아이콘 선택. 방식: "서비스 이미지 불러오기"(기본, 검색 후보) / "직접 이미지 추가"(갤러리 → 정사각형 → 업로드)
 * 맨 앞 "없음"은 이름 첫 글자 아바타
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IconPicker(
    state: SubscriptionFormUiState,
    onSelect: (String?) -> Unit,
    onModeChange: (IconMode) -> Unit,
    onImagePicked: (ByteArray?) -> Unit
) {
    val serviceName = state.serviceName
    val selected = state.iconUrl
    if (serviceName.isBlank() && selected == null && state.iconMode == IconMode.SEARCH) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            // 가운데를 정사각형으로 잘라 512px JPEG 로 변환 (서버 D-14 기준: JPG·PNG, 5MB 이하)
            onImagePicked(ImageCompressor.toJpeg(context.applicationContext, uri, maxSide = 512, square = true))
        }
    }
    val pickImage = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("아이콘", style = MaterialTheme.typography.labelLarge)
            if (state.isSearchingIcon || state.isUploadingIcon) {
                Spacer(Modifier.width(8.dp))
                CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
            }
        }
        Spacer(Modifier.height(8.dp))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            IconMode.entries.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = state.iconMode == mode,
                    onClick = { onModeChange(mode) },
                    shape = SegmentedButtonDefaults.itemShape(index, IconMode.entries.size)
                ) { Text(if (mode == IconMode.SEARCH) "서비스 이미지 불러오기" else "직접 이미지 추가") }
            }
        }
        Spacer(Modifier.height(10.dp))

        if (state.iconMode == IconMode.SEARCH) {
            // 수정 화면에서 기존 아이콘이 후보에 없으면 맨 앞에 함께 보여줌 (직접 올린 아이콘은 다른 탭에서)
            val keep = selected?.takeUnless { it.startsWith(UPLOADED_ICON_PREFIX) }
            val urls = (listOfNotNull(keep) + state.iconCandidates.map { it.imageUrl }).distinct()
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item { IconChoice(selected == null, "아이콘 없음", { onSelect(null) }) { ServiceAvatar(serviceName.ifBlank { "?" }, null, 44.dp) } }
                items(urls) { url ->
                    IconChoice(selected == url, "아이콘 후보", { onSelect(url) }) { ServiceAvatar(serviceName, url, 44.dp) }
                }
            }
            if (!state.isSearchingIcon && state.iconCandidates.isEmpty() && serviceName.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text("찾은 아이콘이 없어요. 이름 첫 글자로 표시돼요", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val uploaded = state.uploadedIconUrl
                IconChoice(selected != null && selected == uploaded, "직접 올린 아이콘", {
                    if (uploaded != null) onSelect(uploaded) else pickImage()
                }) { ServiceAvatar(serviceName.ifBlank { "?" }, uploaded, 44.dp) }
                Spacer(Modifier.width(12.dp))
                OutlinedButton(onClick = pickImage, enabled = !state.isUploadingIcon) {
                    Text(when {
                        state.isUploadingIcon -> "올리는 중…"
                        uploaded == null -> "갤러리에서 선택"
                        else -> "다른 이미지 선택"
                    })
                }
            }
            Spacer(Modifier.height(4.dp))
            Text("가운데를 정사각형으로 잘라서 올려요", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        state.iconError?.let {
            Spacer(Modifier.height(4.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun IconChoice(selected: Boolean, label: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(56.dp)
            .clip(shape)
            .border(if (selected) 2.dp else 1.dp, if (selected) MoadokColors.Brand else MoadokColors.Border, shape)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .semantics { contentDescription = if (selected) "$label, 선택됨" else label }
    ) { content() }
}
