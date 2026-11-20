package com.moadok.ui.party

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moadok.data.model.PartyRole
import com.moadok.data.repository.PartyRepository
import com.moadok.data.repository.SubscriptionRepository
import com.moadok.domain.party.PaymentPeriod
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.LocalDate

class PartyListViewModel(
    private val repo: PartyRepository,
    private val subscriptionRepo: SubscriptionRepository
) : ViewModel() {

    val parties = repo.parties

    init {
        // FN-18: 결제 주기가 새로 시작됐으면 호스트 파티의 납부 상태를 전원 미납으로 초기화
        viewModelScope.launch {
            combine(repo.parties, subscriptionRepo.subscriptions) { p, s -> p to s }
                .collect { (partyList, subs) ->
                    val today = LocalDate.now()
                    for (party in partyList) {
                        if (party.role != PartyRole.HOST) continue
                        val sub = subs.firstOrNull { it.id == party.subscriptionId } ?: continue
                        val start = PaymentPeriod.currentCycleStart(sub.nextPaymentDate, sub.cycle, today)
                        if (PaymentPeriod.needsReset(party.resetMarker, start)) {
                            repo.resetPaid(party.id, start)
                        }
                    }
                }
        }
    }

    fun setPaid(partyId: String, index: Int, paid: Boolean) {
        viewModelScope.launch { repo.setPaid(partyId, index, paid) }
    }

    fun delete(id: String) {
        viewModelScope.launch { repo.delete(id) }
    }
}