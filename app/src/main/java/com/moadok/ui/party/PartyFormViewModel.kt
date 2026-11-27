package com.moadok.ui.party

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moadok.data.model.PartyRole
import com.moadok.data.model.Subscription
import com.moadok.data.repository.PartyInput
import com.moadok.data.repository.PartyRepository
import com.moadok.data.repository.SubscriptionRepository
import com.moadok.domain.party.PartyCalculator
import com.moadok.domain.party.PaymentPeriod
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class PartyFormState(
    val subscriptions: List<Subscription> = emptyList(),
    val subscriptionId: String? = null,
    val totalText: String = "",
    val role: PartyRole = PartyRole.HOST,
    val headcount: Int = PartyCalculator.MIN_HEADCOUNT,
    val names: List<String> = listOf(""),
    val namesTouched: Boolean = false,
    val saving: Boolean = false
) {
    val selected: Subscription? get() = subscriptions.firstOrNull { it.id == subscriptionId }
    val total: Long? get() = totalText.toLongOrNull()?.takeIf { it > 0 }

    /** 호스트: 인원-1칸 / 멤버: 호스트 이름 1칸 */
    val nameSlots: Int get() = if (role == PartyRole.HOST) headcount - 1 else 1

    val namesValid: Boolean
        get() = role == PartyRole.MEMBER || names.take(nameSlots).all { it.isNotBlank() }

    val canSubmit: Boolean
        get() = selected != null && total != null && namesValid && !saving

    val perPerson: Long? get() = total?.let { PartyCalculator.perPerson(it, headcount) }
    val hostReceive: Long? get() = total?.let { PartyCalculator.hostReceive(it, headcount) }
}

class PartyFormViewModel(
    private val partyRepo: PartyRepository,
    subscriptionRepo: SubscriptionRepository,
    private val partyId: String?
) : ViewModel() {

    private val _state = MutableStateFlow(PartyFormState())
    val state: StateFlow<PartyFormState> = _state

    val isEdit: Boolean get() = partyId != null

    /** 새 구독 추가 화면으로 가기 직전의 구독 id 목록. 돌아왔을 때 새 구독을 찾는 데 사용 */
    private var knownIdsBeforeAdd: Set<String>? = null

    init {
        // 수정 모드: 기존 값 채우기
        partyId?.let { id ->
            partyRepo.getById(id)?.let { p ->
                _state.value = PartyFormState(
                    subscriptionId = p.subscriptionId,
                    totalText = p.totalAmount.toString(),
                    role = p.role,
                    headcount = p.headcount,
                    names = resize(p.names, if (p.role == PartyRole.HOST) p.headcount - 1 else 1)
                )
            }
        }
        viewModelScope.launch {
            subscriptionRepo.subscriptions.collect { list ->
                _state.update { it.copy(subscriptions = list) }
                // "새 구독 추가"에서 돌아왔으면 새로 생긴 구독을 자동 선택
                knownIdsBeforeAdd?.let { known ->
                    list.firstOrNull { it.id !in known }?.let {
                        knownIdsBeforeAdd = null
                        selectSubscription(it)
                    }
                }
            }
        }
    }

    fun onAddSubscriptionClick() {
        knownIdsBeforeAdd = _state.value.subscriptions.map { it.id }.toSet()
    }

    /** 구독을 고르면 총 요금에 구독 금액이 자동으로 들어감 (수정 가능) */
    fun selectSubscription(sub: Subscription) =
        _state.update { it.copy(subscriptionId = sub.id, totalText = sub.amount.toString()) }

    fun setTotal(text: String) = _state.update { it.copy(totalText = text.filter(Char::isDigit)) }

    fun setRole(role: PartyRole) = _state.update {
        val slots = if (role == PartyRole.HOST) it.headcount - 1 else 1
        it.copy(role = role, names = resize(it.names, slots))
    }

    fun changeHeadcount(delta: Int) = _state.update {
        val next = (it.headcount + delta).coerceIn(PartyCalculator.MIN_HEADCOUNT, PartyCalculator.MAX_HEADCOUNT)
        val slots = if (it.role == PartyRole.HOST) next - 1 else 1
        it.copy(headcount = next, names = resize(it.names, slots))
    }

    fun setName(index: Int, text: String) = _state.update {
        it.copy(names = it.names.toMutableList().also { list -> if (index in list.indices) list[index] = text.take(20) },
            namesTouched = true)   // 20자 제한은 임시 (명세에 없음)
    }

    fun submit(onDone: () -> Unit) {
        val s = _state.value
        val sub = s.selected ?: return
        val total = s.total ?: return
        if (!s.canSubmit) return

        _state.update { it.copy(saving = true) }
        val input = PartyInput(
            subscriptionId = sub.id,
            serviceName = sub.serviceName,
            currencyCode = sub.currencyCode,
            totalAmount = total,
            role = s.role,
            headcount = s.headcount,
            names = s.names.take(s.nameSlots).map { it.trim() },
            cycleStart = PaymentPeriod.currentCycleStart(sub.nextPaymentDate, sub.cycle, LocalDate.now())
        )
        viewModelScope.launch {
            if (partyId == null) partyRepo.add(input) else partyRepo.update(partyId, input)
            onDone()
        }
    }

    private fun resize(list: List<String>, size: Int) = List(size) { list.getOrElse(it) { "" } }
}