package com.moadok.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moadok.di.AppContainer
import com.moadok.ui.common.ViewModelFactory
import com.moadok.ui.party.formatMoney

@Composable
fun NetSpendingCard(appContainer: AppContainer, modifier: Modifier = Modifier) {
    val vm: NetSpendingViewModel = viewModel(
        factory = ViewModelFactory {
            NetSpendingViewModel(appContainer.subscriptionRepository, appContainer.partyRepository)
        }
    )
    val list by vm.netSpending.collectAsState()
    if (list.isEmpty()) return

    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("순수 지출", style = MaterialTheme.typography.titleSmall)   // 임시 문구
            list.forEach { s ->
                Text(formatMoney(s.net, s.currencyCode), style = MaterialTheme.typography.headlineSmall)
                Text(
                    "구독 ${formatMoney(s.ownTotal, s.currencyCode)}" +
                            " − 받을 ${formatMoney(s.receive, s.currencyCode)}" +
                            " + 보낼 ${formatMoney(s.send, s.currencyCode)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}