package com.moadok.domain.spending

import com.moadok.data.model.Party
import com.moadok.data.model.PartyRole
import com.moadok.domain.party.PartyCalculator

/** 한 통화의 순수 지출 계산 결과 */
data class NetSpending(
    val currencyCode: String,
    val ownTotal: Long,     // 본인 결제 구독 합계 (멤버 파티 구독 제외)
    val receive: Long,      // 호스트로서 받을 금액 합
    val send: Long          // 멤버로서 보낼 금액 합
) {
    /** 순수 지출 = 구독 합계 − 받을 금액 + 보낼 금액 */
    val net: Long get() = ownTotal - receive + send
}

/** 계산에 쓰는 구독 최소 정보 (Subscription 모델에 의존하지 않도록 분리) */
data class SpendingEntry(
    val subscriptionId: String,
    val amount: Long,
    val currencyCode: String
)

object NetSpendingCalculator {

    fun calculate(entries: List<SpendingEntry>, parties: List<Party>): List<NetSpending> {
        val byId = entries.associateBy { it.subscriptionId }
        // 구독이 남아 있는 파티만 반영
        val activeParties = parties.filter { it.subscriptionId in byId }
        // 멤버 파티에 연결된 구독은 내가 결제하지 않으므로 합계에서 제외
        val memberSubIds = activeParties.filter { it.role == PartyRole.MEMBER }.map { it.subscriptionId }.toSet()

        val own = HashMap<String, Long>()
        val receive = HashMap<String, Long>()
        val send = HashMap<String, Long>()

        for (e in entries) {
            if (e.subscriptionId in memberSubIds) continue
            own[e.currencyCode] = (own[e.currencyCode] ?: 0L) + e.amount
        }
        for (p in activeParties) {
            if (p.role == PartyRole.HOST) {
                val r = PartyCalculator.hostReceive(p.totalAmount, p.headcount) ?: continue
                receive[p.currencyCode] = (receive[p.currencyCode] ?: 0L) + r
            } else {
                val s = PartyCalculator.perPerson(p.totalAmount, p.headcount) ?: continue
                send[p.currencyCode] = (send[p.currencyCode] ?: 0L) + s
            }
        }

        val currencies = (own.keys + receive.keys + send.keys).sorted()
        return currencies.map {
            NetSpending(it, own[it] ?: 0L, receive[it] ?: 0L, send[it] ?: 0L)
        }
    }
}