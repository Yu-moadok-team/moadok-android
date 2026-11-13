package com.moadok.ui.subscription.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moadok.data.model.Subscription
import com.moadok.data.repository.SubscriptionRepository
import com.moadok.data.repository.CancellationRepository
import com.moadok.data.repository.CancellationResult
import com.moadok.data.repository.OfficialCancellationRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** 파티 공유 정보. 파티 기능(5주차, FN-16~19) 연동 전까지는 null. */
data class PartyShareInfo(
    val isHost: Boolean,
    val memberCount: Int
)

data class SubscriptionDetailUiState(
    val subscription: Subscription? = null,
    val isLoading: Boolean = true,
    // TODO(FN-16~19): 파티 저장소가 생기면 uiState 조합 시 채워 주세요. 값이 있으면 비용 분석에 "파티 절약"이 표시돼요.
    val party: PartyShareInfo? = null
)

class SubscriptionDetailViewModel(
    private val subscriptionId: String,
    private val repository: SubscriptionRepository,
    private val cancellationRepository: CancellationRepository = OfficialCancellationRepository()
) : ViewModel() {

    val uiState: StateFlow<SubscriptionDetailUiState> = repository.subscriptions
        .map { list -> SubscriptionDetailUiState(subscription = list.find { it.id == subscriptionId }?.let {
            it.copy(recentPayments = it.recentPayments.distinctBy { payment -> payment.date }.sortedByDescending { payment -> payment.date })
        }, isLoading = false) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SubscriptionDetailUiState())

    suspend fun markCanceled() {
        repository.markAsCanceled(subscriptionId)
    }

    suspend fun delete() {
        repository.delete(subscriptionId)
    }

    suspend fun cancellationDestination(): CancellationResult {
        val sub = repository.getById(subscriptionId) ?: return CancellationResult.NotAvailable
        return cancellationRepository.findDestination(sub)
    }
}