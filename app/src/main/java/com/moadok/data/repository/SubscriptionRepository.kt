package com.moadok.data.repository

import com.moadok.data.model.PaymentCycle
import com.moadok.data.model.PaymentHistory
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
    val memo: String?,
    /** 메일 자동 등록 시 이미 결제된 내역 (등록일 이전 지출을 이번 달·지난달 지출에 반영). 수동 등록은 빈 목록 */
    val pastPayments: List<PaymentHistory> = emptyList(),
    /** FN-23: 선택한 아이콘 주소(https). null 이면 서버가 지원 서비스의 기본 아이콘을 채움 */
    val iconUrl: String? = null,
    /** 무료 체험 종료일(= 첫 결제일). 체험이 아니면 null */
    val trialEndDate: LocalDate? = null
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

    /** 여러 건을 한 번에 저장 (FN-07). Remote 는 서버 /batch API 로 덮어씁니다 */
    suspend fun addAll(inputs: List<SubscriptionInput>): Result<List<Subscription>> {
        val saved = inputs.map { add(it) }
        return if (saved.all { it is SubscriptionResult.Success })
            Result.success(saved.map { (it as SubscriptionResult.Success).subscription })
        else Result.failure(IllegalStateException("일부 구독 저장 실패"))
    }
}
