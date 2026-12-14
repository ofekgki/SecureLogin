package com.example.securelogin.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FrontHand
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.securelogin.domain.model.ChallengeDifficulty
import com.example.securelogin.domain.model.ChallengeProgress
import com.example.securelogin.domain.model.ChallengeStatus
import com.example.securelogin.domain.model.ChallengeType
import com.example.securelogin.domain.model.SecurityChallenge
import com.example.securelogin.ui.theme.VaultColors
import kotlin.math.roundToInt

val ChallengeType.icon: ImageVector
    get() = when (this) {
        ChallengeType.SILENT_MODE -> Icons.Rounded.Vibration
        ChallengeType.LIGHT_CHECK -> Icons.Rounded.BrightnessHigh
        ChallengeType.PROXIMITY_LOCK -> Icons.Rounded.Sensors
        ChallengeType.STEP_CHALLENGE -> Icons.AutoMirrored.Rounded.DirectionsWalk
        ChallengeType.ROTATION -> Icons.Rounded.ScreenRotation
        ChallengeType.FINGER_RECOGNITION -> Icons.Rounded.FrontHand
        ChallengeType.COLOR_SEQUENCE -> Icons.Rounded.Palette
    }

/** One-line summary of partial progress, shown on the list row for a paused challenge. */
fun ChallengeProgress.summary(): String? = when (this) {
    is ChallengeProgress.Ringer -> "Current mode: ${mode.label}"
    is ChallengeProgress.Brightness -> "Current brightness: $percent%"
    is ChallengeProgress.Steps -> "$count / $target steps"
    is ChallengeProgress.Rotation -> "Movement ${stage.ordinal + 1} of 3"
    is ChallengeProgress.Colors -> "$verified of 3 colors verified"
    is ChallengeProgress.Proximity, is ChallengeProgress.Fingers -> null
}

@Composable
fun DifficultyChip(difficulty: ChallengeDifficulty, modifier: Modifier = Modifier) {
    val color = when (difficulty) {
        ChallengeDifficulty.EASY -> VaultColors.EmeraldBright
        ChallengeDifficulty.MEDIUM -> Color(0xFFFBBF24)
        ChallengeDifficulty.HARD -> Color(0xFFF87171)
    }
    Text(
        difficulty.label.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

// ---------------------------------------------------------------- challenge row

/**
 * A row in the challenge list. Locked rows reveal nothing but their number.
 * [onClick] is only wired up for AVAILABLE / IN_PROGRESS rows.
 */
@Composable
fun SecurityChallengeRow(
    challenge: SecurityChallenge,
    instruction: String,
    progressSummary: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val status = challenge.status
    val locked = status == ChallengeStatus.LOCKED
    val interactive = status == ChallengeStatus.AVAILABLE || status == ChallengeStatus.IN_PROGRESS
    val tint by animateColorAsState(status.color, tween(450), label = "tint")
    val border by animateColorAsState(
        if (locked) VaultColors.Border else status.color.copy(alpha = 0.4f), tween(450), label = "border",
    )

    VaultCard(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .then(if (interactive) Modifier.clickable(onClick = onClick) else Modifier),
        borderColor = border,
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(tint.copy(alpha = if (locked) 0.08f else 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(locked, label = "rowIcon") { isLocked ->
                    Icon(
                        if (isLocked) Icons.Rounded.Lock else challenge.type.icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (locked) "Challenge " + challenge.number.toString().padStart(2, '0') else challenge.type.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (locked) VaultColors.TextMuted else VaultColors.TextPrimary,
                    )
                    if (!locked) {
                        Spacer(Modifier.width(8.dp))
                        DifficultyChip(challenge.type.difficulty)
                    }
                }
                Spacer(Modifier.height(2.dp))
                val subtitle = when (status) {
                    ChallengeStatus.LOCKED -> "Locked"
                    ChallengeStatus.COMPLETED -> "Verified"
                    else -> instruction
                }
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = VaultColors.TextSecondary)
                if (interactive) {
                    Spacer(Modifier.height(4.dp))
                    val label = when {
                        status == ChallengeStatus.AVAILABLE -> "Ready to start"
                        progressSummary != null -> "In progress · $progressSummary"
                        else -> "In progress · tap to resume"
                    }
                    Text(label, style = MaterialTheme.typography.labelSmall, color = VaultColors.BlueBright)
                } else if (status == ChallengeStatus.COMPLETED) {
                    Spacer(Modifier.height(4.dp))
                    Text("Completed", style = MaterialTheme.typography.labelSmall, color = VaultColors.EmeraldBright)
                }
            }
            Spacer(Modifier.width(12.dp))
            StatusIndicator(status)
        }
    }
}

@Composable
private fun StatusIndicator(status: ChallengeStatus) {
    AnimatedContent(
        targetState = status,
        transitionSpec = {
            (fadeIn(tween(250)) + scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy), initialScale = 0.3f)) togetherWith
                fadeOut(tween(150))
        },
        label = "status",
    ) { s ->
        when (s) {
            ChallengeStatus.COMPLETED ->
                Icon(Icons.Rounded.CheckCircle, "Completed", tint = VaultColors.Emerald, modifier = Modifier.size(26.dp))
            ChallengeStatus.LOCKED ->
                Icon(Icons.Rounded.Lock, "Locked", tint = VaultColors.TextMuted, modifier = Modifier.size(18.dp))
            else ->
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Open", tint = VaultColors.BlueBright, modifier = Modifier.size(26.dp))
        }
    }
}

