package com.moadok.domain.party

import com.moadok.data.model.PaymentCycle
import java.time.LocalDate

/** FN-18 결제 주기 판단: 주기가 새로 시작되면 납부 상태를 초기화 */
object PaymentPeriod {

    /**
     * 오늘이 속한 결제 주기의 시작일 (= 가장 최근 결제일).
     * 다음 결제일이 이미 지났다면 주기만큼 앞으로 넘긴 뒤 한 주기 되돌려서 계산
     */
    fun currentCycleStart(nextPayment: LocalDate, cycle: PaymentCycle, today: LocalDate): LocalDate {
        var next = nextPayment
        while (!next.isAfter(today)) next = forward(next, cycle)
        return backward(next, cycle)
    }

    /** 기록된 주기 시작일보다 현재 주기가 더 늦으면 초기화 대상 */
    fun needsReset(marker: LocalDate?, currentStart: LocalDate): Boolean =
        marker == null || currentStart.isAfter(marker)

    private fun forward(d: LocalDate, c: PaymentCycle): LocalDate = when (c) {
        PaymentCycle.WEEKLY -> d.plusWeeks(1)
        PaymentCycle.MONTHLY -> d.plusMonths(1)
        PaymentCycle.YEARLY -> d.plusYears(1)
    }

    private fun backward(d: LocalDate, c: PaymentCycle): LocalDate = when (c) {
        PaymentCycle.WEEKLY -> d.minusWeeks(1)
        PaymentCycle.MONTHLY -> d.minusMonths(1)
        PaymentCycle.YEARLY -> d.minusYears(1)
    }
}