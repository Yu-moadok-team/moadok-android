package com.moadok.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moadok.data.repository.MonthlyStatistics
import com.moadok.data.repository.NoStatisticsRepository
import com.moadok.data.repository.PartyRepository
import com.moadok.data.repository.StatisticsRepository
import com.moadok.data.repository.SubscriptionRepository
import com.moadok.domain.spending.NetSpending
import com.moadok.domain.spending.NetSpendingCalculator
import com.moadok.domain.spending.SpendingEntry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth

/**
 * converted=true: 서버 통계로 계산한 이번 달 원화 순수 지출 1건 (홈 총 지출과 같은 기준)
 * converted=false: 서버 통계가 없을 때의 기기 계산 (통화별, 구독 금액 기준)
 */
data class NetSpendingUi(val items: List<NetSpending> = emptyList(), val converted: Boolean = false) {
    /** 요약 카드의 "파티 정산 반영 순수 지출"에 쓸 값. 해당 통화가 없으면 null */
    fun netFor(currency: String): Long? = items.firstOrNull { it.currencyCode == currency }?.net
}

class NetSpendingViewModel(
    subscriptionRepo: SubscriptionRepository,
    partyRepo: PartyRepository,
    statistics: StatisticsRepository = NoStatisticsRepository
) : ViewModel() {

    /** 이번 달 서버 통계. 구독이 바뀌면 다시 불러옴 */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val monthly: Flow<MonthlyStatistics?> = subscriptionRepo.subscriptions
        .mapLatest { statistics.monthly(YearMonth.now()) }
        .onStart { emit(null) }

    val netSpending: StateFlow<NetSpendingUi> =
        combine(subscriptionRepo.subscriptions, partyRepo.parties, monthly) { subs, parties, stats ->
            // 구버전 서버는 구독별 내역이 없어 파티 정산을 환산할 수 없으므로 기기 계산으로 대체
            if (stats != null && (stats.bySubscription.isNotEmpty() || stats.total == 0L)) {
                val payments = stats.bySubscription.mapValues { (_, m) ->
                    NetSpendingCalculator.MonthlyPayment(m.paymentCount, m.amount, m.krwAmount)
                }
                NetSpendingUi(listOf(NetSpendingCalculator.calculateKrw(payments, parties)), converted = true)
            } else {
                val entries = subs.map {
                    SpendingEntry(subscriptionId = it.id, amount = it.amount, currencyCode = it.currencyCode)
                }
                NetSpendingUi(NetSpendingCalculator.calculate(entries, parties), converted = false)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NetSpendingUi())
}
