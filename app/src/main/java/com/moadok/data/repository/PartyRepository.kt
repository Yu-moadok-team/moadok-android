package com.moadok.data.repository

import com.moadok.data.model.Party
import com.moadok.data.model.PartyRole
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

data class PartyInput(
    val subscriptionId: String,
    val serviceName: String,
    val currencyCode: String,
    val totalAmount: Long,
    val role: PartyRole,
    val headcount: Int,
    val names: List<String>,
    val cycleStart: LocalDate? = null   // 생성 시점의 결제 주기 시작일 (FN-18)
)

/** 납부 상태 변경 이력 (FN-18) */
data class PaymentLog(
    val partyId: String,
    val memberName: String,
    val paid: Boolean,
    val changedAt: LocalDateTime
)

/** 호스트 단독 기록(D-01). BE 연동 시 같은 인터페이스의 Remote 구현으로 AppContainer에서만 교체 */
interface PartyRepository {
    val parties: StateFlow<List<Party>>
    val history: StateFlow<List<PaymentLog>>
    fun getById(id: String): Party?
    suspend fun add(input: PartyInput): Party
    suspend fun update(id: String, input: PartyInput): Party?
    suspend fun delete(id: String)

    /** 파티원 납부 상태 변경 + 이력 저장 (호스트 파티만) */
    suspend fun setPaid(partyId: String, index: Int, paid: Boolean)

    /** 새 결제 주기 시작: 전원 미납으로 초기화 */
    suspend fun resetPaid(partyId: String, cycleStart: LocalDate)
}

class MockPartyRepository : PartyRepository {
    private val _parties = MutableStateFlow<List<Party>>(emptyList())
    override val parties: StateFlow<List<Party>> = _parties.asStateFlow()

    private val _history = MutableStateFlow<List<PaymentLog>>(emptyList())
    override val history: StateFlow<List<PaymentLog>> = _history.asStateFlow()

    override fun getById(id: String) = _parties.value.firstOrNull { it.id == id }

    override suspend fun add(input: PartyInput): Party {
        val party = Party(
            id = UUID.randomUUID().toString(),
            subscriptionId = input.subscriptionId, serviceName = input.serviceName,
            currencyCode = input.currencyCode, totalAmount = input.totalAmount,
            role = input.role, headcount = input.headcount, names = input.names,
            paid = if (input.role == PartyRole.HOST) List(input.names.size) { false } else emptyList(),
            resetMarker = input.cycleStart
        )
        _parties.update { it + party }
        return party
    }

    override suspend fun update(id: String, input: PartyInput): Party? {
        val old = getById(id) ?: return null
        val party = old.copy(
            subscriptionId = input.subscriptionId, serviceName = input.serviceName,
            currencyCode = input.currencyCode, totalAmount = input.totalAmount,
            role = input.role, headcount = input.headcount, names = input.names,
            // 같은 순서의 파티원은 기존 납부 상태 유지, 늘어난 칸은 미납
            paid = if (input.role == PartyRole.HOST) {
                List(input.names.size) { i -> if (old.role == PartyRole.HOST) old.paid.getOrElse(i) { false } else false }
            } else emptyList(),
            resetMarker = old.resetMarker ?: input.cycleStart
        )
        _parties.update { list -> list.map { if (it.id == id) party else it } }
        return party
    }

    override suspend fun delete(id: String) {
        _parties.update { list -> list.filterNot { it.id == id } }
    }

    override suspend fun setPaid(partyId: String, index: Int, paid: Boolean) {
        val party = getById(partyId) ?: return
        if (party.role != PartyRole.HOST || index !in party.names.indices) return
        val updated = party.copy(paid = party.paid.toMutableList().also { it[index] = paid })
        _parties.update { list -> list.map { if (it.id == partyId) updated else it } }
        _history.update { it + PaymentLog(partyId, party.names[index], paid, LocalDateTime.now()) }
    }

    override suspend fun resetPaid(partyId: String, cycleStart: LocalDate) {
        _parties.update { list ->
            list.map {
                if (it.id == partyId) it.copy(paid = List(it.paid.size) { false }, resetMarker = cycleStart) else it
            }
        }
    }
}