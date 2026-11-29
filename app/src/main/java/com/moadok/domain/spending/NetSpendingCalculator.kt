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

    /** 한 구독의 이번 달 결제 (서버 통계): 횟수, 원래 통화 합계, 결제일 환율로 환산한 원화 합계 */
    data class MonthlyPayment(val paymentCount: Int, val amount: Long, val krwAmount: Long)

    /**
     * FN-19 이번 달 순수 지출을 원화로 계산 (홈 총 지출과 같은 기준).
     * - 본인 결제 합계: 이번 달 결제의 원화 합계. 멤버 파티 구독은 제외(D-15)
     * - 받을/보낼 금액: 파티 총 요금을 그 구독의 실제 환산 비율(원화 ÷ 원래 금액)로 원화로 바꾼 뒤
     *   FN-17 규칙(÷ 인원, 원 단위 반올림)으로 1회 정산액을 구하고 × 이번 달 결제 횟수.
     *   (달러로 먼저 나누면 $20 ÷ 3 = $7처럼 달러 단위에서 잘려 오차가 커짐)
     * - 이번 달 결제가 없는 구독의 파티는 정산도 없음
     */
    fun calculateKrw(monthly: Map<String, MonthlyPayment>, parties: List<Party>): NetSpending {
        val activeParties = parties.filter { it.subscriptionId in monthly }
        val memberSubIds = activeParties.filter { it.role == PartyRole.MEMBER }.map { it.subscriptionId }.toSet()
        val own = monthly.filterKeys { it !in memberSubIds }.values.sumOf { it.krwAmount }

        var receive = 0L
        var send = 0L
        for (p in activeParties) {
            val pay = monthly.getValue(p.subscriptionId)
            if (pay.amount <= 0 || pay.paymentCount <= 0) continue
            val totalKrw = Math.round(p.totalAmount.toDouble() * pay.krwAmount / pay.amount)
            val perCycle = if (p.role == PartyRole.HOST) PartyCalculator.hostReceive(totalKrw, p.headcount)
            else PartyCalculator.perPerson(totalKrw, p.headcount)
            perCycle ?: continue
            if (p.role == PartyRole.HOST) receive += perCycle * pay.paymentCount else send += perCycle * pay.paymentCount
        }
        return NetSpending("KRW", own, receive, send)
    }
}