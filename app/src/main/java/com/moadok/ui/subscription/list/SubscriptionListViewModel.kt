package com.moadok.ui.subscription.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moadok.data.model.Subscription
import com.moadok.data.model.SubscriptionStatus
import com.moadok.data.repository.SubscriptionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

enum class SubscriptionTab { ACTIVE, CANCELED }

data class SubscriptionListUiState(
    val tab: SubscriptionTab = SubscriptionTab.ACTIVE,
    val activeCount: Int = 0,
    val canceledCount: Int = 0,
    val items: List<Subscription> = emptyList()
)

class SubscriptionListViewModel(private val repository: SubscriptionRepository) : ViewModel() {

    private val _tab = MutableStateFlow(SubscriptionTab.ACTIVE)

    val uiState: StateFlow<SubscriptionListUiState> = combine(repository.subscriptions, _tab) { all, tab ->
        val active = all.filter { it.status == SubscriptionStatus.ACTIVE }.sortedBy { it.nextPaymentDate }
        val canceled = all.filter { it.status == SubscriptionStatus.CANCELED }.sortedByDescending { it.canceledDate }
        SubscriptionListUiState(
            tab = tab,
            activeCount = active.size,
            canceledCount = canceled.size,
            items = if (tab == SubscriptionTab.ACTIVE) active else canceled
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SubscriptionListUiState())

    fun onTabSelected(tab: SubscriptionTab) {
        _tab.value = tab
    }
}
