package com.moadok.domain

import com.moadok.data.model.PaymentCycle
import com.moadok.data.model.Subscription
import com.moadok.data.model.SubscriptionCategory
import com.moadok.data.model.SubscriptionStatus
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

data class PaymentOccurrence(val subscription: Subscription, val date: LocalDate, val amount: Long, val completed: Boolean)
enum class CategoryMetric { AMOUNT, COUNT }
data class CategoryShare(val category: SubscriptionCategory, val amount: Long, val count: Int) {
    fun value(metric: CategoryMetric): Long = if (metric == CategoryMetric.AMOUNT) amount else count.toLong()
}
data class SpendingSummary(
    val month: YearMonth,
    val currencyCode: String,
    val total: Long,
    val subscriptionCount: Int,
    val previousTotal: Long,
    val changePercent: Double?,
    val categories: List<CategoryShare>,
    /** 선택한 달에서 오늘 포함 이후에 남은(아직 결제 전) 결제 건수 */
    val remainingPayments: Int = 0
)

/** Pure calculations: no mail parsing, payment-history writes or FX conversion in FE1. */
object PaymentCalculator {
    fun weekStart(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))

    fun calendarDays(focus: LocalDate, monthly: Boolean): List<LocalDate> {
        val first = if (monthly) weekStart(focus.withDayOfMonth(1)) else weekStart(focus)
        val last = if (monthly) YearMonth.from(focus).atEndOfMonth().with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY))
        else first.plusDays(6)
        return (0..ChronoUnit.DAYS.between(first, last)).map { first.plusDays(it) }
    }

    /** Always step from the original anchor, so a short February cannot shift March's day. */
    private fun dueDate(subscription: Subscription, index: Long): LocalDate {
        val anchor = subscription.nextPaymentDate
        return when (subscription.cycle) {
            PaymentCycle.WEEKLY -> anchor.plusWeeks(index)
            PaymentCycle.MONTHLY -> anchor.plusMonths(index)
            PaymentCycle.YEARLY -> anchor.plusYears(index)
        }
    }

    fun occurrences(subscription: Subscription, from: LocalDate, to: LocalDate): List<PaymentOccurrence> {
        require(!to.isBefore(from))
        val byDate = sortedMapOf<LocalDate, PaymentOccurrence>()
        if (subscription.status == SubscriptionStatus.ACTIVE && !subscription.nextPaymentDate.isAfter(to)) {
            val distance = when (subscription.cycle) {
                PaymentCycle.WEEKLY -> ChronoUnit.WEEKS.between(subscription.nextPaymentDate, from)
                PaymentCycle.MONTHLY -> ChronoUnit.MONTHS.between(YearMonth.from(subscription.nextPaymentDate), YearMonth.from(from))
                PaymentCycle.YEARLY -> (from.year - subscription.nextPaymentDate.year).toLong()
            }
            var index = maxOf(0L, distance - 1)
            var date = dueDate(subscription, index)
            while (!date.isAfter(to)) {
                if (!date.isBefore(from) && (subscription.startDate == null || !date.isBefore(subscription.startDate))) {
                    byDate[date] = PaymentOccurrence(subscription, date, subscription.amount, false)
                }
                index++
                date = dueDate(subscription, index)
            }
        }
        // Actual history wins over a schedule on the same date, including changed prices.
        subscription.recentPayments.filter { !it.date.isBefore(from) && !it.date.isAfter(to) }
            .distinctBy { it.date }.forEach {
                byDate[it.date] = PaymentOccurrence(subscription, it.date, it.amount, true)
            }
        return byDate.values.toList()
    }

    fun occurrences(subscriptions: List<Subscription>, from: LocalDate, to: LocalDate): List<PaymentOccurrence> =
        subscriptions.flatMap { occurrences(it, from, to) }.sortedWith(compareBy({ it.date }, { it.subscription.serviceName }))

    fun nextOccurrence(subscription: Subscription, today: LocalDate): PaymentOccurrence? {
        if (subscription.status != SubscriptionStatus.ACTIVE) return null
        val end = maxOf(today.plusYears(2), subscription.nextPaymentDate.plusYears(1))
        return occurrences(subscription, today, end).firstOrNull { !it.completed }
    }

    fun summary(subscriptions: List<Subscription>, month: YearMonth, currency: String): SpendingSummary {
        val sameCurrency = subscriptions.filter { it.currencyCode == currency }
        val current = occurrences(sameCurrency, month.atDay(1), month.atEndOfMonth())
        val previous = month.minusMonths(1)
        val previousPayments = occurrences(sameCurrency, previous.atDay(1), previous.atEndOfMonth())
        val total = current.sumOf { it.amount }
        val today = LocalDate.now()
        val remaining = current.count { !it.completed && !it.date.isBefore(today) }
        val previousTotal = previousPayments.sumOf { it.amount }
        val active = sameCurrency.filter { it.status == SubscriptionStatus.ACTIVE }
        val shares = SubscriptionCategory.entries.map { category ->
            val group = active.filter { it.category == category }
            CategoryShare(category, current.filter {
                it.subscription.status == SubscriptionStatus.ACTIVE && it.subscription.category == category
            }.sumOf { it.amount }, group.size)
        }
        return SpendingSummary(month, currency, total, current.map { it.subscription.id }.distinct().size,
            previousTotal, if (previousTotal > 0) (total - previousTotal).toDouble() / previousTotal * 100 else null, shares, remaining)
    }
}
