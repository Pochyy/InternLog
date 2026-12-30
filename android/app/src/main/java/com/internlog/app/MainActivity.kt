package com.internlog.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.internlog.app.ui.nav.InternLogNavHost
import com.internlog.app.ui.nav.Routes
import com.internlog.app.ui.theme.InternLogTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as InternLogApplication).container

        setContent {
            InternLogTheme {
                SessionGate(container)
            }
        }
    }

    @Composable
    private fun SessionGate(container: AppContainer) {
        var sessionReady by remember { mutableStateOf(false) }

        LaunchedEffect(container) {
            container.sessionManager.load()
            if (!container.sessionManager.currentToken.isNullOrBlank()) container.authRepository.me()
            sessionReady = true
        }

        if (!sessionReady) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            val startDestination =
                if (container.sessionManager.currentToken.isNullOrBlank()) {
                    Routes.LOGIN
                } else if (container.sessionManager.needsVerification) {
                    Routes.ACCOUNT_SECURITY
                } else {
                    Routes.DASHBOARD
                }

            InternLogNavHost(container = container, startDestination = startDestination)
        }
    }
}
