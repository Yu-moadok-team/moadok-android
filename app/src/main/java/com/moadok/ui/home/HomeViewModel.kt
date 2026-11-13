package com.moadok.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moadok.data.model.Subscription
import com.moadok.data.repository.AuthRepository
import com.moadok.data.repository.SubscriptionRepository
import com.moadok.domain.CategoryMetric
import com.moadok.domain.PaymentCalculator
import com.moadok.domain.SpendingSummary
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
    val summary: SpendingSummary = PaymentCalculator.summary(emptyList(), YearMonth.now(), "KRW")
)
class HomeViewModel(private val authRepository: AuthRepository, repository: SubscriptionRepository) : ViewModel() {
    private val month = MutableStateFlow(YearMonth.now())
    private val currency = MutableStateFlow("KRW")
    private val metric = MutableStateFlow(CategoryMetric.AMOUNT)
    val uiState: StateFlow<HomeUiState> = combine(repository.subscriptions, month, currency, metric) { list, selectedMonth, requestedCurrency, selectedMetric ->
        val currencies = list.map { it.currencyCode }.distinct().sorted().ifEmpty { listOf("KRW") }
        val selectedCurrency = requestedCurrency.takeIf { it in currencies } ?: currencies.first()
        val today = LocalDate.now()
        val upcoming = list.mapNotNull { PaymentCalculator.nextOccurrence(it, today) }
            .sortedBy { it.date }.map {
                UpcomingPayment(it.subscription.copy(nextPaymentDate = it.date), ChronoUnit.DAYS.between(today, it.date) in 0..3)
            }
        HomeUiState(authRepository.currentUser()?.name ?: "회원", upcoming, selectedMonth, selectedCurrency,
            currencies, selectedMetric, PaymentCalculator.summary(list, selectedMonth, selectedCurrency))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun moveMonth(offset: Long) { month.value = month.value.plusMonths(offset) }
    fun selectCurrency(value: String) { currency.value = value }
    fun selectMetric(value: CategoryMetric) { metric.value = value }
}
