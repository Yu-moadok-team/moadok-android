package com.moadok.ui.subscription.list

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moadok.data.model.SubscriptionStatus
import com.moadok.di.AppContainer
import com.moadok.ui.common.ViewModelFactory
import java.time.format.DateTimeFormatter

@Composable
fun SubscriptionListScreen(
    appContainer: AppContainer,
    onItemClick: (String) -> Unit,
    onAddClick: () -> Unit
) {
    val viewModel: SubscriptionListViewModel = viewModel(
        factory = ViewModelFactory { SubscriptionListViewModel(appContainer.subscriptionRepository) }
    )
    val state by viewModel.uiState.collectAsState()
    val formatter = remember { DateTimeFormatter.ofPattern("M월 d일") }

    Scaffold(
        topBar = { TopAppBar(title = { Text("내 구독") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddClick) {
                Icon(Icons.Filled.Add, contentDescription = "구독 추가")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            TabRow(selectedTabIndex = if (state.tab == SubscriptionTab.ACTIVE) 0 else 1) {
                Tab(
                    selected = state.tab == SubscriptionTab.ACTIVE,
                    onClick = { viewModel.onTabSelected(SubscriptionTab.ACTIVE) },
                    text = { Text("구독중 ${state.activeCount}") }
                )
                Tab(
                    selected = state.tab == SubscriptionTab.CANCELED,
                    onClick = { viewModel.onTabSelected(SubscriptionTab.CANCELED) },
                    text = { Text("해지됨 ${state.canceledCount}") }
                )
            }

            if (state.items.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        if (state.tab == SubscriptionTab.ACTIVE) "등록된 구독이 없어요" else "해지된 구독이 없어요"
                    )
                    if (state.tab == SubscriptionTab.ACTIVE) {
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(onClick = onAddClick) { Text("구독 추가하기") }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.items, key = { it.id }) { sub ->
                        Card(onClick = { onItemClick(sub.id) }, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(16.dp).fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sub.serviceName, style = MaterialTheme.typography.titleMedium)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        if (sub.status == SubscriptionStatus.ACTIVE)
                                            "다음 결제일 ${sub.nextPaymentDate.format(formatter)}"
                                        else
                                            "${sub.canceledDate?.format(formatter) ?: ""} 해지됨",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Text("%,d원".format(sub.amount), fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}
