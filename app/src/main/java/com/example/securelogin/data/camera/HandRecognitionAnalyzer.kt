package com.example.securelogin.data.camera

import android.content.Context
import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.securelogin.domain.challenge.FingerCounter
import com.example.securelogin.domain.challenge.Point3
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.ImageProcessingOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import java.io.Closeable

/** One analysed frame: how many hands are visible and, if exactly one, how many fingers it shows. */
data class HandFrame(val handCount: Int, val fingers: Int?)

/**
 * CameraX analyzer that runs MediaPipe Hand Landmarker on-device (LIVE_STREAM mode).
 * Frames are converted to a bitmap in memory, never saved; every ImageProxy is closed.
 * Callbacks arrive on background threads.
 */
class HandRecognitionAnalyzer(
    context: Context,
    private val onResult: (HandFrame) -> Unit,
    private val onError: (String) -> Unit,
) : ImageAnalysis.Analyzer, Closeable {

    private val lock = Any()
    private var lastTimestamp = 0L
    private var landmarker: HandLandmarker? = try {
        HandLandmarker.createFromOptions(
            context,
            HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(BaseOptions.builder().setModelAssetPath(MODEL).build())
                .setRunningMode(RunningMode.LIVE_STREAM)
                .setNumHands(2) // detect two so "more than one hand" can be rejected
                .setMinHandDetectionConfidence(0.5f)
                .setMinHandPresenceConfidence(0.5f)
                .setMinTrackingConfidence(0.5f)
                .setResultListener { result: HandLandmarkerResult, _ -> onResult(toFrame(result)) }
                .setErrorListener { e -> onError("Hand recognition failed: ${e.message}") }
                .build(),
        )
    } catch (e: Exception) {
        onError("Could not load the hand recognition model.")
        null
    }

    override fun analyze(image: ImageProxy) {
        try {
            synchronized(lock) {
                val detector = landmarker ?: return
                val bitmap = image.toBitmap()
                val options = ImageProcessingOptions.builder()
                    .setRotationDegrees(image.imageInfo.rotationDegrees)
                    .build()
                // LIVE_STREAM requires strictly increasing timestamps.
                val ts = maxOf(SystemClock.uptimeMillis(), lastTimestamp + 1).also { lastTimestamp = it }
                detector.detectAsync(BitmapImageBuilder(bitmap).build(), options, ts)
            }
        } catch (e: Exception) {
            onError("Hand recognition failed: ${e.message}")
        } finally {
            image.close()
        }
    }

    private fun toFrame(result: HandLandmarkerResult): HandFrame {
        val hands = result.worldLandmarks()
        val fingers = hands.singleOrNull()?.let { lm -> FingerCounter.count(lm.map { Point3(it.x(), it.y(), it.z()) }) }
        return HandFrame(hands.size, fingers)
    }

    override fun close() {
        synchronized(lock) {
            landmarker?.close()
            landmarker = null
        }
    }

    companion object {
        const val MODEL = "hand_landmarker.task"
    }
}
