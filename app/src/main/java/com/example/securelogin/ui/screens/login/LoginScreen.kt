package com.example.securelogin.ui.screens.login

import com.example.securelogin.domain.model.PaletteColor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.securelogin.domain.challenge.ChallengeManager
import com.example.securelogin.domain.model.AuthenticationUiState
import com.example.securelogin.domain.model.ChallengeProgress
import com.example.securelogin.domain.model.ChallengeStatus
import com.example.securelogin.domain.model.ChallengeType
import com.example.securelogin.ui.components.DynamicPasswordField
import com.example.securelogin.ui.components.SectionLabel
import com.example.securelogin.ui.components.SecurityChallengeRow
import com.example.securelogin.ui.components.SecurityFooter
import com.example.securelogin.ui.components.SecurityProgress
import com.example.securelogin.ui.components.UnlockButton
import com.example.securelogin.ui.components.VaultHeader
import com.example.securelogin.ui.components.summary
import com.example.securelogin.ui.theme.SecretVaultTheme
import com.example.securelogin.ui.theme.VaultColors

@Composable
fun LoginScreen(
    state: AuthenticationUiState,
    onChallengeClick: (ChallengeType) -> Unit,
    onPasswordChange: (String) -> Unit,
    onUnlock: () -> Unit,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier,
    appVersion: String = "v1.0.0",
) {
    var confirmRestart by rememberSaveable { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(state.failedAttempts) {
        if (state.failedAttempts > 0) haptics.performHapticFeedback(HapticFeedbackType.Reject)
    }

    Box(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(VaultColors.BackgroundAlt, VaultColors.Background))),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .widthIn(max = 560.dp) // keeps tablets / wide windows readable
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
        ) {
            VaultHeader()
            Spacer(Modifier.height(28.dp))

            SecurityProgress(completed = state.completedCount, total = state.challenges.size)
            Spacer(Modifier.height(28.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("Security Challenges", Modifier.weight(1f))
                if (state.challenges != ChallengeManager.initial()) {
                    TextButton(onClick = { confirmRestart = true }, modifier = Modifier.padding(bottom = 6.dp)) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp), tint = VaultColors.TextSecondary)
                        Spacer(Modifier.size(4.dp))
                        Text("Restart", color = VaultColors.TextSecondary)
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                state.challenges.forEach { c ->
                    SecurityChallengeRow(
                        challenge = c,
                        instruction = state.instructionFor(c.type),
                        progressSummary = if (c.status == ChallengeStatus.IN_PROGRESS) state.progress?.summary() else null,
                        onClick = { onChallengeClick(c.type) },
                    )
                }
            }
            Spacer(Modifier.height(28.dp))

            DynamicPasswordField(
                value = state.password,
                onValueChange = onPasswordChange,
                locked = !state.allCompleted,
                onDone = { if (state.canUnlock) onUnlock() },
                errorMessage = state.passwordError,
                shakeKey = state.failedAttempts,
            )
            Spacer(Modifier.height(24.dp))

            UnlockButton(enabled = state.canUnlock, onClick = onUnlock)
            Spacer(Modifier.height(32.dp))

            SecurityFooter(appVersion)
        }
    }

    if (confirmRestart) {
        AlertDialog(
            onDismissRequest = { confirmRestart = false },
            title = { Text("Restart session?") },
            text = { Text("All completed challenges will be reset and new random challenges will be generated.") },
            confirmButton = {
                TextButton(onClick = { confirmRestart = false; onRestart() }) { Text("Restart", color = VaultColors.Danger) }
            },
            dismissButton = { TextButton(onClick = { confirmRestart = false }) { Text("Cancel") } },
            containerColor = VaultColors.SurfaceRaised,
        )
    }
}

// ---------------------------------------------------------------- previews

private fun previewState(completed: Int, password: String = "", error: String? = null): AuthenticationUiState {
    val challenges = ChallengeManager.initial().mapIndexed { i, c ->
        c.copy(status = when {
            i < completed -> ChallengeStatus.COMPLETED
            i == completed -> ChallengeStatus.AVAILABLE
            else -> ChallengeStatus.LOCKED
        })
    }
    return AuthenticationUiState(challenges, 4, listOf(PaletteColor.RED, PaletteColor.BLUE, PaletteColor.YELLOW),
        password = password, passwordError = error)
}

@Composable
private fun Preview(state: AuthenticationUiState) = SecretVaultTheme {
    LoginScreen(state, {}, {}, {}, {})
}

@Preview(name = "Fresh session", heightDp = 1500)
@Composable
private fun PreviewFresh() = Preview(previewState(0))

@Preview(name = "3 of 7, step challenge in progress", heightDp = 1500)
@Composable
private fun PreviewInProgress() = Preview(
    previewState(3).let { s ->
        s.copy(
            challenges = s.challenges.map { if (it.number == 4) it.copy(status = ChallengeStatus.IN_PROGRESS) else it },
            progress = ChallengeProgress.Steps(6, 10),
        )
    },
)

@Preview(name = "Ready to unlock", heightDp = 1500)
@Composable
private fun PreviewReady() = Preview(previewState(7, password = "852034"))

@Preview(name = "Wrong password", heightDp = 1500)
@Composable
private fun PreviewError() = Preview(previewState(7, error = "Incorrect password. Check the current conditions and try again."))

@Preview(name = "Small phone", widthDp = 320, heightDp = 640)
@Composable
private fun PreviewSmall() = Preview(previewState(2))
