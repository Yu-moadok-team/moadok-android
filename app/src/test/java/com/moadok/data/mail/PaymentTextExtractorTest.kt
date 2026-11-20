package com.moadok.data.mail

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class PaymentTextExtractorTest {

    @Test
    fun 한국어_영수증() {
        val text = "결제 금액 17,000원\n결제일 2026년 10월 6일\n매월 자동 결제"
        assertEquals(BigDecimal("17000"), PaymentTextExtractor.money(text)?.amount)
        assertEquals("KRW", PaymentTextExtractor.money(text)?.currency)
        assertEquals(LocalDate.of(2026, 10, 6), PaymentTextExtractor.date(text))
        assertEquals(BillingCycle.MONTHLY, PaymentTextExtractor.cycle(text))
    }

    @Test
    fun 영어_영수증() {
        val text = "Receipt\nAmount paid $20.00\nDate paid Oct 6, 2026\nMonthly plan"
        assertEquals(BigDecimal("20.00"), PaymentTextExtractor.money(text)?.amount)
        assertEquals("USD", PaymentTextExtractor.money(text)?.currency)
        assertEquals(LocalDate.of(2026, 10, 6), PaymentTextExtractor.date(text))
        assertEquals(BillingCycle.MONTHLY, PaymentTextExtractor.cycle(text))
    }

    @Test
    fun 추출_실패는_null() {
        assertEquals(null, PaymentTextExtractor.money("안녕하세요"))
    }
}