package com.moadok.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moadok.data.model.Subscription
import com.moadok.data.model.SubscriptionStatus
import com.moadok.data.repository.AuthRepository
import com.moadok.data.repository.SubscriptionRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class UpcomingPayment(
    val subscription: Subscription,
    val isImminent: Boolean // 3일 이내 "임박"
)

data class HomeUiState(
    val userName: String,
    val upcomingPayments: List<UpcomingPayment>
    // 총 지출·순수 지출·카테고리 도넛은 FN-12/19 (4·5주차)에서 연결 예정
)

class HomeViewModel(
    private val authRepository: AuthRepository,
    subscriptionRepository: SubscriptionRepository
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = subscriptionRepository.subscriptions
        .map { list -> buildState(list) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = buildState(emptyList())
        )

    private fun buildState(subscriptions: List<Subscription>): HomeUiState {
        val today = LocalDate.now()
        val upcoming = subscriptions
            .filter { it.status == SubscriptionStatus.ACTIVE && !it.nextPaymentDate.isBefore(today) }
            .sortedBy { it.nextPaymentDate }
            .take(3) // 홈에는 최대 3개 (FN-10)
            .map { sub ->
                val daysLeft = ChronoUnit.DAYS.between(today, sub.nextPaymentDate)
                UpcomingPayment(sub, isImminent = daysLeft in 0..3)
            }
        return HomeUiState(userName = authRepository.currentUser()?.name ?: "회원", upcomingPayments = upcoming)
    }
}
