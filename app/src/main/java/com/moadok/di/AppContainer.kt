package com.moadok.di

import android.content.Context
import com.moadok.data.auth.GoogleSignInClient
import com.moadok.data.mail.MailAuthManager
import com.moadok.data.mail.MailBodyReader
import com.moadok.data.mail.PaymentMailParser
import com.moadok.data.mail.PaymentMailSearcher
import com.moadok.data.notification.PaymentAlertScheduler
import com.moadok.data.remote.ApiClient
import com.moadok.data.repository.AuthRepository
import com.moadok.data.repository.CancellationRepository
import com.moadok.data.repository.MockPartyRepository
import com.moadok.data.repository.NotifyingSubscriptionRepository
import com.moadok.data.repository.OfficialCancellationRepository
import com.moadok.data.repository.PartyRepository
import com.moadok.data.repository.SubscriptionRepository
import com.moadok.data.repository.StatisticsRepository
import com.moadok.data.repository.ServiceIconRepository
import com.moadok.data.repository.NoServiceIconRepository
import com.moadok.data.repository.RemoteServiceIconRepository
import com.moadok.data.repository.NoStatisticsRepository
import com.moadok.data.repository.RemoteStatisticsRepository
import com.moadok.data.repository.mock.MockAuthRepository
import com.moadok.data.repository.mock.MockSubscriptionRepository
import com.moadok.data.repository.remote.RemoteAuthRepository
import com.moadok.data.repository.remote.RemoteCancellationRepository
import com.moadok.data.repository.remote.RemotePartyRepository
import com.moadok.data.repository.remote.RemoteSubscriptionRepository
import com.moadok.data.session.SessionManager

/**
 * 간단한 수동 DI 컨테이너.
 *
 * USE_SERVER = true 이면 moadok-server 를 호출하는 Remote 저장소를, false 이면 기존 Mock 저장소를 씁니다.
 * 인터페이스 계약(AuthRepository/SubscriptionRepository/PartyRepository)이 같으므로
 * ViewModel/화면 코드는 손댈 필요가 없습니다.
 */
class AppContainer(context: Context) {
    val sessionManager = SessionManager(context.applicationContext)
    val paymentAlertScheduler: PaymentAlertScheduler by lazy { PaymentAlertScheduler(context.applicationContext) }

    private val api = ApiClient.create(sessionManager)
    private val remoteSubscriptions = RemoteSubscriptionRepository(api)
    private val remoteParties = RemotePartyRepository(api)

    val authRepository: AuthRepository =
        if (USE_SERVER) {
            RemoteAuthRepository(api, sessionManager) {
                // 로그인·자동 로그인 직후 내 데이터를 서버에서 불러옴
                remoteSubscriptions.refresh()
                remoteParties.refresh()
            }
        } else {
            MockAuthRepository(sessionManager)
        }

    val subscriptionRepository: SubscriptionRepository = NotifyingSubscriptionRepository(
        if (USE_SERVER) remoteSubscriptions else MockSubscriptionRepository(),
        paymentAlertScheduler
    )
    val partyRepository: PartyRepository = if (USE_SERVER) remoteParties else MockPartyRepository()

    // FN-12: 서버 월 통계(원화 환산). Mock 빌드는 기기 계산만 사용
    val statisticsRepository: StatisticsRepository =
        if (USE_SERVER) RemoteStatisticsRepository(api) else NoStatisticsRepository

    // FN-23: 서비스 아이콘 검색
    val serviceIconRepository: ServiceIconRepository =
        if (USE_SERVER) RemoteServiceIconRepository(api) else NoServiceIconRepository

    // FN-15: 서버 해지 URL 우선, 서버에 없거나 연결 실패 시 앱 내장 공식 안내 페이지
    val cancellationRepository: CancellationRepository =
        if (USE_SERVER) RemoteCancellationRepository(api, OfficialCancellationRepository())
        else OfficialCancellationRepository()
    val googleSignInClient: GoogleSignInClient by lazy { GoogleSignInClient() }
    val mailAuthManager: MailAuthManager by lazy { MailAuthManager(context) }
    val paymentMailSearcher: PaymentMailSearcher by lazy { PaymentMailSearcher(mailAuthManager) }
    val paymentMailParser: PaymentMailParser by lazy { PaymentMailParser(
        MailBodyReader(
            mailAuthManager
        )
    ) }

    companion object {
        /** false 로 바꾸면 서버 없이 Mock 데이터로 동작 (시연 비상용) */
        const val USE_SERVER = true
    }
}
