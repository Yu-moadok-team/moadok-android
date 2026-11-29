package com.moadok.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moadok.data.model.Subscription
import com.moadok.data.repository.AuthRepository
import com.moadok.data.repository.MonthlyStatistics
import com.moadok.data.repository.StatisticsRepository
import com.moadok.data.repository.SubscriptionRepository
import com.moadok.domain.CategoryMetric
import com.moadok.domain.PaymentCalculator
import com.moadok.domain.SpendingSummary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

data class UpcomingPayment(val subscription: Subscription, val isImminent: Boolean)
data class HomeUiState(
    val userName: String = "회원",
    val upcomingPayments: List<UpcomingPayment> = emptyList(),
    val month: YearMonth = YearMonth.now(),
    val currency: String = "KRW",
    val currencies: List<String> = listOf("KRW"),
    val metric: CategoryMetric = CategoryMetric.AMOUNT,
    val summary: SpendingSummary = PaymentCalculator.summary(emptyList(), YearMonth.now(), "KRW"),
    /** 서버 통계(원화 환산)에 외화 결제가 포함됨 → "환산 금액(참고용)" 표시 */
    val converted: Boolean = false,
    /** 환율을 구하지 못해 합계에서 빠진 결제 건수 */
    val unconvertedCount: Int = 0
)

class HomeViewModel(
    private val authRepository: AuthRepository,
    repository: SubscriptionRepository,
    statistics: StatisticsRepository
) : ViewModel() {
    private val month = MutableStateFlow(YearMonth.now())
    private val currency = MutableStateFlow("KRW")
    private val metric = MutableStateFlow(CategoryMetric.AMOUNT)

    /** FN-12: 선택한 달의 서버 통계. 구독이 바뀌면 다시 불러옴. 실패하면 null(기기 계산 사용) */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val serverStats: Flow<MonthlyStatistics?> = combine(month, repository.subscriptions) { m, _ -> m }
        .mapLatest { statistics.monthly(it) }
        .onStart { emit(null) }

    val uiState: StateFlow<HomeUiState> = combine(
        repository.subscriptions, month, currency, metric, serverStats
    ) { list, selectedMonth, requestedCurrency, selectedMetric, stats ->
        val currencies = list.map { it.currencyCode }.distinct().sorted().ifEmpty { listOf("KRW") }
        val today = LocalDate.now()
        val upcoming = list.mapNotNull { PaymentCalculator.nextOccurrence(it, today) }
            .sortedBy { it.date }.map {
                UpcomingPayment(it.subscription.copy(nextPaymentDate = it.date), ChronoUnit.DAYS.between(today, it.date) in 0..3)
            }
        val userName = authRepository.currentUser()?.name ?: "회원"

        if (stats != null && stats.month == selectedMonth) {
            // 서버: 모든 통화를 원화로 합산. 구독 수·남은 결제 건수는 통화와 무관하게 기기에서 셈
            val perCurrency = currencies.map { PaymentCalculator.summary(list, selectedMonth, it) }
            val summary = SpendingSummary(
                month = selectedMonth,
                currencyCode = "KRW",
                total = stats.total,
                subscriptionCount = perCurrency.sumOf { it.subscriptionCount },
                previousTotal = stats.previousTotal,
                changePercent = stats.changePercent,
                categories = stats.categories,
                remainingPayments = perCurrency.sumOf { it.remainingPayments }
            )
            HomeUiState(userName, upcoming, selectedMonth, "KRW", listOf("KRW"), selectedMetric, summary,
                stats.converted, stats.unconvertedCount)
        } else {
            // 서버 통계가 없으면 기존처럼 통화별로 기기에서 계산
            val selectedCurrency = requestedCurrency.takeIf { it in currencies } ?: currencies.first()
            HomeUiState(userName, upcoming, selectedMonth, selectedCurrency, currencies, selectedMetric,
                PaymentCalculator.summary(list, selectedMonth, selectedCurrency))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun moveMonth(offset: Long) { month.value = month.value.plusMonths(offset) }
    fun selectCurrency(value: String) { currency.value = value }
    fun selectMetric(value: CategoryMetric) { metric.value = value }
}
