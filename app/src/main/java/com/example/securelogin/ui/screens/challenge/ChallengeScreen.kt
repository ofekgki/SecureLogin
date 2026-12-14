package com.example.securelogin.ui.screens.challenge

import com.example.securelogin.domain.model.PaletteColor
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.securelogin.data.camera.HandFrame
import com.example.securelogin.domain.model.AuthenticationUiState
import com.example.securelogin.domain.model.ChallengeProgress
import com.example.securelogin.domain.model.ChallengeStatus
import com.example.securelogin.domain.model.ChallengeType
import com.example.securelogin.domain.model.ColorReading
import com.example.securelogin.domain.model.RingerState
import com.example.securelogin.domain.model.RotationStage
import com.example.securelogin.ui.components.DifficultyChip
import com.example.securelogin.ui.components.PermissionDialogs
import com.example.securelogin.ui.components.rememberPermissionGate
import com.example.securelogin.ui.components.VaultCard
import com.example.securelogin.ui.components.icon
import com.example.securelogin.ui.theme.SecretVaultTheme
import com.example.securelogin.ui.theme.VaultColors
import com.example.securelogin.viewmodel.AuthenticationViewModel
import java.util.Locale
import kotlin.math.abs

/**
 * Dedicated screen for the active challenge. It tells the ViewModel when it is resumed / paused
 * so sensors and camera analysis only run while the user is actually looking at it.
 */
@Composable
fun ChallengeScreen(
    state: AuthenticationUiState,
    onCancel: () -> Unit,
    onResume: () -> Unit,
    onPause: (ChallengeType) -> Unit,
    onHandFrame: (HandFrame) -> Unit,
    onColorFrame: (ColorReading) -> Unit,
    onCameraError: (String) -> Unit,
) {
    // Keep the last type so the exit animation still has something to draw.
    var type by remember { mutableStateOf(state.activeChallenge ?: ChallengeType.SILENT_MODE) }
    state.activeChallenge?.let { type = it }

    var denied by remember(type) { mutableStateOf(false) }
    var granted by remember(type) { mutableStateOf<Boolean?>(null) } // null = not checked since composition
    val gate = rememberPermissionGate(AuthenticationViewModel.requiredPermission(type)) { ok ->
        granted = ok
        denied = !ok
    }
    val hasPermission = granted ?: gate.isGranted()
    // Requested only when the challenge that needs it is opened: system dialog → explanation → Settings.
    LaunchedEffect(type) { if (!gate.isGranted()) gate.request() }
    val (what, why) = permissionText(type)
    PermissionDialogs(gate, what, why)

    LifecycleResumeEffect(type, hasPermission) {
        val ok = gate.isGranted() // may have changed in system settings
        granted = ok
        if (ok) onResume()
        onPauseOrDispose { onPause(type) }
    }
    BackHandler(onBack = onCancel)

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(VaultColors.BackgroundAlt, VaultColors.Background))),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            TopBar(type, onCancel)
            Spacer(Modifier.height(8.dp))

            if (!hasPermission) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    ChallengeHeader(type, state.instructionFor(type))
                    Spacer(Modifier.height(20.dp))
                    PermissionCard(what, why, denied, onRequest = gate::request)
                }
            } else if (type.usesCamera) {
                Column(Modifier.weight(1f)) {
                    when (type) {
                        ChallengeType.FINGER_RECOGNITION -> FingerChallengeBody(state, onHandFrame, onCameraError)
                        else -> ColorChallengeBody(state, onColorFrame, onCameraError)
                    }
                }
            } else {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    ChallengeHeader(type, state.instructionFor(type))
                    Spacer(Modifier.height(20.dp))
                    SensorChallengeBody(type, state.progress)
                }
            }

            state.issue?.let {
                Spacer(Modifier.height(12.dp))
                IssueCard(it)
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = MaterialTheme.shapes.medium,
            ) { Text("Cancel", color = VaultColors.TextSecondary) }
        }

        AnimatedVisibility(state.justCompleted, enter = fadeIn(), exit = fadeOut()) { CompletionOverlay() }
    }
}

// ---------------------------------------------------------------- shared pieces

