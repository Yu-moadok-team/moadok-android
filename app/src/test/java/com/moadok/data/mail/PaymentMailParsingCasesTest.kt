package com.moadok.data.mail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/**
 * 결제 메일 파싱 테스트 케이스 (FN-06, 완료 조건: 샘플 기준 정확도 90% 이상)
 *
 * 아래 본문은 각 서비스 영수증 형식을 흉내 낸 예시예요.
 * PM이 실제 샘플 메일을 모으면 개인정보를 지우고 같은 형태로 케이스를 추가하거나 교체하세요.
 * 본문은 MailBodyReader가 돌려주는 "일반 텍스트" 기준이에요 (HTML 메일은 HtmlCompat 변환 후).
 */
class PaymentMailParsingCasesTest {

    private fun assertParsed(
        text: String,
        amount: String?,
        currency: String?,
        date: LocalDate?,
        cycle: BillingCycle?
    ) {
        val money = PaymentTextExtractor.money(text)
        assertEquals("금액", amount?.let { BigDecimal(it) }, money?.amount)
        assertEquals("통화", currency, money?.currency)
        assertEquals("결제일", date, PaymentTextExtractor.date(text))
        assertEquals("주기", cycle, PaymentTextExtractor.cycle(text))
    }

    // ------------------------------------------------------------------
    // 1. 서비스별 기본 형식
    // ------------------------------------------------------------------

    @Test
    fun netflix_한국어_영수증() = assertParsed(
        """
        넷플릭스 결제 영수증
        멤버십: 스탠다드
        결제 금액 ₩13,500
        결제일 2026. 10. 6.
        매월 자동으로 결제됩니다.
        """.trimIndent(),
        amount = "13500", currency = "KRW", date = LocalDate.of(2026, 10, 6), cycle = BillingCycle.MONTHLY
    )

    @Test
    fun claude_영어_영수증() = assertParsed(
        """
        Receipt from Anthropic, PBC
        Amount paid $20.00
        Date paid November 6, 2026
        Claude Pro - Monthly
        """.trimIndent(),
        amount = "20.00", currency = "USD", date = LocalDate.of(2026, 11, 6), cycle = BillingCycle.MONTHLY
    )

    @Test
    fun claude_연간_결제() = assertParsed(
        """
        Receipt from Anthropic, PBC
        Amount paid US$200.00
        Date paid Jan 3, 2026
        Claude Pro (Annual)
        """.trimIndent(),
        amount = "200.00", currency = "USD", date = LocalDate.of(2026, 1, 3), cycle = BillingCycle.YEARLY
    )

    @Test
    fun youtube_premium_한국어() = assertParsed(
        """
        YouTube Premium 멤버십 결제가 완료되었습니다.
        청구 금액 14,900원
        청구일 2026-09-15
        월간 멤버십
        """.trimIndent(),
        amount = "14900", currency = "KRW", date = LocalDate.of(2026, 9, 15), cycle = BillingCycle.MONTHLY
    )

    @Test
    fun disney_plus_연간() = assertParsed(
        """
        Disney+ 결제 확인
        합계 ₩99,000
        결제 날짜 2026년 3월 1일
        연간 구독
        """.trimIndent(),
        amount = "99000", currency = "KRW", date = LocalDate.of(2026, 3, 1), cycle = BillingCycle.YEARLY
    )

    @Test
    fun google_ai_pro_한국어() = assertParsed(
        """
        Google One 주문 확인
        Google AI Pro (2TB)
        총 금액 ₩29,000
        결제일: 2026년 8월 20일
        1개월마다 청구됩니다.
        """.trimIndent(),
        amount = "29000", currency = "KRW", date = LocalDate.of(2026, 8, 20), cycle = BillingCycle.MONTHLY
    )

    // ------------------------------------------------------------------
    // 2. 금액 엣지 케이스
    // ------------------------------------------------------------------

    @Test
    fun 금액_라벨이_있으면_앞에_나온_다른_금액보다_우선() {
        val text = "부가세 ₩1,227 포함\n소계 ₩12,273\n결제 금액 ₩13,500"
        assertEquals(BigDecimal("13500"), PaymentTextExtractor.money(text)?.amount)
    }

    @Test
    fun 금액_원_앞에_공백() {
        assertEquals(BigDecimal("17000"), PaymentTextExtractor.money("결제 금액 17,000 원")?.amount)
    }

    @Test
    fun 금액_KRW_접두() {
        val money = PaymentTextExtractor.money("Total KRW 17,000")
        assertEquals(BigDecimal("17000"), money?.amount)
        assertEquals("KRW", money?.currency)
    }

    @Test
    fun 금액_KRW_접미() {
        // "17,000 KRW"처럼 통화 코드가 뒤에 오는 형식
        val money = PaymentTextExtractor.money("Total 17,000 KRW")
        assertEquals(BigDecimal("17000"), money?.amount)
        assertEquals("KRW", money?.currency)
    }

    @Test
    fun 금액_달러_소수점_없음() {
        val money = PaymentTextExtractor.money("Amount paid $20")
        assertEquals(BigDecimal("20"), money?.amount)
        assertEquals("USD", money?.currency)
    }

    @Test
    fun 금액_HTML_nbsp_변환() {
        // HtmlCompat.fromHtml은 &nbsp;를  으로 바꿔요. HTML 메일에서 아주 흔한 형식
        val money = PaymentTextExtractor.money("결제 금액 ₩ 13,500")
        assertEquals(BigDecimal("13500"), money?.amount)
    }

    @Test
    fun 금액_HTML_nbsp_원() {
        assertEquals(BigDecimal("13500"), PaymentTextExtractor.money("결제 금액 13,500 원")?.amount)
    }

