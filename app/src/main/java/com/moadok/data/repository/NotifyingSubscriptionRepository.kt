package com.moadok.data.repository

import com.moadok.data.notification.PaymentAlertScheduler

/** 기존 저장소를 감싸서 추가·수정·삭제·해지 시 알림을 예약/취소 (FN-07·08·09 코드는 수정 불필요) */
class NotifyingSubscriptionRepository(
    private val delegate: SubscriptionRepository,
    private val scheduler: PaymentAlertScheduler
) : SubscriptionRepository by delegate {

    override suspend fun add(input: SubscriptionInput): SubscriptionResult =
        delegate.add(input).also {
            if (it is SubscriptionResult.Success) scheduler.schedule(it.subscription)
        }

    /** 결제일이 바뀌면 재예약 */
    override suspend fun update(id: String, input: SubscriptionInput): SubscriptionResult =
        delegate.update(id, input).also {
            if (it is SubscriptionResult.Success) scheduler.schedule(it.subscription)
        }

    override suspend fun delete(id: String) {
        delegate.delete(id)
        scheduler.cancel(id)
    }

    override suspend fun markAsCanceled(id: String) {
        delegate.markAsCanceled(id)
        scheduler.cancel(id)
    }
}