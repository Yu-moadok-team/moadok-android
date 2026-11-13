package com.moadok

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.moadok.data.repository.AuthResult
import com.moadok.ui.navigation.MoadokNavHost
import com.moadok.ui.theme.MoadokTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val appContainer = (application as MoadokApp).container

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
                        MoadokNavHost(appContainer = appContainer, isLoggedIn = isLoggedIn)
                    }
                }
            }
        }
    }
}
