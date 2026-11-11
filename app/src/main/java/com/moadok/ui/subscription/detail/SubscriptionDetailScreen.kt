package com.moadok.ui.subscription.detail

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moadok.data.model.SubscriptionStatus
import com.moadok.di.AppContainer
import com.moadok.ui.common.ViewModelFactory
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionDetailScreen(
    appContainer: AppContainer,
    subscriptionId: String,
    onBack: () -> Unit,
    onEditClick: () -> Unit,
    onDeleted: () -> Unit
) {
    val viewModel: SubscriptionDetailViewModel = viewModel(
        factory = ViewModelFactory { SubscriptionDetailViewModel(subscriptionId, appContainer.subscriptionRepository) }
    )
    val state by viewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val formatter = remember { DateTimeFormatter.ofPattern("yyyy.M.d") }

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showCancelDialog by remember { mutableStateOf(false) }

    val sub = state.subscription

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(sub?.serviceName ?: "") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "뒤로가기") }
                },
                actions = {
                    if (sub != null) {
                        IconButton(onClick = onEditClick) { Icon(Icons.Filled.Edit, contentDescription = "수정") }
                    }
                }
            )
        }
    ) { padding ->
        if (sub == null) {
            Box(modifier = Modifier.padding(padding).fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                if (!state.isLoading) Text("구독 정보를 찾을 수 없어요")
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            Text("결제 정보", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            InfoRow("금액", "%,d원 / ${sub.cycle.label}".format(sub.amount))
            InfoRow("다음 결제일", sub.nextPaymentDate.format(formatter))
            sub.paymentMethod?.let { InfoRow("결제 수단", it) }
            sub.startDate?.let { InfoRow("시작일", it.format(formatter)) }
            InfoRow("카테고리", sub.category.label)
            sub.memo?.takeIf { it.isNotBlank() }?.let { InfoRow("메모", it) }
            InfoRow("상태", if (sub.status == SubscriptionStatus.ACTIVE) "구독중" else "해지됨 (${sub.canceledDate?.format(formatter) ?: "-"})")

            Spacer(Modifier.height(24.dp))
            Text("최근 결제", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            if (sub.recentPayments.isEmpty()) {
                Text("최근 결제 내역이 없어요", style = MaterialTheme.typography.bodySmall)
            } else {
                sub.recentPayments.take(3).forEach { payment ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(payment.date.format(formatter), modifier = Modifier.weight(1f))
                        Text("%,d원 완료".format(payment.amount), fontWeight = FontWeight.Medium)
                    }
                }
            }

            Spacer(Modifier.height(32.dp))
            if (sub.status == SubscriptionStatus.ACTIVE) {
                OutlinedButton(onClick = { showCancelDialog = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("해지됨으로 표시")
                }
                Spacer(Modifier.height(8.dp))
                // FN-15(해지 페이지 이동)는 5주차 범위라 이번 빌드에서는 비활성 처리
                OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
                    Text("해지 페이지로 이동 (5주차 예정)")
                }
                Spacer(Modifier.height(8.dp))
            }
            TextButton(
                onClick = { showDeleteDialog = true },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("삭제")
            }
        }
    }

    if (showCancelDialog) {
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            title = { Text("해지됨으로 표시할까요?") },
            text = { Text("결제 알림도 함께 꺼져요") },
            confirmButton = {
                TextButton(onClick = {
                    showCancelDialog = false
                    scope.launch { viewModel.markCanceled() }
                }) { Text("확인") }
            },
            dismissButton = { TextButton(onClick = { showCancelDialog = false }) { Text("취소") } }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("이 구독을 삭제할까요?") },
            text = { Text("삭제한 구독 정보는 다시 복구할 수 없어요") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    scope.launch {
                        viewModel.delete()
                        onDeleted()
                    }
                }) { Text("삭제", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("취소") } }
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(label, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outline)
        Text(value, fontWeight = FontWeight.Medium)
    }
}
