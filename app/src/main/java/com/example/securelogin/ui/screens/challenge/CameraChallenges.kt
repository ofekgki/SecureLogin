package com.example.securelogin.ui.screens.challenge

import android.content.Context
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.securelogin.data.camera.ColorRecognitionAnalyzer
import com.example.securelogin.data.camera.HandFrame
import com.example.securelogin.data.camera.HandRecognitionAnalyzer
import com.example.securelogin.domain.model.AuthenticationUiState
import com.example.securelogin.domain.model.ChallengeProgress
import com.example.securelogin.domain.model.RotationStage
import com.example.securelogin.domain.model.ColorReading
import com.example.securelogin.domain.model.PaletteColor
import com.example.securelogin.ui.components.VaultCard
import com.example.securelogin.ui.theme.VaultColors
import java.io.Closeable
import java.util.concurrent.Executor
import java.util.concurrent.Executors

// ---------------------------------------------------------------- camera

/**
 * Binds a preview + analysis use case to the current lifecycle (CameraX stops on pause).
 * On dispose the camera is unbound, the analyzer closed and its thread shut down.
 * [createAnalyzer] gets a main-thread executor to deliver its results on.
 */
@Composable
fun CameraPreview(
    lensFacing: Int,
    createAnalyzer: (Context, Executor) -> ImageAnalysis.Analyzer,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnError by rememberUpdatedState(onError)
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    AndroidView(factory = { previewView }, modifier = modifier)

    DisposableEffect(lensFacing, lifecycleOwner) {
        val main = ContextCompat.getMainExecutor(context)
        val analysisThread = Executors.newSingleThreadExecutor()
        val analyzer = createAnalyzer(context, main)
        var provider: ProcessCameraProvider? = null
        var disposed = false
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (disposed) return@addListener
            try {
                val cameraProvider = future.get().also { provider = it }
                val selector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
                if (!cameraProvider.hasCamera(selector)) {
                    val which = if (lensFacing == CameraSelector.LENS_FACING_FRONT) "front" else "rear"
                    currentOnError("This device has no $which camera, so this challenge cannot be completed here.")
                    return@addListener
                }
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(
                        ResolutionSelector.Builder().setResolutionStrategy(
                            ResolutionStrategy(Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
                        ).build(),
                    )
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build()
                    .also { it.setAnalyzer(analysisThread, analyzer) }
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
            } catch (e: Exception) {
                currentOnError("The camera could not be started. Close other apps using the camera and try again.")
            }
        }, main)

        onDispose {
            disposed = true
            provider?.unbindAll()
            // Close on the analysis thread so it never races a frame still being processed.
            analysisThread.execute { (analyzer as? Closeable)?.close() }
            analysisThread.shutdown()
        }
    }
}

@Composable
private fun CameraFrame(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(Color.Black)
            .border(1.dp, VaultColors.Border, MaterialTheme.shapes.large),
    ) { content() }
}

@Composable
private fun InfoCard(content: @Composable ColumnScope.() -> Unit) {
    VaultCard { Column(Modifier.padding(16.dp), content = content) }
}

@Composable
private fun Metric(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = VaultColors.TextMuted)
        Text(value, fontSize = 30.sp, style = MaterialTheme.typography.headlineMedium, color = color)
    }
}

// ---------------------------------------------------------------- finger recognition

