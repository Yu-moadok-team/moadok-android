package com.moadok.ui.mailreview

import com.moadok.data.mail.BillingCycle
import com.moadok.data.mail.SupportedService
import com.moadok.data.model.PaymentCycle
import com.moadok.data.model.SubscriptionCategory
import com.moadok.data.repository.SubscriptionInput
import com.moadok.data.repository.SubscriptionRepository

/** 파싱 결과 → 기존 저장 입력값. enum/필드 이름은 실제 파일에 맞게 수정하세요 */
fun ImportedSubscription.toInput() = SubscriptionInput(
    serviceName = name,
    currencyCode = currency,
    amount = amount.toLong(),
    cycle = when (cycle) {
        BillingCycle.MONTHLY -> PaymentCycle.MONTHLY
        BillingCycle.YEARLY -> PaymentCycle.YEARLY
    },
    nextPaymentDate = nextPaymentDate,
    // "Google Play"면 해지 버튼이 Play 구독 관리 화면으로 연결됨 (CancellationPolicy.isGooglePlay)
    paymentMethod = paymentMethod?.take(30),   // 서버 컬럼 30자
    startDate = null,
    category = when (service) {
        SupportedService.NETFLIX,
        SupportedService.DISNEY_PLUS,
        SupportedService.YOUTUBE_PREMIUM,
        SupportedService.TVING -> SubscriptionCategory.VIDEO
        SupportedService.CLAUDE,
        SupportedService.GOOGLE_AI -> SubscriptionCategory.AI
        // Play로 결제한 앱은 종류를 알 수 없어서 기타. 등록 후 사용자가 바꿀 수 있음
        SupportedService.GOOGLE_PLAY -> SubscriptionCategory.ETC
    },
    memo = null,
    pastPayments = pastPayments.take(24)       // 서버 최대 24건 (12개월 메일 기준 충분)
)

/** 이미 등록된 구독 이름(소문자). "이미 등록됨" 판정에 사용 */
fun SubscriptionRepository.registeredNames(): Set<String> =
    subscriptions.value.map { it.serviceName.lowercase() }.toSet()

/** 선택 항목 일괄 저장 (FN-07). Remote 면 서버 /batch 한 번, 알림 예약은 NotifyingSubscriptionRepository 가 처리 */
suspend fun SubscriptionRepository.addImported(list: List<ImportedSubscription>): Result<Unit> =
    addAll(list.map { it.toInput() }).map { }