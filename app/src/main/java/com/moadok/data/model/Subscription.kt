package com.moadok.data.model

import java.time.LocalDate

enum class PaymentCycle(val label: String) {
    WEEKLY("주간"), MONTHLY("월간"), YEARLY("연간")
}

enum class SubscriptionCategory(val label: String) {
    VIDEO("영상"), MUSIC("음악"), AI("AI"), GAME("게임"),
    WORK("업무"), NEWS("뉴스"), ETC("기타")
}

enum class SubscriptionStatus { ACTIVE, CANCELED }

data class PaymentHistory(
    val date: LocalDate,
    val amount: Long
)

data class Subscription(
    val id: String,
    val serviceName: String,
    val iconUrl: String? = null,          // FN-23(5주차)에서 채워질 예정. 2주차 빌드는 이니셜 아이콘으로 대체
    val currencyCode: String = "KRW",
    val amount: Long,
    val cycle: PaymentCycle = PaymentCycle.MONTHLY,
    val nextPaymentDate: LocalDate,
    val paymentMethod: String? = null,
    val startDate: LocalDate? = null,
    val category: SubscriptionCategory = SubscriptionCategory.ETC,
    val memo: String? = null,
    val status: SubscriptionStatus = SubscriptionStatus.ACTIVE,
    val canceledDate: LocalDate? = null,
    val isPartyLinked: Boolean = false,    // FN-16(5주차) 연동 전이므로 항상 false
    val recentPayments: List<PaymentHistory> = emptyList(),
    /** 무료 체험 종료일(= 첫 결제일). 체험이 아니면 null */
    val trialEndDate: LocalDate? = null
) {
    /** 아직 첫 결제 전이면 체험 중 (결제일이 다음 주기로 넘어가면 자동으로 끝남) */
    val isInTrial: Boolean
        get() = trialEndDate != null && status == SubscriptionStatus.ACTIVE && !nextPaymentDate.isAfter(trialEndDate)
}