@Composable
private fun TopBar(type: ChallengeType, onCancel: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onCancel) { Icon(Icons.Rounded.Close, "Cancel challenge", tint = VaultColors.TextSecondary) }
        Spacer(Modifier.width(4.dp))
        Text(
            "CHALLENGE " + (type.ordinal + 1).toString().padStart(2, '0') + " OF 07",
            style = MaterialTheme.typography.labelMedium,
            color = VaultColors.TextMuted,
            modifier = Modifier.weight(1f),
        )
        DifficultyChip(type.difficulty)
    }
}

@Composable
fun ChallengeHeader(type: ChallengeType, instruction: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(64.dp)
                .clip(MaterialTheme.shapes.large)
                .background(VaultColors.Blue.copy(alpha = 0.14f))
                .border(1.dp, VaultColors.Blue.copy(alpha = 0.4f), MaterialTheme.shapes.large),
            contentAlignment = Alignment.Center,
        ) { Icon(type.icon, null, tint = VaultColors.BlueBright, modifier = Modifier.size(30.dp)) }
        Spacer(Modifier.height(12.dp))
        Text(type.title, style = MaterialTheme.typography.headlineMedium, color = VaultColors.TextPrimary)
        Spacer(Modifier.height(6.dp))
        Text(instruction, style = MaterialTheme.typography.bodyMedium, color = VaultColors.TextSecondary, textAlign = TextAlign.Center)
    }
}

@Composable
private fun IssueCard(message: String) {
    VaultCard(borderColor = VaultColors.Danger.copy(alpha = 0.5f)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Rounded.Warning, null, tint = VaultColors.Danger, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(message, style = MaterialTheme.typography.bodySmall, color = VaultColors.TextPrimary)
        }
    }
}

private fun permissionText(type: ChallengeType): Pair<String, String> =
    if (type.usesCamera) {
        "Camera" to if (type == ChallengeType.FINGER_RECOGNITION) {
            "The front camera is needed to count the fingers you show."
        } else {
            "The rear camera is needed to recognize the colors you present."
        }
    } else {
        "Physical activity" to "Android requires this permission to read the step detector that counts your 10 steps."
    }

@Composable
private fun PermissionCard(what: String, why: String, denied: Boolean, onRequest: () -> Unit) {
    VaultCard(borderColor = VaultColors.Danger.copy(alpha = 0.4f)) {
        Column(Modifier.padding(20.dp)) {
            Text("$what permission required", style = MaterialTheme.typography.titleMedium, color = VaultColors.TextPrimary)
            Spacer(Modifier.height(6.dp))
            Text(
                "$why Everything is processed on this device and nothing is stored or uploaded." +
                    if (denied) "\n\nPermission was denied. This challenge cannot be completed without it." else "",
                style = MaterialTheme.typography.bodySmall,
                color = VaultColors.TextSecondary,
            )
            Spacer(Modifier.height(16.dp))
            Button(onClick = onRequest, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(containerColor = VaultColors.Blue, contentColor = Color.White)) {
                Text("Grant permission")
            }
        }
    }
}

@Composable
private fun CompletionOverlay() {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    Box(
        Modifier.fillMaxSize().background(VaultColors.Background.copy(alpha = 0.88f)),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(shown, enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy), initialScale = 0.4f) + fadeIn()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.CheckCircle, null, tint = VaultColors.Emerald, modifier = Modifier.size(96.dp))
                Spacer(Modifier.height(12.dp))
                Text("Challenge complete", style = MaterialTheme.typography.headlineMedium, color = VaultColors.TextPrimary)
            }
        }
    }
}

@Composable
fun StatusLine(text: String, color: Color = VaultColors.TextSecondary) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
    }
}

@Composable
fun ProgressBar(fraction: Float, modifier: Modifier = Modifier, color: Color = VaultColors.Blue) {
    LinearProgressIndicator(
        progress = { fraction },
        modifier = modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
        color = color,
        trackColor = VaultColors.Border,
        strokeCap = StrokeCap.Round,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}

@Composable
private fun BodyCard(content: @Composable ColumnScope.() -> Unit) {
    VaultCard {
        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, content = content)
    }
}

@Composable
private fun SettingsShortcut(label: String, action: String) {
    val context = LocalContext.current
    TextButton(onClick = { runCatching { context.startActivity(Intent(action)) } }) {
        Icon(Icons.Rounded.Settings, null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label)
    }
}

