package com.moadok.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moadok.data.repository.PartyRepository
import com.moadok.data.repository.SubscriptionRepository
import com.moadok.domain.spending.NetSpending
import com.moadok.domain.spending.NetSpendingCalculator
import com.moadok.domain.spending.SpendingEntry
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class NetSpendingViewModel(
    subscriptionRepo: SubscriptionRepository,
    partyRepo: PartyRepository
) : ViewModel() {

    val netSpending: StateFlow<List<NetSpending>> =
        combine(subscriptionRepo.subscriptions, partyRepo.parties) { subs, parties ->
            val entries = subs.map {
                // 주의: 금액 필드 이름이 amount가 아니면 여기만 맞추세요
                SpendingEntry(subscriptionId = it.id, amount = it.amount, currencyCode = it.currencyCode)
            }
            NetSpendingCalculator.calculate(entries, parties)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}