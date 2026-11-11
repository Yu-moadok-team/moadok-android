package com.moadok.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moadok.di.AppContainer
import com.moadok.ui.common.ViewModelFactory
import java.time.format.DateTimeFormatter

@Composable
fun HomeScreen(
    appContainer: AppContainer,
    onSeeAllClick: () -> Unit,
    onItemClick: (String) -> Unit
) {
    val viewModel: HomeViewModel = viewModel(
        factory = ViewModelFactory { HomeViewModel(appContainer.authRepository, appContainer.subscriptionRepository) }
    )
    val state by viewModel.uiState.collectAsState()
    val formatter = remember { DateTimeFormatter.ofPattern("M월 d일") }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("안녕하세요, ${state.userName}님") })
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize().padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("다가오는 결제", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onSeeAllClick) { Text("전체 보기") }
            }
            Spacer(Modifier.height(8.dp))

            if (state.upcomingPayments.isEmpty()) {
                EmptyUpcomingState(onSeeAllClick)
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.upcomingPayments) { payment ->
                        Card(onClick = { onItemClick(payment.subscription.id) }, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(16.dp).fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(payment.subscription.serviceName, style = MaterialTheme.typography.titleMedium)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "${payment.subscription.nextPaymentDate.format(formatter)} 결제 예정",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                AssistChip(
                                    onClick = {},
                                    label = { Text(if (payment.isImminent) "임박" else "예정") }
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    "%,d원".format(payment.subscription.amount),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyUpcomingState(onAddClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("등록된 구독이 없어요", style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onAddClick) { Text("구독 추가하러 가기") }
    }
}
