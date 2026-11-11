package com.moadok.ui.subscription.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moadok.data.model.Subscription
import com.moadok.data.repository.SubscriptionRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class SubscriptionDetailUiState(
    val subscription: Subscription? = null,
    val isLoading: Boolean = true
)

class SubscriptionDetailViewModel(
    private val subscriptionId: String,
    private val repository: SubscriptionRepository
) : ViewModel() {

    val uiState: StateFlow<SubscriptionDetailUiState> = repository.subscriptions
        .map { list -> SubscriptionDetailUiState(subscription = list.find { it.id == subscriptionId }, isLoading = false) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SubscriptionDetailUiState())

    suspend fun markCanceled() {
        repository.markAsCanceled(subscriptionId)
    }

    suspend fun delete() {
        repository.delete(subscriptionId)
    }
}
