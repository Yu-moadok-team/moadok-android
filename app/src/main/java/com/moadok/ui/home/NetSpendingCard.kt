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

/** 홈 화면에서 요약 카드와 같은 인스턴스를 쓰도록 공용 생성 함수 (같은 화면에서 viewModel()은 같은 객체를 돌려줌) */
@Composable
fun netSpendingViewModel(appContainer: AppContainer): NetSpendingViewModel = viewModel(
    factory = ViewModelFactory {
        NetSpendingViewModel(appContainer.subscriptionRepository, appContainer.partyRepository, appContainer.statisticsRepository)
    }
)

@Composable
fun NetSpendingCard(appContainer: AppContainer, modifier: Modifier = Modifier) {
    val vm = netSpendingViewModel(appContainer)
    val ui by vm.netSpending.collectAsState()
    if (ui.items.isEmpty()) return

    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // FN-19 명세: SCR-03 "이번 달 순수 지출"
            Text(if (ui.converted) "이번 달 순수 지출" else "순수 지출", style = MaterialTheme.typography.titleSmall)
            ui.items.forEach { s ->
                Text(formatMoney(s.net, s.currencyCode), style = MaterialTheme.typography.headlineSmall)
                Text(
                    "구독 ${formatMoney(s.ownTotal, s.currencyCode)}" +
                            " − 받을 ${formatMoney(s.receive, s.currencyCode)}" +
                            " + 보낼 ${formatMoney(s.send, s.currencyCode)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (ui.converted) {
                Text(
                    "외화 구독·파티 금액은 결제일 환율로 환산했어요 (참고용)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
