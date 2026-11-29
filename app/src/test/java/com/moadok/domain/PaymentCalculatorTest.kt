package com.moadok.domain

import com.moadok.data.model.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class PaymentCalculatorTest {
    private val month = YearMonth.of(2026, 11)
    private fun sub(
        id: String = "test", amount: Long = 1000, cycle: PaymentCycle = PaymentCycle.MONTHLY,
        next: String = "2026-11-10", category: SubscriptionCategory = SubscriptionCategory.VIDEO
    ) = Subscription(id = id, serviceName = "테스트 구독", amount = amount, cycle = cycle,
        nextPaymentDate = LocalDate.parse(next), category = category)

    @Test fun emptySummaryHasZeroAndNoChange() {
        val summary = PaymentCalculator.summary(emptyList(), month, "KRW")
        assertEquals(0L, summary.total)
        assertNull(summary.changePercent)
    }

    @Test fun monthlyIsFullAmount() {
        assertEquals(1000L, PaymentCalculator.summary(listOf(sub()), month, "KRW").total)
    }

    @Test fun weeklyCountsEveryOccurrenceNotOneSubscriptionAmount() {
        val summary = PaymentCalculator.summary(listOf(sub(cycle = PaymentCycle.WEEKLY, next = "2026-11-01")), month, "KRW")
        assertEquals(5000L, summary.total)
        assertEquals(1, summary.subscriptionCount)
    }

    @Test fun annualIsNotDividedByTwelve() {
        val annual = sub(amount = 120000, cycle = PaymentCycle.YEARLY)
        assertEquals(120000L, PaymentCalculator.summary(listOf(annual), month, "KRW").total)
        assertEquals(0L, PaymentCalculator.summary(listOf(annual), month.plusMonths(1), "KRW").total)
    }

    @Test fun canceledSubscriptionHasNoFutureSchedule() {
        val canceled = sub().copy(status = SubscriptionStatus.CANCELED)
        assertEquals(0L, PaymentCalculator.summary(listOf(canceled), month, "KRW").total)
        assertNull(PaymentCalculator.nextOccurrence(canceled, month.atDay(1)))
    }

    @Test fun canceledSubscriptionKeepsActualHistoricalExpense() {
        val canceled = sub().copy(status = SubscriptionStatus.CANCELED,
            recentPayments = listOf(PaymentHistory(month.atDay(2), 1500)))
        val summary = PaymentCalculator.summary(listOf(canceled), month, "KRW")
        assertEquals(1500L, summary.total)
        assertEquals(0L, summary.categories.sumOf { it.amount })
        assertEquals(0, summary.categories.sumOf { it.count })
    }

    @Test fun actualHistoryOverridesScheduleWithoutDoubleCounting() {
        val subscription = sub().copy(recentPayments = listOf(PaymentHistory(month.atDay(10), 800)))
        val payments = PaymentCalculator.occurrences(subscription, month.atDay(1), month.atEndOfMonth())
        assertEquals(1, payments.size)
        assertTrue(payments.single().completed)
        assertEquals(800L, payments.single().amount)
    }

    @Test fun duplicateHistoryDateIsCountedOnce() {
        val payment = PaymentHistory(month.atDay(10), 800)
        assertEquals(800L, PaymentCalculator.summary(listOf(sub().copy(recentPayments = listOf(payment, payment))), month, "KRW").total)
    }

    @Test fun noInventedHistoryBeforeNextPaymentDate() {
        assertEquals(0L, PaymentCalculator.summary(listOf(sub()), month.minusMonths(1), "KRW").total)
    }

    @Test fun previousActualHistoryEnablesPercentage() {
        val subscription = sub(amount = 1500).copy(recentPayments = listOf(PaymentHistory(LocalDate.of(2026, 10, 10), 1000)))
        assertEquals(50.0, PaymentCalculator.summary(listOf(subscription), month, "KRW").changePercent!!, 0.001)
    }

    @Test fun zeroPreviousExpenseDoesNotDivideByZero() {
        val subscription = sub().copy(recentPayments = listOf(PaymentHistory(LocalDate.of(2026, 10, 10), 0)))
        assertNull(PaymentCalculator.summary(listOf(subscription), month, "KRW").changePercent)
    }

    @Test fun distinctCurrenciesAreNotAddedTogether() {
        val usd = sub(id = "usd", amount = 20).copy(currencyCode = "USD")
        val list = listOf(sub(), usd)
        assertEquals(1000L, PaymentCalculator.summary(list, month, "KRW").total)
        assertEquals(20L, PaymentCalculator.summary(list, month, "USD").total)
    }

    @Test fun partySubscriptionIsIncludedInGrossExpense() {
        assertEquals(1000L, PaymentCalculator.summary(listOf(sub().copy(isPartyLinked = true)), month, "KRW").total)
    }

    @Test fun categoryCountAndAmountUseDifferentWeights() {
        val list = listOf(sub(), sub(id = "second", amount = 3000, category = SubscriptionCategory.AI),
            sub(id = "annual", amount = 12000, cycle = PaymentCycle.YEARLY, next = "2026-12-01"))
        val summary = PaymentCalculator.summary(list, month, "KRW")
        val video = summary.categories.single { it.category == SubscriptionCategory.VIDEO }
        assertEquals(2L, video.value(CategoryMetric.COUNT))
        assertEquals(1000L, video.value(CategoryMetric.AMOUNT))
    }

    @Test fun monthEndDoesNotDriftAfterFebruary() {
        val subscription = sub(next = "2027-01-31")
        val dates = PaymentCalculator.occurrences(subscription, LocalDate.of(2027, 1, 1), LocalDate.of(2027, 3, 31)).map { it.date }
        assertEquals(listOf(LocalDate.of(2027, 1, 31), LocalDate.of(2027, 2, 28), LocalDate.of(2027, 3, 31)), dates)
    }

    @Test fun leapYearAnnualScheduleReturnsToLeapDay() {
        val subscription = sub(cycle = PaymentCycle.YEARLY, next = "2024-02-29")
        val dates = PaymentCalculator.occurrences(subscription, LocalDate.of(2025, 1, 1), LocalDate.of(2028, 12, 31)).map { it.date }
        assertEquals(LocalDate.of(2025, 2, 28), dates.first())
        assertEquals(LocalDate.of(2028, 2, 29), dates.last())
    }

    @Test fun startDateExcludesEarlierScheduledDates() {
        val subscription = sub().copy(startDate = LocalDate.of(2026, 12, 1))
        assertEquals(0L, PaymentCalculator.summary(listOf(subscription), month, "KRW").total)
    }

    @Test fun overdueAnchorStillFindsNextFuturePayment() {
        val result = PaymentCalculator.nextOccurrence(sub(next = "2026-09-10"), LocalDate.of(2026, 11, 11))
        assertEquals(LocalDate.of(2026, 12, 10), result!!.date)
    }

    @Test fun completedTodayIsNotShownAsUpcoming() {
        val today = month.atDay(10)
        val subscription = sub().copy(recentPayments = listOf(PaymentHistory(today, 1000)))
        assertEquals(LocalDate.of(2026, 12, 10), PaymentCalculator.nextOccurrence(subscription, today)!!.date)
    }

    @Test fun weeklyCalendarHasSevenDaysAndSundayFirst() {
        val days = PaymentCalculator.calendarDays(LocalDate.of(2026, 11, 11), false)
        assertEquals(7, days.size)
        assertEquals(LocalDate.of(2026, 11, 8), days.first())
        assertEquals(LocalDate.of(2026, 11, 14), days.last())
    }

    @Test fun monthlyCalendarIncludesAllDaysAndFullWeeks() {
        val days = PaymentCalculator.calendarDays(LocalDate.of(2026, 8, 15), true)
        assertEquals(42, days.size)
        assertTrue(LocalDate.of(2026, 8, 1) in days)
        assertTrue(LocalDate.of(2026, 8, 31) in days)
        assertEquals(7, days.last().dayOfWeek.value % 7 + 1)
    }

    @Test fun threeServicesOnSameDateRemainThreeDistinctPayments() {
        val payments = PaymentCalculator.occurrences(listOf(sub(id = "a"), sub(id = "b"), sub(id = "c")), month.atDay(10), month.atDay(10))
        assertEquals(3, payments.size)
    }

    @Test fun totalsAreLongNotInt() {
        assertEquals(6000000000L, PaymentCalculator.summary(listOf(sub(amount = 3000000000L), sub(id = "b", amount = 3000000000L)), month, "KRW").total)
    }

    // ---- 홈 구독 상태: 현재 구독 중 / 이번 달 결제됨 / 결제 예정 ----

    private val today = LocalDate.of(2026, 11, 20)

    @Test fun statusCountsSplitActiveIntoPaidAndUpcoming() {
        val subs = listOf(
            sub(id = "paid-earlier", next = "2026-11-05"),                         // 이번 달 5일 결제일 지남 → 결제됨
            sub(id = "due-later", next = "2026-11-25"),                            // 25일 예정 → 결제 예정
            sub(id = "yearly-other-month", cycle = PaymentCycle.YEARLY, next = "2027-03-01"), // 이번 달 결제 없음 → 결제 예정
            sub(id = "yearly-this-month", cycle = PaymentCycle.YEARLY, next = "2026-11-02"),  // 연간이지만 이번 달 결제 → 결제됨
            sub(id = "canceled", next = "2026-11-03").copy(status = SubscriptionStatus.CANCELED) // 해지 → 어디에도 안 셈
        )
        val c = PaymentCalculator.statusCounts(subs, today)
        assertEquals(4, c.active)
        assertEquals(2, c.paidThisMonth)
        assertEquals(2, c.upcoming)
    }

    @Test fun recordedPaymentCountsAsPaidEvenAfterServerAdvancedNextDate() {
        // 서버 스케줄러가 11/10 결제를 기록하고 다음 결제일을 12/10으로 넘긴 상태
        val s = sub(next = "2026-12-10").copy(recentPayments = listOf(PaymentHistory(LocalDate.of(2026, 11, 10), 1000)))
        assertEquals(1, PaymentCalculator.statusCounts(listOf(s), today).paidThisMonth)
    }

    @Test fun dueTodayWithoutRecordIsStillUpcoming() {
        val c = PaymentCalculator.statusCounts(listOf(sub(next = "2026-11-20")), today)
        assertEquals(0, c.paidThisMonth)
        assertEquals(1, c.upcoming)
    }

    @Test fun weeklyPaidOnceThisMonthCountsOnce() {
        // 11/6, 11/13 결제 지남, 11/20·27 남음 → 구독 1개는 "결제됨" 1개로만 셈
        val c = PaymentCalculator.statusCounts(listOf(sub(cycle = PaymentCycle.WEEKLY, next = "2026-11-06")), today)
        assertEquals(1, c.active)
        assertEquals(1, c.paidThisMonth)
        assertEquals(0, c.upcoming)
    }

    @Test fun noSubscriptionsIsAllZero() {
        val c = PaymentCalculator.statusCounts(emptyList(), today)
        assertEquals(0, c.active); assertEquals(0, c.paidThisMonth); assertEquals(0, c.upcoming)
    }
}
