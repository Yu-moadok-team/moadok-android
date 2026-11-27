package com.moadok.data.mail

import java.math.BigDecimal
import java.time.LocalDate

enum class BillingCycle { MONTHLY, YEARLY }

data class ParsedPayment(
    val mailId: String,
    /** 메일 출처 (어떤 검색 규칙으로 찾았는지) */
    val service: SupportedService,
    val amount: BigDecimal?,
    val currency: String?,          // "KRW" / "USD"
    val paymentDate: LocalDate?,
    val cycle: BillingCycle?,
    /** 구독 이름. 고정 서비스는 displayName, Google Play는 본문에서 뽑은 앱 이름 (못 찾으면 빈 문자열) */
    val serviceName: String = service.displayName,
    /** 결제 수단 ("VISA 5678", "카드 5678", "KAKAO Pay"). Google Play 결제면 "Google Play · VISA 5678" */
    val paymentMethod: String? = null
) {
    /** 하나라도 추출 실패 → 화면에서 "확인 필요" 표시 후 직접 입력 */
    val needsCheck: Boolean
        get() = serviceName.isBlank() || amount == null || paymentDate == null || cycle == null
}
