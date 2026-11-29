package com.moadok.data.mail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PaymentMethodExtractorTest {

    private fun sample(file: String): String =
        javaClass.classLoader!!.getResource("mail-samples/$file")!!.readText(Charsets.UTF_8)
            .replace("\r\n", "\n")   // Windows 체크아웃에서 CRLF로 바뀌어도 헤더/본문 구분 유지
            .split("\n\n", limit = 2)[1]

    private fun extract(text: String) = PaymentMethodExtractor.extract(text)

    // ---- 실제 샘플 ----

    @Test fun `Google Play 영수증 - VISA 끝자리`() {
        assertEquals("VISA 5678", extract(sample("alightmotion__GooglePlay_영수증_2023-06-21.txt")))
        assertEquals("VISA 5678", extract(sample("alightmotion__GooglePlay_영수증_2025-06-21.txt")))
    }

    @Test fun `Claude Stripe 영수증 - 브랜드 없는 끝자리`() {
        assertEquals("카드 5678", extract(sample("claude__sample-claude-01.txt")))
    }

    @Test fun `TVING 표 - 간편결제와 신용카드`() {
        assertEquals("KAKAO Pay", extract(sample("tving__TVING_결제완료_2026-05-30.txt")))
        assertEquals("신용카드", extract(sample("tving__TVING_결제완료_2025-10-17.txt")))
    }

    @Test fun `결제 수단 정보 없는 안내 메일은 null`() {
        assertNull(extract(sample("claude__sample-claude-sub-01.txt")))
        assertNull(extract(sample("alightmotion__AlightMotion_갱신예정_2026-06-20.txt")))
    }

    // ---- 형식 케이스 ----

    @Test fun `다양한 카드 표기`() {
        assertEquals("Mastercard 1234", extract("Payment method: Mastercard •••• 1234"))
        assertEquals("VISA 4321", extract("Charged to Visa ending in 4321"))
        assertEquals("신한카드 9876", extract("결제수단 신한카드(9876)"))
        assertEquals("국민카드 1111", extract("결제 수단 : 국민카드 **** **** **** 1111"))
        assertEquals("카드 2468", extract("결제 수단: ****2468"))
        assertEquals("Mastercard 5678", extract("Mastercard\nPayment method - 5678"))
    }

    @Test fun `금액 숫자를 끝자리로 오인하지 않음`() {
        assertNull(extract("결제 금액 17,000원 감사합니다"))
    }

    @Test fun `Play 결제 수단 표기와 해지 연결`() {
        assertEquals("Google Play · VISA 5678", GooglePlayMail.paymentMethod("VISA 5678"))
        assertEquals("Google Play", GooglePlayMail.paymentMethod(null))
    }
}
