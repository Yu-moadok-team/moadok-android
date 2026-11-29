package com.moadok.data.repository

import com.moadok.data.model.SubscriptionCategory
import com.moadok.data.remote.MoadokApi
import com.moadok.data.remote.MonthlyStatisticsDto
import com.moadok.data.model.Subscription
import com.moadok.domain.CategoryShare
import com.moadok.domain.PaymentCalculator
import com.moadok.domain.SpendingSummary
import kotlinx.coroutines.CancellationException
import java.time.YearMonth

/** FN-12 서버 월 통계. 모든 금액은 원화 (외화는 결제 당일 환율로 환산) */
data class MonthlyStatistics(
    val month: YearMonth,
    val total: Long,
    val previousTotal: Long,
    val changePercent: Double?,
    val categories: List<CategoryShare>,
    /** 외화 결제를 환산한 금액이 포함됨 → 화면에 "환산 금액(참고용)" 표시 */
    val converted: Boolean,
    /** 환율을 구하지 못해 합계에서 빠진 결제 건수 */
    val unconvertedCount: Int,
    /** 구독 id → 이번 달 결제 내역 (순수 지출의 파티 정산 환산용) */
    val bySubscription: Map<String, SubscriptionMonthly> = emptyMap()
)

/** 한 구독의 이번 달 결제: 횟수, 원래 통화 합계, 원화 합계 */
data class SubscriptionMonthly(val paymentCount: Int, val amount: Long, val krwAmount: Long)

/**
 * 서버 통계(원화)를 화면용 요약으로 변환. 구독 수·남은 결제 건수는 통화와 무관하게 기기에서 셈.
 * 홈(SCR-03)과 구독 탭(SCR-04)이 같은 숫자를 보여주도록 공용으로 사용
 */
fun MonthlyStatistics.toSummary(subscriptions: List<Subscription>): SpendingSummary {
    val currencies = subscriptions.map { it.currencyCode }.distinct().ifEmpty { listOf("KRW") }
    val perCurrency = currencies.map { PaymentCalculator.summary(subscriptions, month, it) }
    return SpendingSummary(
        month = month,
        currencyCode = "KRW",
        total = total,
        subscriptionCount = perCurrency.sumOf { it.subscriptionCount },
        previousTotal = previousTotal,
        changePercent = changePercent,
        categories = categories,
        remainingPayments = perCurrency.sumOf { it.remainingPayments }
    )
}

interface StatisticsRepository {
    /** 서버 통계. 서버 미연동·연결 실패면 null → 화면은 기기 계산(통화별)으로 대체 */
    suspend fun monthly(month: YearMonth): MonthlyStatistics?
}

/** Mock 빌드: 서버 통계 없음 */
object NoStatisticsRepository : StatisticsRepository {
    override suspend fun monthly(month: YearMonth): MonthlyStatistics? = null
}

class RemoteStatisticsRepository(private val api: MoadokApi) : StatisticsRepository {
    override suspend fun monthly(month: YearMonth): MonthlyStatistics? = try {
        api.monthlyStatistics(month.toString()).toModel(month)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

internal fun MonthlyStatisticsDto.toModel(month: YearMonth): MonthlyStatistics? {
    // 구버전 서버(통화 구분 없이 합산)는 currency 를 주지 않음 → 금액이 섞였을 수 있어 사용하지 않음
    if (currency != "KRW") return null
    val byCategory = categories.associateBy { it.category }
    return MonthlyStatistics(
        month = month,
        total = totalAmount,
        previousTotal = previousAmount ?: 0,
        changePercent = changeRate,
        categories = SubscriptionCategory.entries.map { category ->
            val stat = byCategory[category.name]
            CategoryShare(category, stat?.amount ?: 0, (stat?.count ?: 0).toInt())
        },
        converted = converted == true,
        unconvertedCount = unconvertedCount ?: 0,
        bySubscription = subscriptions.orEmpty().associate {
            it.subscriptionId.toString() to SubscriptionMonthly(it.paymentCount, it.amount, it.krwAmount)
        }
    )
}
