package com.example.securelogin.data.camera

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.securelogin.domain.challenge.ColorClassifier
import com.example.securelogin.domain.model.ColorReading

/**
 * Names the dominant colour in the central square of each frame (HSV thresholds).
 * Expects RGBA_8888 frames. Nothing is stored; every ImageProxy is closed.
 */
class ColorRecognitionAnalyzer(
    private val onResult: (ColorReading) -> Unit,
) : ImageAnalysis.Analyzer {

    override fun analyze(image: ImageProxy) {
        try {
            val plane = image.planes[0]
            val buffer = plane.buffer
            val side = (minOf(image.width, image.height) * REGION).toInt()
            val left = (image.width - side) / 2
            val top = (image.height - side) / 2
            val tally = ColorClassifier.Tally()
            for (y in top until top + side step STEP) {
                for (x in left until left + side step STEP) {
                    val i = y * plane.rowStride + x * plane.pixelStride
                    tally.add(buffer.get(i).toInt() and 0xFF, buffer.get(i + 1).toInt() and 0xFF, buffer.get(i + 2).toInt() and 0xFF)
                }
            }
            onResult(tally.result())
        } finally {
            image.close()
        }
    }

    companion object {
        /** Fraction of the shorter frame side used as the target square (matches the on-screen reticle). */
        const val REGION = 0.35f
        private const val STEP = 4
    }
}