// ---------------------------------------------------------------- sensor bodies

@Composable
private fun SensorChallengeBody(type: ChallengeType, progress: ChallengeProgress?) {
    when (type) {
        ChallengeType.SILENT_MODE -> SilentModeBody(progress as? ChallengeProgress.Ringer)
        ChallengeType.LIGHT_CHECK -> BrightnessBody(progress as? ChallengeProgress.Brightness)
        ChallengeType.PROXIMITY_LOCK -> ProximityBody(progress as? ChallengeProgress.Proximity)
        ChallengeType.STEP_CHALLENGE -> StepsBody(progress as? ChallengeProgress.Steps)
        ChallengeType.ROTATION -> RotationBody(progress as? ChallengeProgress.Rotation)
        else -> Unit
    }
}

@Composable
private fun SilentModeBody(p: ChallengeProgress.Ringer?) = BodyCard {
    Text("CURRENT MODE", style = MaterialTheme.typography.labelMedium, color = VaultColors.TextMuted)
    Spacer(Modifier.height(8.dp))
    val mode = p?.mode
    Text(
        mode?.label ?: "Reading…",
        fontSize = 34.sp,
        style = MaterialTheme.typography.headlineMedium,
        color = if (mode == RingerState.VIBRATE) VaultColors.Emerald else VaultColors.TextPrimary,
    )
    Spacer(Modifier.height(12.dp))
    StatusLine("Waiting for vibration mode…", VaultColors.BlueBright)
    Spacer(Modifier.height(8.dp))
    SettingsShortcut("Open sound settings", Settings.ACTION_SOUND_SETTINGS)
}

@Composable
private fun BrightnessBody(p: ChallengeProgress.Brightness?) = BodyCard {
    Text("SCREEN BRIGHTNESS", style = MaterialTheme.typography.labelMedium, color = VaultColors.TextMuted)
    Spacer(Modifier.height(8.dp))
    val percent = p?.percent ?: 0
    Text("$percent%", fontSize = 44.sp, style = MaterialTheme.typography.headlineMedium,
        color = if (percent > 80) VaultColors.Emerald else VaultColors.TextPrimary)
    Spacer(Modifier.height(16.dp))
    Box(Modifier.fillMaxWidth()) {
        ProgressBar(percent / 100f)
        // 80% threshold marker
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(0.8f))
            Box(Modifier.width(2.dp).height(8.dp).background(VaultColors.TextPrimary))
            Spacer(Modifier.weight(0.2f))
        }
    }
    Spacer(Modifier.height(6.dp))
    Text("Target: above 80%", style = MaterialTheme.typography.labelSmall, color = VaultColors.TextMuted)
    if (p?.automatic == true) {
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.Top) {
            Icon(Icons.Rounded.Info, null, tint = Color(0xFFFBBF24), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                "Adaptive brightness is on, so the stored level may not match what you see. " +
                    "Turn it off and drag the slider up for a reliable reading.",
                style = MaterialTheme.typography.bodySmall, color = VaultColors.TextSecondary,
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    SettingsShortcut("Open display settings", Settings.ACTION_DISPLAY_SETTINGS)
}

@Composable
private fun ProximityBody(p: ChallengeProgress.Proximity?) = BodyCard {
    val fraction = p?.fraction ?: 0f
    val covered = p?.covered == true
    Box(contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { fraction },
            modifier = Modifier.size(170.dp),
            color = VaultColors.Blue,
            trackColor = VaultColors.Border,
            strokeWidth = 10.dp,
            strokeCap = StrokeCap.Round,
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (covered) String.format(Locale.ROOT, "%.1f s", 3f * (1f - fraction)) else "3.0 s",
                fontSize = 32.sp, style = MaterialTheme.typography.headlineMedium, color = VaultColors.TextPrimary,
            )
            Text(if (covered) "Hold still" else "remaining", style = MaterialTheme.typography.bodySmall, color = VaultColors.TextSecondary)
        }
    }
    Spacer(Modifier.height(16.dp))
    StatusLine(if (covered) "Sensor covered" else "Sensor uncovered", if (covered) VaultColors.BlueBright else VaultColors.TextMuted)
    Spacer(Modifier.height(8.dp))
    Text(
        "The proximity sensor is usually next to the earpiece at the top of the screen. Lifting your hand resets the countdown.",
        style = MaterialTheme.typography.bodySmall, color = VaultColors.TextMuted, textAlign = TextAlign.Center,
    )
}

