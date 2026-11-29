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

    // ---- 원화 환산 순수 지출 (서버 통계 기준, 홈 총 지출과 같은 숫자) ----

    private fun pay(count: Int, amount: Long, krw: Long) = NetSpendingCalculator.MonthlyPayment(count, amount, krw)

    @Test fun 원화_파티가_없으면_총지출과_같음() {
        // FN-19 명세: 파티 없음 → 총 지출과 동일
        val monthly = mapOf("netflix" to pay(1, 17000, 17000), "claude" to pay(1, 20, 26698))
        val r = NetSpendingCalculator.calculateKrw(monthly, emptyList())
        assertEquals("KRW", r.currencyCode)
        assertEquals(43698L, r.net)
    }

    @Test fun 원화_샘플_손계산과_일치() {
        val monthly = mapOf(
            "netflix" to pay(1, 17000, 17000),
            "claude" to pay(1, 30000, 30000),
            "youtube" to pay(1, 14900, 14900)
        )
        val parties = listOf(
            party("p1", "netflix", 17000, PartyRole.HOST, 4),
            party("p2", "youtube", 14900, PartyRole.MEMBER, 2)
        )
        // 원화만 있으면 기존 기기 계산과 같은 결과여야 함
        val r = NetSpendingCalculator.calculateKrw(monthly, parties)
        assertEquals(47000L, r.ownTotal)
        assertEquals(12750L, r.receive)
        assertEquals(7450L, r.send)
        assertEquals(41700L, r.net)
    }

    @Test fun 달러_파티는_총요금을_원화로_바꾼_뒤_원단위로_나눔() {
        // Claude $20 = 26,698원(결제일 환율 1,334.9). 3명 호스트: 26,698 ÷ 3 = 8,899.33 → 8,899원 × 2명
        val monthly = mapOf("claude" to pay(1, 20, 26698))
        val parties = listOf(party("p", "claude", 20, PartyRole.HOST, 3, cur = "USD"))
        val r = NetSpendingCalculator.calculateKrw(monthly, parties)
        assertEquals(17798L, r.receive)
        assertEquals(26698L - 17798L, r.net)
    }

    @Test fun 주간_구독은_이번달_결제_횟수만큼_정산() {
        // 주간 4회 × 10,000원, 2명 호스트 → 회당 5,000원 × 4
        val monthly = mapOf("weekly" to pay(4, 40000, 40000))
        val parties = listOf(party("p", "weekly", 10000, PartyRole.HOST, 2))
        assertEquals(20000L, NetSpendingCalculator.calculateKrw(monthly, parties).receive)
    }

    @Test fun 이번달_결제가_없는_구독의_파티는_정산하지_않음() {
        // 연간 구독은 결제한 달에만 반영(D-05) → 다른 달에는 받을 금액도 없음
        val parties = listOf(party("p", "yearly", 120000, PartyRole.HOST, 4))
        val r = NetSpendingCalculator.calculateKrw(mapOf("netflix" to pay(1, 17000, 17000)), parties)
        assertEquals(0L, r.receive)
        assertEquals(17000L, r.net)
    }
}