    @Test
    fun 금액_없으면_null() {
        assertNull(PaymentTextExtractor.money("멤버십이 갱신되었습니다. 감사합니다."))
    }

    // ------------------------------------------------------------------
    // 3. 날짜 엣지 케이스
    // ------------------------------------------------------------------

    @Test
    fun 날짜_다음_결제일보다_이번_결제일을_사용() {
        // 영수증에 "다음 결제일"이 먼저 나오면 이번 결제일 대신 다음 결제일이 잡혀요.
        // 그러면 다음 결제일 계산이 한 주기 밀려요.
        val text = "다음 결제일 2026년 11월 6일\n결제일 2026년 10월 6일\n결제 금액 ₩13,500"
        assertEquals(LocalDate.of(2026, 10, 6), PaymentTextExtractor.date(text))
    }

    @Test
    fun 날짜_점_구분_공백_없음() {
        assertEquals(LocalDate.of(2026, 10, 6), PaymentTextExtractor.date("결제일 2026.10.06"))
    }

    @Test
    fun 날짜_영어_약어_마침표() {
        assertEquals(LocalDate.of(2026, 9, 1), PaymentTextExtractor.date("Date paid Sep. 1, 2026"))
    }

    @Test
    fun 날짜_영국식_일_월_연() {
        assertEquals(LocalDate.of(2026, 11, 6), PaymentTextExtractor.date("Date paid 6 November 2026"))
    }

    @Test
    fun 날짜_존재하지_않는_날짜는_null() {
        assertNull(PaymentTextExtractor.date("결제일 2026년 2월 30일"))
    }

    @Test
    fun 날짜_없으면_null() {
        assertNull(PaymentTextExtractor.date("결제가 완료되었습니다."))
    }

    // ------------------------------------------------------------------
    // 4. 주기 엣지 케이스
    // ------------------------------------------------------------------

    @Test
    fun 주기_월간_요금제_메일에_연간_광고_문구() {
        // 월간 영수증 하단에 "연간 요금제로 바꾸면 할인" 같은 광고가 붙는 경우
        val text = "Claude Pro - Monthly\nAmount paid $20.00\nSave 17% when you switch to annual billing."
        assertEquals(BillingCycle.MONTHLY, PaymentTextExtractor.cycle(text))
    }

    @Test
    fun 주기_슬래시_표기() {
        assertEquals(BillingCycle.MONTHLY, PaymentTextExtractor.cycle("$20.00 / month"))
        assertEquals(BillingCycle.YEARLY, PaymentTextExtractor.cycle("$200.00 / year"))
    }

    @Test
    fun 주기_1순위_이용기간_길이() {
        // 기간 길이가 키워드보다 우선: 하단 "연간이용권" 안내문이 있어도 한 달 기간이면 월간
        val text = "이용 기간 2026.05.30 ~ 2026.06.29\n연간이용권 최초 구독 시 할인"
        assertEquals(BillingCycle.MONTHLY, PaymentTextExtractor.cycle(text))
        assertEquals(BillingCycle.YEARLY, PaymentTextExtractor.cycle("Jan 3, 2026 – Jan 3, 2027 Claude Pro"))
        assertEquals(BillingCycle.MONTHLY, PaymentTextExtractor.cycle("Dec 20–Jan 20, 2027"))   // 해 넘김
    }

    @Test
    fun 주기_2순위_가격_단위() {
        assertEquals(BillingCycle.YEARLY, PaymentTextExtractor.cycle("합계: ₩28,800/연"))
        assertEquals(BillingCycle.YEARLY, PaymentTextExtractor.cycle("결제 예정 금액 ₩28,800/년"))
        assertEquals(BillingCycle.MONTHLY, PaymentTextExtractor.cycle("₩10,900/월"))
    }

    @Test
    fun 주기_3순위_먼저_나온_키워드() {
        assertEquals(BillingCycle.YEARLY, PaymentTextExtractor.cycle("Annual plan\n매월 소식을 보내드려요"))
    }

    @Test
    fun 날짜_이용기간_시작일() {
        // 라벨 없는 표 형식: 첫 날짜(다음 결제일)가 아니라 이용 기간 시작일
        val text = "결제 예정일 결제 금액 이용 기간 2025.11.17 17,000 2025.10.17~2025.11.17"
        assertEquals(LocalDate.of(2025, 10, 17), PaymentTextExtractor.date(text))
    }

    @Test
    fun 금액_표_형식_통화_없음() {
        val money = PaymentTextExtractor.money("결제 예정일 결제 금액 CJ ONE 예상 적립 포인트 이용 기간 결제 방법 26.05.30 5,500 0")
        assertEquals(BigDecimal("5500"), money?.amount)
        assertEquals("KRW", money?.currency)
    }

    @Test
    fun 주기_없으면_null() {
        assertNull(PaymentTextExtractor.cycle("결제 금액 ₩13,500"))
    }

    // ------------------------------------------------------------------
    // 5. 검색 쿼리 (FN-05)
    // ------------------------------------------------------------------

    @Test
    fun 검색_쿼리_형식() {
        val q = SupportedService.NETFLIX.buildQuery("2025/11/28")
        assertEquals("""from:(netflix.com) subject:("결제" OR "영수증" OR "receipt" OR "payment") after:2025/11/28""", q)
    }

    @Test
    fun 모든_서비스에_발신자와_키워드가_있음() {
        SupportedService.entries.forEach {
            assertTrue("${it.name} 발신자", it.senders.isNotEmpty())
            assertTrue("${it.name} 키워드", it.subjectKeywords.isNotEmpty())
        }
    }
}
