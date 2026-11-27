package com.moadok.data.mail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** Google Play 결제 앱 구독: 앱 이름 추출·구독 판정 규칙 (실제 샘플은 PaymentMailSamplesTest) */
class GooglePlayMailTest {

    @Test
    fun 영수증_플랜_괄호_앱() {
        val text = "상품 가격\nMonthly Premium (Some Music App) ₩10,900/월\n자동 갱신되는 정기 결제"
        assertEquals("Some Music App", GooglePlayMail.appName("Google Play 주문 영수증(2026. 1. 1.)", text))
    }

    @Test
    fun 영수증_앱_괄호_플랜() {
        // 괄호 안이 플랜 설명이면 괄호 앞이 앱 이름
        val text = "상품 가격\nSome Music App (월간 구독) ₩10,900/월"
        assertEquals("Some Music App", GooglePlayMail.appName("Google Play 주문 영수증(2026. 1. 1.)", text))
    }

    @Test
    fun VAT_괄호는_상품_줄로_보지_않음() {
        val text = "합계: ₩28,800/연\n(VAT ₩2,618 포함)"
        assertNull(GooglePlayMail.appName("Google Play 주문 영수증(2026. 1. 1.)", text))
    }

    @Test
    fun 갱신_안내_제목에서_추출() {
        assertEquals("Alight Motion", GooglePlayMail.appName("\nAlight Motion 정기 결제가 2026년 6월 20일에 갱신됩니다", ""))
    }

    @Test
    fun 갱신_안내_본문에서_추출() {
        val text = "Google Play를 통해 신청하신 Some App(Annual Subscription) 정기 구독이 자동으로 갱신될 예정입니다"
        assertEquals("Some App", GooglePlayMail.appName("정기 구독 안내", text))
    }

    @Test
    fun 못_찾으면_null() {
        assertNull(GooglePlayMail.appName("Google Play 주문 영수증(2026. 1. 1.)", "감사합니다."))
    }

    @Test
    fun 일회성_앱_구매는_구독_아님() {
        val text = "Google Play\n감사합니다.\n주문 번호: GPA.0000\n상품 가격\n코인 100개 (Some Game) ₩1,200\n합계: ₩1,200"
        assertFalse(GooglePlayMail.isSubscription(text))
    }

    @Test
    fun 고정_서비스_이름이면_그_서비스로_매핑() {
        assertEquals(SupportedService.YOUTUBE_PREMIUM, SupportedService.fromName("youtube premium"))
        assertNull(SupportedService.fromName("Alight Motion"))
        assertNull("결제 경로는 구독 이름이 아님", SupportedService.fromName("Google Play"))
    }
}
