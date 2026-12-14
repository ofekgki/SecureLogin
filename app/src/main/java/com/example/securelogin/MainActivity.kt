package com.example.securelogin

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.securelogin.domain.model.Screen
import com.example.securelogin.ui.screens.challenge.ChallengeScreen
import com.example.securelogin.ui.screens.login.LoginScreen
import com.example.securelogin.ui.screens.success.SuccessScreen
import com.example.securelogin.ui.theme.SecretVaultTheme
import com.example.securelogin.viewmodel.AuthenticationViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            SecretVaultTheme {
                val vm: AuthenticationViewModel = viewModel()
                val state by vm.state.collectAsStateWithLifecycle()
                AnimatedContent(
                    targetState = state.screen,
                    transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) },
                    label = "screen",
                ) { screen ->
                    when (screen) {
                        Screen.LOGIN -> LoginScreen(
                            state = state,
                            onChallengeClick = vm::openChallenge,
                            onPasswordChange = vm::onPasswordChange,
                            onUnlock = vm::unlock,
                            onRestart = vm::restartSession,
                        )
                        Screen.CHALLENGE -> ChallengeScreen(
                            state = state,
                            onCancel = vm::closeChallenge,
                            onResume = vm::resumeChallenge,
                            onPause = vm::onChallengeScreenPaused,
                            onHandFrame = vm::onHandFrame,
                            onColorFrame = vm::onColorFrame,
                            onCameraError = vm::onCameraError,
                        )
                        Screen.SUCCESS -> SuccessScreen(
                            sessionDurationMs = state.sessionDurationMs,
                            challengeCount = state.challenges.size,
                            onLogout = vm::restartSession,
                        )
                    }
                }
            }
        }
    }
}