@Composable
fun ColumnScope.FingerChallengeBody(
    state: AuthenticationUiState,
    onHandFrame: (HandFrame) -> Unit,
    onError: (String) -> Unit,
) {
    val p = state.progress as? ChallengeProgress.Fingers
    val target = state.fingerTarget
    val currentOnFrame by rememberUpdatedState(onHandFrame)
    val currentOnError by rememberUpdatedState(onError)

    CameraFrame(Modifier.weight(1f)) {
        CameraPreview(
            lensFacing = CameraSelector.LENS_FACING_FRONT,
            createAnalyzer = { ctx, main ->
                HandRecognitionAnalyzer(
                    ctx,
                    onResult = { frame -> main.execute { currentOnFrame(frame) } },
                    onError = { msg -> main.execute { currentOnError(msg) } },
                )
            },
            onError = onError,
            modifier = Modifier.fillMaxSize(),
        )
        Text(
            "Show $target finger${if (target == 1) "" else "s"}",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(12.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
    Spacer(Modifier.height(12.dp))
    InfoCard {
        Row(Modifier.fillMaxWidth()) {
            Metric("Required", "$target", VaultColors.BlueBright, Modifier.weight(1f))
            val detected = p?.detected
            Metric(
                "Detected",
                detected?.toString() ?: "–",
                if (detected == target && p.handCount == 1) VaultColors.Emerald else VaultColors.TextPrimary,
                Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(12.dp))
        val guidance = when {
            p == null || p.handCount == 0 -> "Hold one hand up inside the frame, palm facing the camera."
            p.handCount > 1 -> "Only one hand, please."
            p.detected != target -> "Adjust your fingers to show exactly $target."
            else -> "Hold steady…"
        }
        StatusLine(guidance, if (p?.handCount == 1 && p.detected == target) VaultColors.Emerald else VaultColors.TextSecondary)
        Spacer(Modifier.height(10.dp))
        ProgressBar(p?.fraction ?: 0f, color = VaultColors.Emerald)
    }
}

// ---------------------------------------------------------------- color sequence

/** Swatch for text, bars and outlines on the dark theme (black would be invisible). */
val PaletteColor.accent: Color
    get() = if (this == PaletteColor.BLACK) Color(0xFF6B7280) else swatch

val PaletteColor.swatch: Color
    get() = when (this) {
        PaletteColor.RED -> Color(0xFFEF4444)
        PaletteColor.ORANGE -> Color(0xFFF97316)
        PaletteColor.YELLOW -> Color(0xFFFACC15)
        PaletteColor.GREEN -> Color(0xFF22C55E)
        PaletteColor.CYAN -> Color(0xFF22D3EE)
        PaletteColor.BLUE -> Color(0xFF3B82F6)
        PaletteColor.PURPLE -> Color(0xFFA855F7)
        PaletteColor.PINK -> Color(0xFFEC4899)
        PaletteColor.BROWN -> Color(0xFF92400E)
        PaletteColor.WHITE -> Color(0xFFF8FAFC)
        PaletteColor.GRAY -> Color(0xFF9CA3AF)
        PaletteColor.BLACK -> Color(0xFF111111)
    }

/** All nameable colors; the one detected is highlighted, the ones in the sequence are emphasized. */
@Composable
private fun PaletteLegend(detected: PaletteColor?, sequence: List<PaletteColor>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PaletteColor.entries.chunked(6).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { c ->
                    val active = c == detected
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(MaterialTheme.shapes.small)
                            .background(if (active) VaultColors.Blue.copy(alpha = 0.18f) else Color.Transparent)
                            .border(1.dp, if (active) VaultColors.Blue else Color.Transparent, MaterialTheme.shapes.small)
                            .padding(vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(c.swatch)
                                .border(1.dp, VaultColors.Border, CircleShape),
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            c.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                active -> VaultColors.TextPrimary
                                c in sequence -> VaultColors.TextSecondary
                                else -> VaultColors.TextMuted
                            },
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ColumnScope.ColorChallengeBody(
    state: AuthenticationUiState,
    onColorFrame: (ColorReading) -> Unit,
    onError: (String) -> Unit,
) {
    val p = state.progress as? ChallengeProgress.Colors
    val verified = p?.verified ?: 0
    val sequence = state.colorSequence
    val currentTarget = sequence.getOrNull(verified)
    val currentOnFrame by rememberUpdatedState(onColorFrame)

    CameraFrame(Modifier.weight(1f)) {
        CameraPreview(
            lensFacing = CameraSelector.LENS_FACING_BACK,
            createAnalyzer = { _, main -> ColorRecognitionAnalyzer { c -> main.execute { currentOnFrame(c) } } },
            onError = onError,
            modifier = Modifier.fillMaxSize(),
        )
        // Target area (the analyzer samples the central square of the frame).
        Box(
            Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.5f)
                .aspectRatio(1f)
                .border(3.dp, currentTarget?.accent ?: Color.White, RoundedCornerShape(20.dp)),
        )
        Text(
            "Fill the square with the color",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
    Spacer(Modifier.height(12.dp))
    InfoCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            sequence.forEachIndexed { i, color ->
                val done = i < verified
                val current = i == verified
                Row(
                    Modifier
                        .weight(1f)
                        .clip(MaterialTheme.shapes.small)
                        .background(if (current) VaultColors.Blue.copy(alpha = 0.14f) else VaultColors.SurfaceRaised)
                        .border(1.dp, if (current) VaultColors.Blue else Color.Transparent, MaterialTheme.shapes.small)
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Box(
                        Modifier.size(14.dp).clip(CircleShape).background(color.swatch).border(1.dp, VaultColors.Border, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        val dark = color in setOf(PaletteColor.BLACK, PaletteColor.BROWN, PaletteColor.BLUE, PaletteColor.PURPLE)
                        if (done) Icon(Icons.Rounded.Check, "Verified", tint = if (dark) Color.White else Color.Black, modifier = Modifier.size(11.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "${i + 1}. ${color.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (done) VaultColors.Emerald else VaultColors.TextPrimary,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Target: ", style = MaterialTheme.typography.bodyMedium, color = VaultColors.TextSecondary)
            Text(currentTarget?.label ?: "Done", style = MaterialTheme.typography.titleSmall, color = currentTarget?.accent ?: VaultColors.Emerald)
            Spacer(Modifier.weight(1f))
            Text("Detected: ", style = MaterialTheme.typography.bodyMedium, color = VaultColors.TextSecondary)
            val detected = p?.detected
            if (detected != null) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(detected.swatch).border(1.dp, VaultColors.Border, CircleShape))
                Spacer(Modifier.width(6.dp))
            }
            Text(detected?.label ?: "Unclear", style = MaterialTheme.typography.titleSmall, color = VaultColors.TextPrimary)
        }
        Spacer(Modifier.height(12.dp))
        Text("DETECTABLE COLORS", style = MaterialTheme.typography.labelSmall, color = VaultColors.TextMuted)
        Spacer(Modifier.height(6.dp))
        PaletteLegend(p?.detected, sequence)
        Spacer(Modifier.height(10.dp))
        ProgressBar(p?.fraction ?: 0f, color = currentTarget?.accent ?: VaultColors.Emerald)
        Spacer(Modifier.height(6.dp))
        Text(
            "Hold each color steady for 2 seconds, in order. Use bright, solid-colored objects in good light.",
            style = MaterialTheme.typography.bodySmall, color = VaultColors.TextMuted, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// ---------------------------------------------------------------- rotation illustration

/** A phone that keeps demonstrating the movement required for the current [stage]. */
@Composable
fun TiltIllustration(stage: RotationStage) {
    val target = when (stage) {
        RotationStage.TILT_RIGHT -> 35f
        RotationStage.TILT_LEFT -> -35f
        else -> 0f
    }
    val start = if (stage == RotationStage.RETURN_CENTER) -20f else 0f
    val transition = rememberInfiniteTransition(label = "tilt")
    val demo by transition.animateFloat(
        initialValue = start,
        targetValue = if (stage == RotationStage.RETURN_CENTER) 20f else target,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse),
        label = "tiltAngle",
    )
    // For "return to center" ease the swing so it visibly settles at 0.
    val angle = if (stage == RotationStage.RETURN_CENTER) demo * 0.5f else demo
    Box(Modifier.size(170.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .width(74.dp)
                .height(140.dp)
                .graphicsLayer { rotationZ = angle } // positive = clockwise = tilt right
                .clip(RoundedCornerShape(16.dp))
                .background(VaultColors.SurfaceRaised)
                .border(2.dp, VaultColors.Blue, RoundedCornerShape(16.dp))
                .padding(6.dp),
        ) {
            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(11.dp)).background(VaultColors.Blue.copy(alpha = 0.15f)))
        }
    }
}
