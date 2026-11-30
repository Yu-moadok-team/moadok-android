package com.moadok.data.notification

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.moadok.MainActivity
import com.moadok.data.model.PaymentCycle
import java.time.LocalDate

class PaymentAlertWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {

    @SuppressLint("MissingPermission")
    override fun doWork(): Result {
        val id = inputData.getString(KEY_ID) ?: return Result.failure()
        val name = inputData.getString(KEY_NAME).orEmpty()
        val amount = inputData.getLong(KEY_AMOUNT, 0L)
        val currency = inputData.getString(KEY_CURRENCY).orEmpty()
        val date = LocalDate.parse(inputData.getString(KEY_DATE))
        val cycle = PaymentCycle.valueOf(inputData.getString(KEY_CYCLE) ?: PaymentCycle.MONTHLY.name)
        val offset = inputData.getInt(KEY_OFFSET, 0)
        val isTest = inputData.getBoolean(KEY_TEST, false)
        val isTrial = inputData.getBoolean(KEY_TRIAL, false)

        val manager = NotificationManagerCompat.from(applicationContext)
        if (manager.areNotificationsEnabled()) {
            createChannel()

            val title = when {
                isTrial && offset == 0 -> "$name 무료 체험이 오늘 끝나요"
                isTrial -> "$name 무료 체험이 ${offset}일 후 끝나요"
                offset == 0 -> "$name 결제일이에요"
                else -> "$name 결제가 ${offset}일 남았어요"
            }
            val body = if (isTrial) "해지하지 않으면 ${date.monthValue}월 ${date.dayOfMonth}일에 ${formatMoney(amount, currency)}이 결제돼요"
                else "${formatMoney(amount, currency)} · ${date.monthValue}월 ${date.dayOfMonth}일 결제"

            val tapIntent = Intent(applicationContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_SUBSCRIPTION_ID, id)
            }
            val pending = PendingIntent.getActivity(
                applicationContext, "$id$offset".hashCode(), tapIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setContentIntent(pending)
                .setAutoCancel(true)
                .setSound(null)                      // 7.1 이하용: 알림음 없음
                .setVibrate(VIBRATION_PATTERN)       // 7.1 이하용: 짧은 진동 1번
                .build()

            manager.notify("$id$offset".hashCode(), notification)

            // TODO(FN-22): 발송 기록 저장 (종류·구독 ID·제목·본문·발송 시각·읽음 여부)
        }

        // 다음 결제 주기 알림을 이어서 예약 (결제일 자동 갱신)
        if (!isTest) {
            PaymentAlertScheduler(applicationContext).enqueueFor(
                id, name, amount, currency, PaymentAlertScheduler.advance(date, cycle), cycle, offset
            )
            // TODO: 저장소의 nextPaymentDate도 다음 주기로 갱신 (BE 연동 시 서버에서 처리하는지 확인)
        }
        return Result.success()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = applicationContext.getSystemService(NotificationManager::class.java)
            manager.deleteNotificationChannel(OLD_CHANNEL_ID)   // 소리 나던 옛 채널 정리

            val channel = NotificationChannel(CHANNEL_ID, "결제 알림", NotificationManager.IMPORTANCE_DEFAULT).apply {
                setSound(null, null)                // 알림음 끄기
                enableVibration(true)
                vibrationPattern = VIBRATION_PATTERN
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun formatMoney(amount: Long, currency: String): String =
        if (currency == "KRW") "%,d원".format(amount) else "\$$amount"

    companion object {
        const val CHANNEL_ID = "payment_alert_vibrate"      // 새 채널 (소리 없음, 짧은 진동 1번)

        private const val OLD_CHANNEL_ID = "payment_alert"  // 삭제할 옛 채널

        private val VIBRATION_PATTERN = longArrayOf(0, 200) // 0ms 대기 후 200ms 진동 1번
        const val EXTRA_SUBSCRIPTION_ID = "subscriptionId"

        const val KEY_ID = "id"
        const val KEY_NAME = "name"
        const val KEY_AMOUNT = "amount"
        const val KEY_CURRENCY = "currency"
        const val KEY_DATE = "date"
        const val KEY_CYCLE = "cycle"
        const val KEY_OFFSET = "offset"
        const val KEY_TEST = "test"
        const val KEY_TRIAL = "trial"
    }
}