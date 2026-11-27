package com.moadok.data.repository.remote

import android.util.Log
import com.moadok.data.model.Party
import com.moadok.data.model.PartyRole
import com.moadok.data.remote.ApiClient
import com.moadok.data.remote.MoadokApi
import com.moadok.data.remote.PaidRequest
import com.moadok.data.remote.PartyDto
import com.moadok.data.remote.PartyRequest
import com.moadok.data.repository.PartyInput
import com.moadok.data.repository.PartyRepository
import com.moadok.data.repository.PaymentLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * FN-16~18 서버 연동 버전.
 * 앱은 파티원을 순서(index)로, 서버는 memberId 로 구분하므로 파티마다 순서 → memberId 를 기억합니다.
 * 결제 주기가 바뀌면 서버가 납부 상태를 자동으로 초기화하므로 resetPaid() 는 다시 불러오기만 합니다.
 */
class RemotePartyRepository(private val api: MoadokApi) : PartyRepository {

    private val _parties = MutableStateFlow<List<Party>>(emptyList())
    override val parties: StateFlow<List<Party>> = _parties.asStateFlow()

    private val _history = MutableStateFlow<List<PaymentLog>>(emptyList())
    override val history: StateFlow<List<PaymentLog>> = _history.asStateFlow()

    /** 파티 ID → 서버 memberId 목록 (Party.names 와 같은 순서) */
    private val memberIds = mutableMapOf<String, List<Long>>()

    override fun getById(id: String): Party? = _parties.value.firstOrNull { it.id == id }

    suspend fun refresh() {
        val list = try {
            api.parties()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "파티 목록 불러오기 실패: ${ApiClient.errorMessage(e)}")
            return
        }
        memberIds.clear()
        list.forEach { p -> memberIds[p.id.toString()] = p.members.map { it.id } }
        _parties.value = list.map { it.toModel() }
        _history.value = list.filter { it.role == "HOST" }.flatMap { p ->
            val logs = try {
                api.partyHistory(p.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }
            logs.map { h -> PaymentLog(p.id.toString(), h.memberName, h.paid, LocalDateTime.parse(h.changedAt)) }
        }.sortedByDescending { it.changedAt }
    }

    fun clear() {
        _parties.value = emptyList()
        _history.value = emptyList()
        memberIds.clear()
    }

    override suspend fun add(input: PartyInput): Party = try {
        val dto = api.createParty(input.toRequest())
        refresh()
        getById(dto.id.toString()) ?: dto.toModel()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // 인터페이스가 Party 를 돌려줘야 해서, 실패하면 로그만 남기고 목록에는 넣지 않음
        Log.e(TAG, "파티 생성 실패: ${ApiClient.errorMessage(e)}")
        Party(
            id = "",
            subscriptionId = input.subscriptionId,
            serviceName = input.serviceName,
            currencyCode = input.currencyCode,
            totalAmount = input.totalAmount,
            role = input.role,
            headcount = input.headcount,
            names = input.names
        )
    }

    override suspend fun update(id: String, input: PartyInput): Party? = try {
        api.updateParty(id.toLong(), input.toRequest())
        refresh()
        getById(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "파티 수정 실패: ${ApiClient.errorMessage(e)}")
        null
    }

    override suspend fun delete(id: String) {
        runCatching { api.deleteParty(id.toLong()) }
            .onFailure { Log.e(TAG, "파티 삭제 실패: ${ApiClient.errorMessage(it)}") }
        refresh()
    }

    override suspend fun setPaid(partyId: String, index: Int, paid: Boolean) {
        val memberId = memberIds[partyId]?.getOrNull(index) ?: return
        runCatching { api.setPaid(partyId.toLong(), memberId, PaidRequest(paid)) }
            .onFailure { Log.e(TAG, "납부 상태 변경 실패: ${ApiClient.errorMessage(it)}") }
        refresh()
    }

    override suspend fun resetPaid(partyId: String, cycleStart: LocalDate) {
        refresh()   // 초기화는 서버가 결제일 기준으로 자동 처리
    }

    private companion object {
        const val TAG = "RemotePartyRepository"
    }
}

private fun PartyInput.toRequest() = PartyRequest(
    subscriptionId = subscriptionId.toLong(),
    role = role.name,
    totalAmount = totalAmount,
    participantCount = headcount,
    members = names
)

private fun PartyDto.toModel(): Party {
    val isHost = role == "HOST"
    return Party(
        id = id.toString(),
        subscriptionId = subscriptionId.toString(),
        serviceName = serviceName,
        currencyCode = "KRW",
        totalAmount = totalAmount,
        role = if (isHost) PartyRole.HOST else PartyRole.MEMBER,
        headcount = participantCount,
        names = members.map { it.name },
        paid = if (isHost) members.map { it.paid == true } else emptyList(),
        resetMarker = LocalDate.parse(periodAnchor)
    )
}
