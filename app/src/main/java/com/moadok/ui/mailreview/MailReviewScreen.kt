package com.moadok.ui.mailreview

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.moadok.data.mail.BillingCycle
import com.moadok.data.mail.PaymentMailMessages
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeParseException

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MailReviewScreen(
    viewModel: MailReviewViewModel,
    onBack: () -> Unit,                   // 이전 화면으로
    onRegistered: (count: Int) -> Unit,   // SCR-03으로 이동
    onAddManually: () -> Unit             // 0건일 때 "직접 추가하기"
) {
    val state by viewModel.state.collectAsState()
    val message by viewModel.message.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(message) {
        message?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("구독 확인") },   // 제목은 임시 문구
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로 가기")
                    }
                }
            )
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (val s = state) {
                ReviewUiState.Loading -> CenterColumn {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(16.dp))
                    Text(PaymentMailMessages.LOADING)
                }
                ReviewUiState.NetworkError -> CenterColumn {
                    Text(PaymentMailMessages.ERROR_TITLE, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(PaymentMailMessages.ERROR_DESC, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = viewModel::load) { Text(PaymentMailMessages.RETRY) }
                }
                ReviewUiState.Empty -> CenterColumn {
                    Text(PaymentMailMessages.EMPTY_TITLE, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onAddManually) { Text(PaymentMailMessages.EMPTY_ACTION) }
                }
                is ReviewUiState.Content -> {
                    Column(Modifier.fillMaxSize()) {
                        LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                            items(s.items, key = { it.key }) { item ->
                                ReviewRow(
                                    item = item,
                                    onToggle = { viewModel.toggle(item.key) },
                                    onEdit = { viewModel.openEdit(item.key) }
                                )
                            }
                        }
                        Button(
                            onClick = { viewModel.registerSelected(onRegistered) },
                            enabled = s.selectedCount > 0 && !s.saving,   // 선택 0개면 비활성화
                            modifier = Modifier.fillMaxWidth().padding(16.dp)
                        ) { Text("${s.selectedCount}개 등록하기") }
                    }

                    val editing = s.items.firstOrNull { it.key == s.editingKey }
                    if (editing != null) {
                        EditSheet(
                            item = editing,
                            onDismiss = viewModel::closeEdit,
                            onSave = { n, a, d, c -> viewModel.saveEdit(editing.key, n, a, d, c) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CenterColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content
    )
}

@Composable
private fun ReviewRow(item: ReviewItem, onToggle: () -> Unit, onEdit: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .alpha(if (item.alreadyRegistered) 0.4f else 1f),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = item.selected, onCheckedChange = { onToggle() }, enabled = item.selectable)
        Column(Modifier.weight(1f)) {
            Text(item.serviceName.ifBlank { "앱 이름 확인 필요" }, style = MaterialTheme.typography.titleMedium)
            val detail = when {
                item.alreadyRegistered -> "이미 등록됨"
                item.needsCheck -> "확인 필요"
                else -> "${formatMoney(item)} · ${if (item.cycle == BillingCycle.YEARLY) "연간" else "월간"} · ${item.nextPaymentDate}"
            }
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = if (item.needsCheck && !item.alreadyRegistered) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onEdit, enabled = !item.alreadyRegistered) {
            Icon(Icons.Default.Edit, contentDescription = "수정")
        }
    }
}

private fun formatMoney(item: ReviewItem): String {
    val a = item.amount ?: return ""
    return if (item.currency == "USD") "\$" + a.setScale(2, RoundingMode.HALF_UP).toPlainString()
    else "%,d원".format(a.toLong())
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditSheet(
    item: ReviewItem,
    onDismiss: () -> Unit,
    onSave: (String, String, LocalDate?, BillingCycle?) -> Unit
) {
    var name by remember { mutableStateOf(item.serviceName) }
    var amount by remember { mutableStateOf(item.amountText) }
    var dateText by remember { mutableStateOf(item.nextPaymentDate?.toString().orEmpty()) }
    var cycle by remember { mutableStateOf(item.cycle) }

    val date: LocalDate? = try {
        if (dateText.isBlank()) null else LocalDate.parse(dateText)
    } catch (e: DateTimeParseException) {
        null
    }
    val dateInvalid = dateText.isNotBlank() && (date == null || date.isBefore(LocalDate.now()))

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = name, onValueChange = { name = it.take(30) },
                label = { Text("서비스명") }, modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = amount, onValueChange = { amount = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text("금액") }, modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = dateText, onValueChange = { dateText = it },
                label = { Text("다음 결제일 (yyyy-MM-dd)") },
                isError = dateInvalid,
                supportingText = { if (dateInvalid) Text("오늘 이후 날짜를 입력해 주세요") },
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = cycle == BillingCycle.MONTHLY,
                    onClick = { cycle = BillingCycle.MONTHLY },
                    label = { Text("월간") }
                )
                FilterChip(
                    selected = cycle == BillingCycle.YEARLY,
                    onClick = { cycle = BillingCycle.YEARLY },
                    label = { Text("연간") }
                )
            }
            Button(
                onClick = { onSave(name, amount, date, cycle) },
                enabled = !dateInvalid,
                modifier = Modifier.fillMaxWidth()
            ) { Text("저장") }
        }
    }
}