// ---------------------------------------------------------------- password

const val PASSWORD_INSTRUCTION =
    "Combine your current battery percentage with the current time in 24-hour format, without spaces or separators."

/**
 * Locked until all challenges are done. [shakeKey] changes on every failed attempt
 * and triggers a short horizontal shake.
 */
@Composable
fun DynamicPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    locked: Boolean,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    errorMessage: String? = null,
    shakeKey: Int = 0,
) {
    var visible by rememberSaveable { mutableStateOf(false) }
    val isError = errorMessage != null
    val shake = remember { Animatable(0f) }
    LaunchedEffect(shakeKey) {
        if (shakeKey == 0) return@LaunchedEffect
        for (x in listOf(14f, -12f, 9f, -6f, 3f, 0f)) shake.animateTo(x, tween(45))
    }

    VaultCard(
        modifier.offset { IntOffset(shake.value.dp.roundToPx(), 0) },
        borderColor = if (isError) VaultColors.Danger.copy(alpha = 0.4f) else VaultColors.Border,
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (locked) Icons.Rounded.Lock else Icons.Rounded.Key,
                    contentDescription = null,
                    tint = if (locked) VaultColors.TextMuted else VaultColors.Emerald,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("Dynamic Password", style = MaterialTheme.typography.titleMedium, color = VaultColors.TextPrimary)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                if (locked) "Complete all seven challenges to unlock the final condition."
                else "Enter the password based on the current device conditions.",
                style = MaterialTheme.typography.bodySmall,
                color = VaultColors.TextSecondary,
            )
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                enabled = !locked,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                isError = isError,
                placeholder = { Text(if (locked) "Locked" else "Enter password", color = VaultColors.TextMuted) },
                leadingIcon = { Icon(Icons.Rounded.Password, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { visible = !visible }, enabled = !locked) {
                        Icon(
                            if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (visible) "Hide password" else "Show password",
                        )
                    }
                },
                supportingText = errorMessage?.let { { Text(it) } },
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onDone() }),
                shape = MaterialTheme.shapes.small,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VaultColors.Emerald,
                    unfocusedBorderColor = VaultColors.Border,
                    disabledBorderColor = VaultColors.Border.copy(alpha = 0.6f),
                    errorBorderColor = VaultColors.Danger,
                    focusedContainerColor = VaultColors.Background,
                    unfocusedContainerColor = VaultColors.Background,
                    disabledContainerColor = VaultColors.Background.copy(alpha = 0.6f),
                    errorContainerColor = VaultColors.Background,
                    focusedLeadingIconColor = VaultColors.Emerald,
                    unfocusedLeadingIconColor = VaultColors.TextMuted,
                    disabledLeadingIconColor = VaultColors.TextMuted.copy(alpha = 0.5f),
                    focusedTrailingIconColor = VaultColors.TextSecondary,
                    unfocusedTrailingIconColor = VaultColors.TextMuted,
                    cursorColor = VaultColors.Emerald,
                ),
            )
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .background(VaultColors.SurfaceRaised)
                    .padding(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = VaultColors.TextMuted, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (locked) "The password instruction is revealed once every challenge is verified."
                    else PASSWORD_INSTRUCTION,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (locked) VaultColors.TextMuted else VaultColors.TextSecondary,
                )
            }
        }
    }
}
