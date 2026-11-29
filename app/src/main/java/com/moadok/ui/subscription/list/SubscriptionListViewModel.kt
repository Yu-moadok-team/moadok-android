package com.moadok.ui.subscription.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moadok.data.model.Subscription
import com.moadok.data.model.SubscriptionStatus
import com.moadok.data.repository.MonthlyStatistics
import com.moadok.data.repository.NoStatisticsRepository
import com.moadok.data.repository.StatisticsRepository
import com.moadok.data.repository.SubscriptionRepository
import com.moadok.data.repository.toSummary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import com.moadok.domain.CategoryMetric
import com.moadok.domain.PaymentCalculator
import com.moadok.domain.PaymentOccurrence
import com.moadok.domain.SpendingSummary
import kotlinx.coroutines.flow.*
import java.time.LocalDate
import java.time.YearMonth

enum class SubscriptionTab { ACTIVE, CANCELED }
data class CalendarSelection(
    val focus: LocalDate = LocalDate.now(),
    val monthly: Boolean = false,
    val selectedDate: LocalDate? = null,
    val tab: SubscriptionTab = SubscriptionTab.ACTIVE,
    val currency: String = "KRW",
    val metric: CategoryMetric = CategoryMetric.AMOUNT
)
data class SubscriptionListUiState(
    val tab: SubscriptionTab = SubscriptionTab.ACTIVE,
    val activeCount: Int = 0,
    val canceledCount: Int = 0,
    val items: List<Subscription> = emptyList(),
    val selection: CalendarSelection = CalendarSelection(),
    val days: List<LocalDate> = emptyList(),
    val payments: Map<LocalDate, List<PaymentOccurrence>> = emptyMap(),
    val currencies: List<String> = listOf("KRW"),
    val summary: SpendingSummary = PaymentCalculator.summary(emptyList(), YearMonth.now(), "KRW"),
    /** 요약에 외화 결제를 결제일 환율로 원화 환산한 금액이 포함됨 (서버 통계) */
    val converted: Boolean = false
)
class SubscriptionListViewModel(
    private val repository: SubscriptionRepository,
    statistics: StatisticsRepository = NoStatisticsRepository
) : ViewModel() {
    private val selection = MutableStateFlow(CalendarSelection())

    /** FN-12: 보고 있는 달의 서버 통계(원화). 홈 요약과 같은 숫자. 실패하면 null → 통화별 기기 계산 */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val serverStats: Flow<MonthlyStatistics?> =
        combine(selection.map { YearMonth.from(it.focus) }.distinctUntilChanged(), repository.subscriptions) { m, _ -> m }
            .mapLatest { statistics.monthly(it) }
            .onStart { emit(null) }

    val uiState: StateFlow<SubscriptionListUiState> = combine(repository.subscriptions, selection, serverStats) { all, requested, stats ->
        val currencies = all.map { it.currencyCode }.distinct().sorted().ifEmpty { listOf("KRW") }
        val selected = requested.copy(currency = requested.currency.takeIf { it in currencies } ?: currencies.first())
        val active = all.filter { it.status == SubscriptionStatus.ACTIVE }.sortedBy { it.nextPaymentDate }
        val canceled = all.filter { it.status == SubscriptionStatus.CANCELED }.sortedByDescending { it.canceledDate }
        val days = PaymentCalculator.calendarDays(selected.focus, selected.monthly)
        val tabItems = if (selected.tab == SubscriptionTab.ACTIVE) active else canceled
        val payments = PaymentCalculator.occurrences(tabItems, days.first(), days.last()).groupBy { it.date }
        val filtered = if (selected.selectedDate == null) tabItems else {
            val ids = payments[selected.selectedDate].orEmpty().map { it.subscription.id }.toSet()
            tabItems.filter { it.id in ids }
        }
        val month = YearMonth.from(selected.focus)
        if (stats != null && stats.month == month) {
            // 서버: 모든 통화를 원화로 합산 (메일에서 가져온 지난 결제 포함). 통화 선택은 필요 없음
            SubscriptionListUiState(selected.tab, active.size, canceled.size, filtered, selected.copy(currency = "KRW"),
                days, payments, listOf("KRW"), stats.toSummary(all), stats.converted)
        } else {
            SubscriptionListUiState(selected.tab, active.size, canceled.size, filtered, selected, days, payments, currencies,
                PaymentCalculator.summary(all, month, selected.currency))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SubscriptionListUiState())

    fun onTabSelected(tab: SubscriptionTab) { selection.update { it.copy(tab = tab, selectedDate = null) } }
    fun toggleMonthly() { selection.update { it.copy(monthly = !it.monthly) } }
    fun selectDate(date: LocalDate) { selection.update { it.copy(focus = date, selectedDate = if (it.selectedDate == date) null else date) } }
    fun clearDate() { selection.update { it.copy(selectedDate = null) } }
    fun today() { selection.update { it.copy(focus = LocalDate.now(), selectedDate = null) } }
    fun selectCurrency(value: String) { selection.update { it.copy(currency = value) } }
    fun selectMetric(value: CategoryMetric) { selection.update { it.copy(metric = value) } }
    fun move(direction: Long) {
        selection.update { it.copy(focus = if (it.monthly) it.focus.plusMonths(direction) else it.focus.plusWeeks(direction), selectedDate = null) }
    }
}
