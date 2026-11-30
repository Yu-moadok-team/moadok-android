package com.moadok.data.repository.mock

import com.moadok.data.model.PaymentCycle
import com.moadok.data.model.PaymentHistory
import com.moadok.data.model.Subscription
import com.moadok.data.model.SubscriptionCategory
import com.moadok.data.model.SubscriptionStatus
import com.moadok.data.repository.SubscriptionInput
import com.moadok.data.repository.SubscriptionRepository
import com.moadok.data.repository.SubscriptionResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.util.UUID

class MockSubscriptionRepository : SubscriptionRepository {

    private val _subscriptions = MutableStateFlow(seedData())
    override val subscriptions: StateFlow<List<Subscription>> = _subscriptions.asStateFlow()

    override fun getById(id: String): Subscription? = _subscriptions.value.find { it.id == id }

    override suspend fun add(input: SubscriptionInput): SubscriptionResult {
        delay(300)
        val sub = Subscription(
            id = UUID.randomUUID().toString(),
            serviceName = input.serviceName,
            iconUrl = input.iconUrl,
            currencyCode = input.currencyCode,
            amount = input.amount,
            cycle = input.cycle,
            nextPaymentDate = input.nextPaymentDate,
            paymentMethod = input.paymentMethod,
            startDate = input.startDate,
            category = input.category,
            memo = input.memo,
            recentPayments = input.pastPayments.sortedByDescending { it.date },
            trialEndDate = input.trialEndDate
        )
        _subscriptions.value = _subscriptions.value + sub
        // TODO(4주차/FN-13): 결제 알림 예약을 여기서 트리거
        return SubscriptionResult.Success(sub)
    }

    override suspend fun update(id: String, input: SubscriptionInput): SubscriptionResult {
        delay(300)
        val current = getById(id) ?: return SubscriptionResult.Failure("구독을 찾을 수 없어요")
        val updated = current.copy(
            serviceName = input.serviceName,
            iconUrl = input.iconUrl,
            currencyCode = input.currencyCode,
            amount = input.amount,
            cycle = input.cycle,
            nextPaymentDate = input.nextPaymentDate,
            paymentMethod = input.paymentMethod,
            startDate = input.startDate,
            category = input.category,
            memo = input.memo,
            trialEndDate = input.trialEndDate
        )
        _subscriptions.value = _subscriptions.value.map { if (it.id == id) updated else it }
        // TODO(4주차/FN-13): 결제일 변경 시 알림 재예약
        return SubscriptionResult.Success(updated)
    }

    override suspend fun delete(id: String) {
        delay(200)
        _subscriptions.value = _subscriptions.value.filterNot { it.id == id }
        // TODO(4주차/FN-13): 예약 알림 취소
    }

    override suspend fun markAsCanceled(id: String) {
        delay(200)
        _subscriptions.value = _subscriptions.value.map {
            if (it.id == id) it.copy(status = SubscriptionStatus.CANCELED, canceledDate = LocalDate.now()) else it
        }
        // TODO(4주차/FN-13): 예약 알림 취소
    }

    private fun seedData(): List<Subscription> {
        val today = LocalDate.now()
        return listOf(
            Subscription(
                id = "seed-1", serviceName = "Netflix", amount = 17_000,
                cycle = PaymentCycle.MONTHLY, nextPaymentDate = today.plusDays(3),
                category = SubscriptionCategory.VIDEO, paymentMethod = "신한카드 1234",
                startDate = today.minusMonths(6),
                recentPayments = listOf(PaymentHistory(today.minusMonths(1), 17_000))
            ),
            Subscription(
                id = "seed-2", serviceName = "YouTube Premium", amount = 14_900,
                cycle = PaymentCycle.MONTHLY, nextPaymentDate = today.plusDays(10),
                category = SubscriptionCategory.VIDEO,
                startDate = today.minusMonths(3)
            ),
            Subscription(
                id = "seed-3", serviceName = "Claude Pro", amount = 27_000,
                cycle = PaymentCycle.MONTHLY, nextPaymentDate = today.plusDays(1),
                category = SubscriptionCategory.AI,
                startDate = today.minusMonths(2)
            ),
            Subscription(
                id = "seed-4", serviceName = "Disney+", amount = 13_900,
                cycle = PaymentCycle.MONTHLY, nextPaymentDate = today.plusDays(20),
                category = SubscriptionCategory.VIDEO,
                startDate = today.minusMonths(1)
            ),
            Subscription(
                id = "seed-5", serviceName = "Google AI Pro", amount = 21_000,
                cycle = PaymentCycle.MONTHLY, nextPaymentDate = today.minusDays(40),
                category = SubscriptionCategory.AI,
                status = SubscriptionStatus.CANCELED,
                canceledDate = today.minusDays(5)
            )
        )
    }
}
