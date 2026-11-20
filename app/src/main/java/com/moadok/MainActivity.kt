package com.moadok

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.moadok.data.notification.PaymentAlertWorker
import com.moadok.data.repository.AuthResult
import com.moadok.ui.navigation.MoadokNavHost
import com.moadok.ui.theme.MoadokTheme

class MainActivity : ComponentActivity() {

    // 알림에서 넘어온 구독 ID (Compose 상태라 값이 바뀌면 화면이 반응함)
    private var pendingSubscriptionId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val appContainer = (application as MoadokApp).container
        pendingSubscriptionId = intent.getStringExtra(PaymentAlertWorker.EXTRA_SUBSCRIPTION_ID)

        setContent {
            var isCheckingSession by remember { mutableStateOf(true) }
            var isLoggedIn by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                // FN-03: 앱 실행 시 자동 로그인 시도
                val result = appContainer.authRepository.tryAutoLogin()
                isLoggedIn = result is AuthResult.Success
                isCheckingSession = false
            }

            MoadokTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    if (!isCheckingSession) {
                        MoadokNavHost(
                            appContainer = appContainer,
                            isLoggedIn = isLoggedIn,
                            initialSubscriptionId = pendingSubscriptionId,
                            onInitialSubscriptionHandled = { pendingSubscriptionId = null }
                        )
                    }
                }
            }
        }
    }

    // 앱이 이미 실행 중일 때 알림을 누른 경우
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingSubscriptionId = intent.getStringExtra(PaymentAlertWorker.EXTRA_SUBSCRIPTION_ID)
    }
}