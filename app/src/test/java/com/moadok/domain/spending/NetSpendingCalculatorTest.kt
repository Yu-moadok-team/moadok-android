package com.moadok.domain.spending

import com.moadok.data.model.Party
import com.moadok.data.model.PartyRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NetSpendingCalculatorTest {

    private fun party(id: String, subId: String, total: Long, role: PartyRole, headcount: Int, cur: String = "KRW") =
        Party(
            id = id, subscriptionId = subId, serviceName = subId, currencyCode = cur,
            totalAmount = total, role = role, headcount = headcount,
            names = List(if (role == PartyRole.HOST) headcount - 1 else 1) { "n$it" }
        )

    private val entries = listOf(
        SpendingEntry("netflix", 17000, "KRW"),
        SpendingEntry("claude", 30000, "KRW"),
        SpendingEntry("youtube", 14900, "KRW")
    )

    @Test fun 샘플_데이터_손계산과_일치() {
        val parties = listOf(
            party("p1", "netflix", 17000, PartyRole.HOST, 4),
            party("p2", "youtube", 14900, PartyRole.MEMBER, 2)
        )
        val r = NetSpendingCalculator.calculate(entries, parties).single()
        assertEquals(47000L, r.ownTotal)   // 멤버 파티 구독(유튜브) 제외
        assertEquals(12750L, r.receive)
        assertEquals(7450L, r.send)
        assertEquals(41700L, r.net)
    }

    @Test fun 파티가_없으면_구독_합계_그대로() {
        val r = NetSpendingCalculator.calculate(entries, emptyList()).single()
        assertEquals(61900L, r.net)
    }

    @Test fun 구독이_삭제된_파티는_무시() {
        val parties = listOf(party("p1", "deleted", 17000, PartyRole.HOST, 4))
        val r = NetSpendingCalculator.calculate(entries, parties).single()
        assertEquals(61900L, r.net)
    }

    @Test fun 통화가_다르면_따로_계산() {
        val mixed = entries + SpendingEntry("gpt", 20, "USD")
        val result = NetSpendingCalculator.calculate(mixed, emptyList())
        assertEquals(2, result.size)
        assertTrue(result.any { it.currencyCode == "USD" && it.net == 20L })
    }
}