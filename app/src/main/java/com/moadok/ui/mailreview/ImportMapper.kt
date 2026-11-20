package com.moadok.ui.mailreview

import com.moadok.data.mail.BillingCycle
import com.moadok.data.mail.SupportedService
import com.moadok.data.model.PaymentCycle
import com.moadok.data.model.SubscriptionCategory
import com.moadok.data.repository.SubscriptionInput
import com.moadok.data.repository.SubscriptionRepository
import com.moadok.data.repository.SubscriptionResult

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
    paymentMethod = null,
    startDate = null,
    category = when (service) {
        SupportedService.NETFLIX,
        SupportedService.DISNEY_PLUS,
        SupportedService.YOUTUBE_PREMIUM -> SubscriptionCategory.VIDEO
        SupportedService.CLAUDE,
        SupportedService.GOOGLE_AI -> SubscriptionCategory.AI
    },
    memo = null
)

/** 이미 등록된 구독 이름(소문자). "이미 등록됨" 판정에 사용 */
fun SubscriptionRepository.registeredNames(): Set<String> =
    subscriptions.value.map { it.serviceName.lowercase() }.toSet()

/** 선택 항목 저장. 지금은 add() 반복, BE 일괄 API 완성 후 교체 */
suspend fun SubscriptionRepository.addImported(list: List<ImportedSubscription>): Result<Unit> {
    val results = list.map { add(it.toInput()) }
    // TODO(FN-13): 저장된 각 구독마다 알림 예약
    return if (results.any { it is SubscriptionResult.Failure })
        Result.failure(IllegalStateException("일부 구독 저장 실패"))
    else Result.success(Unit)
}