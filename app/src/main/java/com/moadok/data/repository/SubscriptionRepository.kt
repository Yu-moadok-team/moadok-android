package com.moadok.data.repository

import com.moadok.data.model.PaymentCycle
import com.moadok.data.model.Subscription
import com.moadok.data.model.SubscriptionCategory
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate

sealed class SubscriptionResult {
    data class Success(val subscription: Subscription) : SubscriptionResult()
    data class Failure(val message: String) : SubscriptionResult()
}

data class SubscriptionInput(
    val serviceName: String,
    val currencyCode: String,
    val amount: Long,
    val cycle: PaymentCycle,
    val nextPaymentDate: LocalDate,
    val paymentMethod: String?,
    val startDate: LocalDate?,
    val category: SubscriptionCategory,
    val memo: String?
)

/**
 * FE1 2주차 범위: FN-08(수동 등록), FN-09(수정/삭제), FN-10(목록/상세 조회)
 * BE 연동 시 동일 인터페이스의 RemoteSubscriptionRepository 로 AppContainer 에서만 교체.
 */
interface SubscriptionRepository {
    val subscriptions: StateFlow<List<Subscription>>
    fun getById(id: String): Subscription?
    suspend fun add(input: SubscriptionInput): SubscriptionResult
    suspend fun update(id: String, input: SubscriptionInput): SubscriptionResult
    suspend fun delete(id: String)
    suspend fun markAsCanceled(id: String)
}
