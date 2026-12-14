package com.example.securelogin.domain.challenge

import kotlin.math.sqrt

/** A 3D landmark point (MediaPipe world landmarks, metres, hand-centred). */
data class Point3(val x: Float, val y: Float, val z: Float) {
    fun dist(o: Point3): Float {
        val dx = x - o.x; val dy = y - o.y; val dz = z - o.z
        return sqrt(dx * dx + dy * dy + dz * dz)
    }
}

/**
 * Counts extended fingers from the 21 MediaPipe hand landmarks.
 *
 * Uses only distances between landmarks, so the result is the same for left/right hands,
 * mirrored previews and any in-plane hand rotation (no "tip.y < pip.y" assumptions).
 */
object FingerCounter {
    private const val WRIST = 0
    private const val THUMB_IP = 3
    private const val THUMB_TIP = 4
    private const val INDEX_MCP = 5
    private const val PINKY_MCP = 17
    private val FINGERS = listOf(6 to 8, 10 to 12, 14 to 16, 18 to 20) // PIP to TIP for index..pinky

    fun count(lm: List<Point3>): Int {
        require(lm.size == 21) { "Expected 21 landmarks" }
        val wrist = lm[WRIST]
        // A long finger is extended when its tip is clearly farther from the wrist than its PIP joint.
        val longFingers = FINGERS.count { (pip, tip) -> lm[tip].dist(wrist) > lm[pip].dist(wrist) * 1.1f }
        // Thumb: an extended thumb moves away from the pinky side of the palm and away from the index knuckle.
        val palm = lm[WRIST].dist(lm[INDEX_MCP])
        val thumbOut = lm[THUMB_TIP].dist(lm[PINKY_MCP]) > lm[THUMB_IP].dist(lm[PINKY_MCP]) &&
            lm[THUMB_TIP].dist(lm[INDEX_MCP]) > palm * 0.5f
        return longFingers + if (thumbOut) 1 else 0
    }
}
