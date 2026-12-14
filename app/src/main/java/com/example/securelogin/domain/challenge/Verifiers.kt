package com.example.securelogin.domain.challenge

import com.example.securelogin.domain.model.PaletteColor
import com.example.securelogin.domain.model.RotationStage
import kotlin.math.abs

/**
 * A condition must hold continuously for [durationMs]; any break resets the timer.
 * Timestamps are passed in (elapsed-realtime ms) so the logic is testable.
 */
class HoldTimer(private val durationMs: Long) {
    private var since: Long? = null

    /** Returns progress 0..1; 1 means the hold is satisfied. */
    fun update(holding: Boolean, nowMs: Long): Float {
        if (!holding) {
            since = null
            return 0f
        }
        val start = since ?: nowMs.also { since = it }
        return ((nowMs - start).toFloat() / durationMs).coerceIn(0f, 1f)
    }

    fun reset() {
        since = null
    }
}

/** Challenge 3: proximity sensor covered for 3 uninterrupted seconds. */
class ProximityVerifier(durationMs: Long = 3_000) {
    private val hold = HoldTimer(durationMs)
    fun update(covered: Boolean, nowMs: Long): Float = hold.update(covered, nowMs)
    fun reset() = hold.reset()

    companion object {
        /** Many sensors are binary (0 or max range); anything under 5 cm or below max range counts as near. */
        fun isCovered(distanceCm: Float, maxRangeCm: Float): Boolean = distanceCm < minOf(maxRangeCm, 5f)
    }
}

/** Challenge 4: counts step-detector events that arrive after the challenge started. */
class StepGoal(val target: Int = 10) {
    var count = 0
        private set
    val reached: Boolean get() = count >= target

    fun onStep() {
        if (!reached) count++
    }
}

/**
 * Challenge 5: right → left → center, each pose held [stableMs] to ignore jitter.
 * Tilt is in degrees, positive = right edge down (clockwise as seen by the user).
 * Poses for any other stage are ignored, so the sequence cannot complete out of order.
 */
class RotationSequenceDetector(
    private val tiltThreshold: Float = 30f,
    private val centerTolerance: Float = 10f,
    stableMs: Long = 400,
) {
    var stage = RotationStage.TILT_RIGHT
        private set
    private val hold = HoldTimer(stableMs)

    fun update(tiltDegrees: Float, nowMs: Long): RotationStage {
        val inPose = when (stage) {
            RotationStage.TILT_RIGHT -> tiltDegrees >= tiltThreshold
            RotationStage.TILT_LEFT -> tiltDegrees <= -tiltThreshold
            RotationStage.RETURN_CENTER -> abs(tiltDegrees) <= centerTolerance
            RotationStage.DONE -> return stage
        }
        if (hold.update(inPose, nowMs) >= 1f) {
            stage = RotationStage.entries[stage.ordinal + 1]
            hold.reset()
        }
        return stage
    }

    fun resetHold() = hold.reset()
}

/** Challenge 6: exactly one hand showing [target] fingers, held for 2 s. */
class FingerVerifier(val target: Int, durationMs: Long = 2_000) {
    private val hold = HoldTimer(durationMs)
    fun update(handCount: Int, fingers: Int?, nowMs: Long): Float =
        hold.update(handCount == 1 && fingers == target, nowMs)
    fun reset() = hold.reset()
}

/** Challenge 7: colors verified strictly in order, each held for 2 s. */
class ColorSequenceVerifier(val sequence: List<PaletteColor>, durationMs: Long = 2_000) {
    var verified = 0
        private set
    val done: Boolean get() = verified == sequence.size
    private val hold = HoldTimer(durationMs)

    /** Returns confirmation progress (0..1) for the current target color. */
    fun update(detected: PaletteColor?, nowMs: Long): Float {
        if (done) return 1f
        val progress = hold.update(detected == sequence[verified], nowMs)
        if (progress >= 1f) {
            verified++
            hold.reset()
            return 0f
        }
        return progress
    }

    fun resetHold() = hold.reset()
}
