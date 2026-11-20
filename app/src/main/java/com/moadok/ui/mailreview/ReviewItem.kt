package com.moadok.ui.mailreview

import com.moadok.data.mail.BillingCycle
import com.moadok.data.mail.SupportedService
import java.math.BigDecimal
import java.time.LocalDate

data class ReviewItem(
    val service: SupportedService,
    val serviceName: String,
    val amountText: String,
    val currency: String,
    val nextPaymentDate: LocalDate?,
    val cycle: BillingCycle?,
    val alreadyRegistered: Boolean,
    val selected: Boolean
) {
    val key: String get() = service.name

    val amount: BigDecimal? get() = amountText.replace(",", "").toBigDecimalOrNull()

    /** 필수값이 모두 유효한가 (다음 결제일은 오늘 이후만, FN-08 규칙과 동일) */
    val isComplete: Boolean
        get() = serviceName.isNotBlank() &&
                (amount ?: BigDecimal.ZERO) > BigDecimal.ZERO &&
                nextPaymentDate != null && !nextPaymentDate.isBefore(LocalDate.now()) &&
                cycle != null

    /** "확인 필요" 표시 대상 */
    val needsCheck: Boolean get() = !isComplete

    val selectable: Boolean get() = isComplete && !alreadyRegistered
}

/** 저장 API로 넘길 값 */
data class ImportedSubscription(
    val name: String,
    val amount: BigDecimal,
    val currency: String,
    val cycle: BillingCycle,
    val nextPaymentDate: LocalDate,
    val service: SupportedService
)