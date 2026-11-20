package com.moadok.domain.party

import com.moadok.data.model.PaymentCycle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PaymentPeriodTest {
    private val today = LocalDate.of(2026, 11, 21)

    @Test fun 월간_다음결제일이_미래면_한달_전이_주기_시작() {
        // 다음 결제일 12/5 → 직전 결제일 11/5
        assertEquals(
            LocalDate.of(2026, 11, 5),
            PaymentPeriod.currentCycleStart(LocalDate.of(2026, 12, 5), PaymentCycle.MONTHLY, today)
        )
    }

    @Test fun 다음결제일이_이미_지났으면_주기를_넘겨서_계산() {
        // 저장된 다음 결제일 11/5(지남) → 12/5로 넘긴 뒤 한 주기 되돌려 11/5
        assertEquals(
            LocalDate.of(2026, 11, 5),
            PaymentPeriod.currentCycleStart(LocalDate.of(2026, 11, 5), PaymentCycle.MONTHLY, today)
        )
    }

    @Test fun 주간과_연간() {
        assertEquals(
            LocalDate.of(2026, 11, 20),
            PaymentPeriod.currentCycleStart(LocalDate.of(2026, 11, 27), PaymentCycle.WEEKLY, today)
        )
        assertEquals(
            LocalDate.of(2026, 3, 1),
            PaymentPeriod.currentCycleStart(LocalDate.of(2027, 3, 1), PaymentCycle.YEARLY, today)
        )
    }

    @Test fun 새_주기가_시작되면_초기화_대상() {
        val marker = LocalDate.of(2026, 10, 5)
        assertTrue(PaymentPeriod.needsReset(marker, LocalDate.of(2026, 11, 5)))   // 주기 바뀜
        assertFalse(PaymentPeriod.needsReset(marker, marker))                      // 같은 주기
        assertTrue(PaymentPeriod.needsReset(null, marker))                         // 기록 없음
    }
}