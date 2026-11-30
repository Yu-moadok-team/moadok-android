package com.moadok.data.notification

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.moadok.data.model.PaymentCycle
import com.moadok.data.model.Subscription
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import java.time.ZoneId

class PaymentAlertScheduler(private val context: Context) {

    private val workManager get() = WorkManager.getInstance(context)

    /** 구독 하나의 알림을 (재)예약. 권한이 없으면 예약하지 않음 */
    fun schedule(sub: Subscription) {
        cancel(sub.id)
        if (!notificationsEnabled()) return
        for (offset in DEFAULT_OFFSETS) {
            enqueueFor(sub.id, sub.serviceName, sub.amount, sub.currencyCode, sub.nextPaymentDate, sub.cycle, offset,
                trial = sub.isInTrial)
        }
    }

    fun rescheduleAll(list: List<Subscription>) = list.forEach { schedule(it) }

    /** 삭제·해지됨 처리 시 */
    fun cancel(subscriptionId: String) {
        workManager.cancelAllWorkByTag("sub_$subscriptionId")
    }

    /** 로그아웃 시 예약 알림 전체 취소 (FN-03) */
    fun cancelAll() {
        workManager.cancelAllWorkByTag(TAG_ALL)
    }

    /**
     * 알림 시각(결제일 - offset일, 오전 9시)이 이미 지났으면
     * 다음 결제일로 넘겨서 예약 (결제일 자동 갱신)
     * trial=true 면 첫 결제일(체험 종료일) 알림을 "무료 체험 종료" 문구로 보냄. 다음 주기부터는 일반 결제 알림
     */
    fun enqueueFor(
        id: String, name: String, amount: Long, currency: String,
        date: LocalDate, cycle: PaymentCycle, offset: Int, trial: Boolean = false
    ) {
        var isTrial = trial
        var target = date
        var fireAt = alertInstant(target, offset)
        while (!fireAt.isAfter(Instant.now())) {
            target = advance(target, cycle)
            isTrial = false
            fireAt = alertInstant(target, offset)
        }
        val delay = Duration.between(Instant.now(), fireAt).toMillis()

        val data = Data.Builder()
            .putString(PaymentAlertWorker.KEY_ID, id)
            .putString(PaymentAlertWorker.KEY_NAME, name)
            .putLong(PaymentAlertWorker.KEY_AMOUNT, amount)
            .putString(PaymentAlertWorker.KEY_CURRENCY, currency)
            .putString(PaymentAlertWorker.KEY_DATE, target.toString())
            .putString(PaymentAlertWorker.KEY_CYCLE, cycle.name)
            .putInt(PaymentAlertWorker.KEY_OFFSET, offset)
            .putBoolean(PaymentAlertWorker.KEY_TRIAL, isTrial)
            .build()

        val request = OneTimeWorkRequestBuilder<PaymentAlertWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(data)
            .addTag(TAG_ALL)
            .addTag("sub_$id")
            .build()

        workManager.enqueueUniqueWork("payment_${id}_$offset", ExistingWorkPolicy.REPLACE, request)
    }

    /** 완료 조건 확인용: 10초 뒤 테스트 알림 (임시) */
    fun scheduleTest() {
        val data = Data.Builder()
            .putString(PaymentAlertWorker.KEY_ID, "test")
            .putString(PaymentAlertWorker.KEY_NAME, "테스트 구독")
            .putLong(PaymentAlertWorker.KEY_AMOUNT, 17000L)
            .putString(PaymentAlertWorker.KEY_CURRENCY, "KRW")
            .putString(PaymentAlertWorker.KEY_DATE, LocalDate.now().plusDays(3).toString())
            .putString(PaymentAlertWorker.KEY_CYCLE, PaymentCycle.MONTHLY.name)
            .putInt(PaymentAlertWorker.KEY_OFFSET, 3)
            .putBoolean(PaymentAlertWorker.KEY_TEST, true)
            .build()
        val request = OneTimeWorkRequestBuilder<PaymentAlertWorker>()
            .setInitialDelay(10, TimeUnit.SECONDS)
            .setInputData(data)
            .build()
        workManager.enqueue(request)
    }

    private fun notificationsEnabled() = NotificationManagerCompat.from(context).areNotificationsEnabled()

    companion object {
        const val TAG_ALL = "payment_alert"

        /** 기본 알림 시점: 3일 전, 당일. FN-14(알림 설정) 구현 시 설정값으로 교체 */
        val DEFAULT_OFFSETS = listOf(3, 0)

        /** 발송 시각: 오전 9시 고정 (D-04) */
        private const val SEND_HOUR = 9

        fun alertInstant(paymentDate: LocalDate, offset: Int): Instant =
            paymentDate.minusDays(offset.toLong())
                .atTime(SEND_HOUR, 0)
                .atZone(ZoneId.systemDefault())
                .toInstant()

        fun advance(date: LocalDate, cycle: PaymentCycle): LocalDate = when (cycle) {
            PaymentCycle.WEEKLY -> date.plusWeeks(1)
            PaymentCycle.MONTHLY -> date.plusMonths(1)
            PaymentCycle.YEARLY -> date.plusYears(1)
        }
    }
}