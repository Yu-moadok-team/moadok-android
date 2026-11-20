package com.moadok.di

import android.content.Context
import com.moadok.data.mail.MailAuthManager
import com.moadok.data.mail.MailBodyReader
import com.moadok.data.mail.PaymentMailParser
import com.moadok.data.mail.PaymentMailSearcher
import com.moadok.data.notification.PaymentAlertScheduler
import com.moadok.data.repository.AuthRepository
import com.moadok.data.repository.CancellationRepository
import com.moadok.data.repository.MockPartyRepository
import com.moadok.data.repository.NotifyingSubscriptionRepository
import com.moadok.data.repository.OfficialCancellationRepository
import com.moadok.data.repository.PartyRepository
import com.moadok.data.repository.SubscriptionRepository
import com.moadok.data.repository.mock.MockAuthRepository
import com.moadok.data.repository.mock.MockSubscriptionRepository
import com.moadok.data.session.SessionManager

/**
 * 간단한 수동 DI 컨테이너.
 *
 * BE API 연동 시 인증·구독·해지 안내 저장소를 여기서 교체합니다.
 *   authRepository = RemoteAuthRepository(apiService, sessionManager)
 *   subscriptionRepository = RemoteSubscriptionRepository(apiService)
 * 인터페이스 계약(AuthRepository/SubscriptionRepository/CancellationRepository)이 같으므로
 * ViewModel/화면 코드는 전혀 손댈 필요가 없습니다.
 */
class AppContainer(context: Context) {
    val sessionManager = SessionManager(context.applicationContext)
    val authRepository: AuthRepository = MockAuthRepository(sessionManager)
    val paymentAlertScheduler: PaymentAlertScheduler by lazy { PaymentAlertScheduler(context.applicationContext) }

    val subscriptionRepository: SubscriptionRepository =
        NotifyingSubscriptionRepository(MockSubscriptionRepository(), paymentAlertScheduler)
    val cancellationRepository: CancellationRepository = OfficialCancellationRepository()
    val mailAuthManager: MailAuthManager by lazy { MailAuthManager(context) }
    val paymentMailSearcher: PaymentMailSearcher by lazy { PaymentMailSearcher(mailAuthManager) }
    val paymentMailParser: PaymentMailParser by lazy { PaymentMailParser(
        MailBodyReader(
            mailAuthManager
        )
    ) }
    val partyRepository: PartyRepository = MockPartyRepository()
}
