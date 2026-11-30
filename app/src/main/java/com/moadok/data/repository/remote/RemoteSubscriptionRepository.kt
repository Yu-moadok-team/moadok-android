package com.moadok.data.repository.remote

import com.moadok.data.model.PaymentCycle
import com.moadok.data.model.PaymentHistory
import com.moadok.data.model.Subscription
import com.moadok.data.model.SubscriptionCategory
import com.moadok.data.model.SubscriptionStatus
import com.moadok.data.remote.ApiClient
import com.moadok.data.remote.MoadokApi
import com.moadok.data.remote.PastPaymentItem
import com.moadok.data.remote.PaymentDto
import com.moadok.data.remote.StatusRequest
import com.moadok.data.remote.SubscriptionBatchItem
import com.moadok.data.remote.SubscriptionBatchRequest
import com.moadok.data.remote.SubscriptionDto
import com.moadok.data.remote.SubscriptionRequest
import com.moadok.data.repository.SubscriptionInput
import com.moadok.data.repository.SubscriptionRepository
import com.moadok.data.repository.SubscriptionResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/**
 * FN-07~10 서버 연동 버전.
 * getById() 가 suspend 가 아니라서 서버 목록을 StateFlow 에 들고 있고, 바뀔 때마다 다시 불러옵니다.
 */
class RemoteSubscriptionRepository(private val api: MoadokApi) : SubscriptionRepository {

    private val _subscriptions = MutableStateFlow<List<Subscription>>(emptyList())
    override val subscriptions: StateFlow<List<Subscription>> = _subscriptions.asStateFlow()

    override fun getById(id: String): Subscription? = _subscriptions.value.find { it.id == id }

    /** 서버에서 내 구독 전체와 각 구독의 결제 내역을 다시 불러옴. 실패하면 기존 목록 유지 */
    suspend fun refresh() {
        val list = try {
            api.subscriptions()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return
        }
        _subscriptions.value = coroutineScope {
            list.map { dto ->
                async {
                    val payments = try {
                        api.payments(dto.id)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        emptyList()
                    }
                    dto.toModel(payments)
                }
            }.awaitAll()
        }
    }

    /** 로그아웃 후 이전 사용자 데이터가 보이지 않게 */
    fun clear() {
        _subscriptions.value = emptyList()
    }

    override suspend fun add(input: SubscriptionInput): SubscriptionResult =
        save { api.createSubscription(input.toRequest()) }

    override suspend fun update(id: String, input: SubscriptionInput): SubscriptionResult =
        save { api.updateSubscription(id.toLong(), input.toRequest()) }

    override suspend fun delete(id: String) {
        runCatching { api.deleteSubscription(id.toLong()) }
        refresh()
    }

    override suspend fun markAsCanceled(id: String) {
        runCatching { api.changeStatus(id.toLong(), StatusRequest("CANCELED")) }
        refresh()
    }

    /** FN-07: Gmail 파싱 결과를 서버 /batch 로 한 번에 저장 */
    override suspend fun addAll(inputs: List<SubscriptionInput>): Result<List<Subscription>> =
        try {
            val res = api.createBatch(SubscriptionBatchRequest(inputs.map { it.toBatchItem() }))
            refresh()
            Result.success(res.subscriptions.map { getById(it.id.toString()) ?: it.toModel(emptyList()) })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(ApiClient.errorMessage(e)))
        }

    private suspend fun save(request: suspend () -> SubscriptionDto): SubscriptionResult =
        try {
            val dto = request()
            refresh()
            SubscriptionResult.Success(getById(dto.id.toString()) ?: dto.toModel(emptyList()))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SubscriptionResult.Failure(ApiClient.errorMessage(e))
        }
}

// ---------- 앱 모델 ↔ 서버 JSON 변환 ----------

private fun SubscriptionInput.toRequest() = SubscriptionRequest(
    serviceName = serviceName,
    iconUrl = iconUrl,
    currency = currencyCode,
    amount = amount,
    billingCycle = cycle.name,
    nextPaymentDate = nextPaymentDate.toString(),
    paymentMethod = paymentMethod,
    startDate = startDate?.toString(),
    category = category.name,
    memo = memo,
    trialEndDate = trialEndDate?.toString()
)

private fun SubscriptionInput.toBatchItem() = SubscriptionBatchItem(
    serviceName = serviceName,
    iconUrl = iconUrl,
    currency = currencyCode,
    amount = amount,
    billingCycle = cycle.name,
    nextPaymentDate = nextPaymentDate.toString(),
    category = category.name,
    paymentMethod = paymentMethod,
    pastPayments = pastPayments.map { PastPaymentItem(it.date.toString(), it.amount) }
)

private fun SubscriptionDto.toModel(payments: List<PaymentDto>) = Subscription(
    id = id.toString(),
    serviceName = serviceName,
    iconUrl = iconUrl,
    currencyCode = currency,
    amount = amount,
    cycle = runCatching { PaymentCycle.valueOf(billingCycle) }.getOrDefault(PaymentCycle.MONTHLY),
    nextPaymentDate = LocalDate.parse(nextPaymentDate),
    paymentMethod = paymentMethod,
    startDate = startDate?.let(LocalDate::parse),
    category = runCatching { SubscriptionCategory.valueOf(category) }.getOrDefault(SubscriptionCategory.ETC),
    memo = memo,
    status = runCatching { SubscriptionStatus.valueOf(status) }.getOrDefault(SubscriptionStatus.ACTIVE),
    canceledDate = canceledDate?.let(LocalDate::parse),
    recentPayments = payments.map { PaymentHistory(LocalDate.parse(it.paymentDate), it.amount) },
    trialEndDate = trialEndDate?.let(LocalDate::parse)
)
