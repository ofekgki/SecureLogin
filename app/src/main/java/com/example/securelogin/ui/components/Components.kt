package com.example.securelogin.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.securelogin.domain.model.ChallengeStatus
import com.example.securelogin.domain.model.SecurityChallenge
import com.example.securelogin.ui.theme.VaultColors

// ---------------------------------------------------------------- shared bits

val ChallengeStatus.color: Color
    get() = when (this) {
        ChallengeStatus.COMPLETED -> VaultColors.Emerald
        ChallengeStatus.AVAILABLE, ChallengeStatus.IN_PROGRESS -> VaultColors.Blue
        ChallengeStatus.LOCKED -> VaultColors.Pending
    }

/** Rounded, softly bordered card used by every section. */
@Composable
fun VaultCard(
    modifier: Modifier = Modifier,
    borderColor: Color = VaultColors.Border,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, MaterialTheme.shapes.medium),
        shape = MaterialTheme.shapes.medium,
        color = VaultColors.Surface,
        content = content,
    )
}

/** Small uppercase label above a section. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = VaultColors.TextMuted,
        modifier = modifier.padding(start = 4.dp, bottom = 10.dp),
    )
}

// ---------------------------------------------------------------- header

@Composable
fun VaultHeader(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .background(
                    Brush.radialGradient(listOf(VaultColors.Emerald.copy(alpha = 0.22f), Color.Transparent)),
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(Brush.linearGradient(listOf(VaultColors.SurfaceRaised, VaultColors.Surface)))
                    .border(1.dp, VaultColors.Emerald.copy(alpha = 0.35f), MaterialTheme.shapes.large),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = VaultColors.Emerald, modifier = Modifier.size(32.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Secret Vault", style = MaterialTheme.typography.headlineMedium, color = VaultColors.TextPrimary)
        Spacer(Modifier.height(6.dp))
        Text(
            "Complete all security challenges to unlock access.",
            style = MaterialTheme.typography.bodyMedium,
            color = VaultColors.TextSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

// ---------------------------------------------------------------- progress

@Composable
fun SecurityProgress(completed: Int, total: Int, modifier: Modifier = Modifier) {
    val fraction = if (total == 0) 0f else completed.toFloat() / total
    // Start from 0 so the bar fills in on first show; previews render the final state directly.
    var started by remember { mutableStateOf(false) }
    val inPreview = LocalInspectionMode.current
    LaunchedEffect(Unit) { started = true }
    val animated by animateFloatAsState(
        targetValue = if (started || inPreview) fraction else 0f,
        animationSpec = tween(900, easing = FastOutSlowInEasing),
        label = "progress",
    )
    val done = completed == total && total > 0

    VaultCard(modifier) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text("Security Progress", style = MaterialTheme.typography.titleMedium, color = VaultColors.TextPrimary)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "$completed of $total challenges completed",
                        style = MaterialTheme.typography.bodySmall,
                        color = VaultColors.TextSecondary,
                    )
                }
                Text(
                    "${(animated * 100).toInt()}%",
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (done) VaultColors.EmeraldBright else VaultColors.TextPrimary,
                )
            }
            Spacer(Modifier.height(16.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(VaultColors.Border),
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(animated)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(VaultColors.EmeraldDeep, VaultColors.EmeraldBright))),
                )
            }
        }
    }
}



// ---------------------------------------------------------------- button

@Composable
fun UnlockButton(enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(58.dp),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(
            containerColor = VaultColors.Emerald,
            contentColor = Color(0xFF032118),
            disabledContainerColor = VaultColors.SurfaceRaised,
            disabledContentColor = VaultColors.TextMuted,
        ),
    ) {
        AnimatedContent(enabled, label = "lockIcon") { on ->
            Icon(if (on) Icons.Rounded.LockOpen else Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text("Unlock Vault", style = MaterialTheme.typography.labelLarge)
    }
}

// ---------------------------------------------------------------- footer

@Composable
fun SecurityFooter(version: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = VaultColors.TextMuted, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                "Multi-Condition Authentication",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = VaultColors.TextMuted,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(version, style = MaterialTheme.typography.labelSmall, color = VaultColors.TextMuted.copy(alpha = 0.6f))
    }
}
