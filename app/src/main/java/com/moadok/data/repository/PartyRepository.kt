package com.moadok.data.repository

import com.moadok.data.model.Party
import com.moadok.data.model.PartyRole
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

data class PartyInput(
    val subscriptionId: String,
    val serviceName: String,
    val currencyCode: String,
    val totalAmount: Long,
    val role: PartyRole,
    val headcount: Int,
    val names: List<String>
)

/** 호스트 단독 기록(D-01). BE 연동 시 같은 인터페이스의 Remote 구현으로 AppContainer에서만 교체 */
interface PartyRepository {
    val parties: StateFlow<List<Party>>
    fun getById(id: String): Party?
    suspend fun add(input: PartyInput): Party
    suspend fun update(id: String, input: PartyInput): Party?
    suspend fun delete(id: String)
}

class MockPartyRepository : PartyRepository {
    private val _parties = MutableStateFlow<List<Party>>(emptyList())
    override val parties: StateFlow<List<Party>> = _parties.asStateFlow()

    override fun getById(id: String) = _parties.value.firstOrNull { it.id == id }

    override suspend fun add(input: PartyInput): Party {
        val party = input.toParty(UUID.randomUUID().toString())
        _parties.update { it + party }
        return party
    }

    override suspend fun update(id: String, input: PartyInput): Party? {
        if (getById(id) == null) return null
        val party = input.toParty(id)
        _parties.update { list -> list.map { if (it.id == id) party else it } }
        return party
    }

    override suspend fun delete(id: String) {
        _parties.update { list -> list.filterNot { it.id == id } }
    }

    private fun PartyInput.toParty(id: String) = Party(
        id = id, subscriptionId = subscriptionId, serviceName = serviceName,
        currencyCode = currencyCode, totalAmount = totalAmount,
        role = role, headcount = headcount, names = names
    )
}