package com.example.securelogin.ui.screens.success

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.securelogin.ui.components.VaultCard
import com.example.securelogin.ui.theme.SecretVaultTheme
import com.example.securelogin.ui.theme.VaultColors

@Composable
fun SuccessScreen(sessionDurationMs: Long, challengeCount: Int, onLogout: () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(VaultColors.BackgroundAlt, VaultColors.Background))),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedVisibility(shown, enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy), initialScale = 0.3f) + fadeIn()) {
                Box(
                    Modifier
                        .size(140.dp)
                        .background(Brush.radialGradient(listOf(VaultColors.Emerald.copy(alpha = 0.3f), Color.Transparent)), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(88.dp)
                            .clip(CircleShape)
                            .background(VaultColors.Emerald.copy(alpha = 0.15f))
                            .border(2.dp, VaultColors.Emerald, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.LockOpen, null, tint = VaultColors.Emerald, modifier = Modifier.size(42.dp)) }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("Access Granted", style = MaterialTheme.typography.headlineMedium, color = VaultColors.TextPrimary)
            Spacer(Modifier.height(6.dp))
            Text(
                "Authentication completed successfully",
                style = MaterialTheme.typography.bodyMedium, color = VaultColors.TextSecondary, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(32.dp))

            AnimatedVisibility(shown, enter = fadeIn(tween(500, 250)) + slideInVertically(tween(500, 250)) { it / 4 }) {
                VaultCard {
                    Column(Modifier.padding(20.dp)) {
                        SummaryRow(Icons.Rounded.VerifiedUser, "Security challenges", "$challengeCount / $challengeCount")
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            repeat(challengeCount) {
                                Box(
                                    Modifier.weight(1f).height(28.dp).clip(MaterialTheme.shapes.small)
                                        .background(VaultColors.Emerald.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center,
                                ) { Icon(Icons.Rounded.Check, null, tint = VaultColors.Emerald, modifier = Modifier.size(16.dp)) }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        SummaryRow(Icons.Rounded.Key, "Dynamic password", "Verified")
                        Spacer(Modifier.height(16.dp))
                        SummaryRow(Icons.Rounded.Timer, "Session duration", formatDuration(sessionDurationMs))
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
            Button(
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(containerColor = VaultColors.SurfaceRaised, contentColor = VaultColors.TextPrimary),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text("Logout", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun SummaryRow(icon: ImageVector, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = VaultColors.Emerald, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = VaultColors.TextSecondary, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.titleSmall, color = VaultColors.TextPrimary)
    }
}

internal fun formatDuration(ms: Long): String {
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return when {
        h > 0 -> "${h}h ${m}m ${s}s"
        m > 0 -> "${m}m ${s}s"
        else -> "${s}s"
    }
}

@Preview(heightDp = 900)
@Composable
private fun PreviewSuccess() = SecretVaultTheme { SuccessScreen(254_000, 7) {} }
