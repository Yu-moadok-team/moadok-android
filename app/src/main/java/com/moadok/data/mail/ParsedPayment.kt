package com.moadok.data.mail

import java.math.BigDecimal
import java.time.LocalDate

enum class BillingCycle { MONTHLY, YEARLY }

data class ParsedPayment(
    val mailId: String,
    val service: SupportedService,
    val amount: BigDecimal?,
    val currency: String?,          // "KRW" / "USD"
    val paymentDate: LocalDate?,
    val cycle: BillingCycle?
) {
    /** 하나라도 추출 실패 → 화면에서 "확인 필요" 표시 후 직접 입력 */
    val needsCheck: Boolean
        get() = amount == null || paymentDate == null || cycle == null
}