@Composable
private fun StepsBody(p: ChallengeProgress.Steps?) = BodyCard {
    val count = p?.count ?: 0
    val target = p?.target ?: 10
    Text("$count / $target", fontSize = 44.sp, style = MaterialTheme.typography.headlineMedium, color = VaultColors.TextPrimary)
    Text("Steps", style = MaterialTheme.typography.bodyMedium, color = VaultColors.TextSecondary)
    Spacer(Modifier.height(16.dp))
    ProgressBar(count / target.toFloat())
    Spacer(Modifier.height(12.dp))
    Text(
        "Only steps taken while this screen is open are counted. Step detection can lag by a few seconds.",
        style = MaterialTheme.typography.bodySmall, color = VaultColors.TextMuted, textAlign = TextAlign.Center,
    )
}

@Composable
private fun RotationBody(p: ChallengeProgress.Rotation?) = BodyCard {
    val stage = p?.stage ?: RotationStage.TILT_RIGHT
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        listOf("Right", "Left", "Center").forEachIndexed { i, label ->
            val done = stage.ordinal > i
            val current = stage.ordinal == i
            val color = when { done -> VaultColors.Emerald; current -> VaultColors.Blue; else -> VaultColors.Pending }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(color))
                Spacer(Modifier.height(6.dp))
                Text("${i + 1}. $label", style = MaterialTheme.typography.labelSmall, color = color)
            }
        }
    }
    Spacer(Modifier.height(20.dp))
    TiltIllustration(stage)
    Spacer(Modifier.height(16.dp))
    Text(stage.instruction, style = MaterialTheme.typography.titleMedium, color = VaultColors.TextPrimary, textAlign = TextAlign.Center)
    Spacer(Modifier.height(6.dp))
    val tilt = p?.tiltDegrees ?: 0f
    val side = when { tilt > 2f -> "right"; tilt < -2f -> "left"; else -> "upright" }
    Text(
        if (side == "upright") "Current tilt: 0° (upright)" else "Current tilt: ${abs(tilt).toInt()}° $side",
        style = MaterialTheme.typography.bodySmall, color = VaultColors.TextSecondary,
    )
}

// ---------------------------------------------------------------- previews

private fun previewState(type: ChallengeType, progress: ChallengeProgress?) = AuthenticationUiState(
    challenges = ChallengeType.entries.map {
        com.example.securelogin.domain.model.SecurityChallenge(
            it, if (it == type) ChallengeStatus.IN_PROGRESS else ChallengeStatus.LOCKED,
        )
    },
    fingerTarget = 3,
    colorSequence = listOf(PaletteColor.RED, PaletteColor.BLUE, PaletteColor.YELLOW),
    activeChallenge = type,
    progress = progress,
)

@Composable
private fun PreviewOf(state: AuthenticationUiState) = SecretVaultTheme {
    ChallengeScreen(state, {}, {}, {}, {}, {}, {})
}

@Preview(name = "Proximity", heightDp = 800)
@Composable
private fun PreviewProximity() = PreviewOf(previewState(ChallengeType.PROXIMITY_LOCK, ChallengeProgress.Proximity(true, 0.45f)))

@Preview(name = "Brightness (auto)", heightDp = 800)
@Composable
private fun PreviewBrightness() = PreviewOf(previewState(ChallengeType.LIGHT_CHECK, ChallengeProgress.Brightness(62, true)))

@Preview(name = "Rotation", heightDp = 800)
@Composable
private fun PreviewRotation() = PreviewOf(previewState(ChallengeType.ROTATION, ChallengeProgress.Rotation(RotationStage.TILT_LEFT, 12f)))

@Preview(name = "Missing sensor", heightDp = 800)
@Composable
private fun PreviewIssue() = PreviewOf(
    previewState(ChallengeType.PROXIMITY_LOCK, ChallengeProgress.Proximity(false, 0f))
        .copy(issue = "This device has no proximity sensor, so this challenge cannot be completed here."),
)
