package com.moadok.data.repository.remote

import com.moadok.data.mail.SupportedService
import com.moadok.data.model.Subscription
import com.moadok.data.remote.MoadokApi
import com.moadok.data.repository.CancellationPolicy
import com.moadok.data.repository.CancellationRepository
import com.moadok.data.repository.CancellationResult
import kotlinx.coroutines.CancellationException

/**
 * FN-15 서버 연동: GET /api/cancel-urls/{serviceCode}
 * 서버에 등록된 서비스면 서버가 준 해지 페이지를, 아니면(또는 서버 연결 실패 시) fallback 의 공식 안내 페이지를 엽니다.
 */
class RemoteCancellationRepository(
    private val api: MoadokApi,
    private val fallback: CancellationRepository
) : CancellationRepository {

    override suspend fun findDestination(subscription: Subscription): CancellationResult {
        // Google Play 결제는 서비스와 관계없이 Play 구독 관리 화면에서 해지
        if (CancellationPolicy.isGooglePlay(subscription)) {
            return CancellationResult.Ready(CancellationPolicy.PLAY_SUBSCRIPTIONS)
        }
        val url = try {
            api.cancellationLink(serviceCodeOf(subscription.serviceName)).cancellationUrl
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        val safe = url?.let(CancellationPolicy::safeUrl)
        return if (safe != null) CancellationResult.Ready(safe) else fallback.findDestination(subscription)
    }

    companion object {
        /** 지원 서비스면 코드("Disney+" → DISNEY_PLUS), 아니면 이름 그대로. 한글·별칭은 서버가 normalize 함 */
        internal fun serviceCodeOf(serviceName: String): String =
            SupportedService.fromName(serviceName)?.name ?: serviceName.trim().ifEmpty { "UNKNOWN" }
    }
}
