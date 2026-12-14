package com.example.securelogin

import com.example.securelogin.domain.challenge.ColorSequenceVerifier
import com.example.securelogin.domain.challenge.FingerVerifier
import com.example.securelogin.domain.challenge.HoldTimer
import com.example.securelogin.domain.challenge.ProximityVerifier
import com.example.securelogin.domain.challenge.RotationSequenceDetector
import com.example.securelogin.domain.challenge.StepGoal
import com.example.securelogin.domain.model.RotationStage
import com.example.securelogin.domain.model.PaletteColor.BLUE
import com.example.securelogin.domain.model.PaletteColor.GREEN
import com.example.securelogin.domain.model.PaletteColor.RED
import com.example.securelogin.domain.model.PaletteColor.YELLOW
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VerifiersTest {

    // ---------- hold timer / proximity

    @Test fun `hold timer completes only after full duration`() {
        val h = HoldTimer(3000)
        assertEquals(0f, h.update(true, 0), 0f)
        assertEquals(0.5f, h.update(true, 1500), 0.001f)
        assertEquals(1f, h.update(true, 3000), 0f)
    }

    @Test fun `hold timer resets when condition breaks`() {
        val h = HoldTimer(3000)
        h.update(true, 0)
        h.update(true, 2900)
        assertEquals(0f, h.update(false, 2950), 0f)
        h.update(true, 3000)
        assertTrue(h.update(true, 5900) < 1f)
        assertEquals(1f, h.update(true, 6000), 0f)
    }

    @Test fun `hold timer explicit reset (e g app backgrounded)`() {
        val h = HoldTimer(1000)
        h.update(true, 0)
        h.reset()
        assertTrue(h.update(true, 999) < 1f)
    }

    @Test fun `proximity covered detection`() {
        assertTrue(ProximityVerifier.isCovered(0f, 5f))
        assertFalse(ProximityVerifier.isCovered(5f, 5f))   // binary sensor, far
        assertTrue(ProximityVerifier.isCovered(0f, 1f))
        assertFalse(ProximityVerifier.isCovered(1f, 1f))
        assertTrue(ProximityVerifier.isCovered(2f, 10f))
        assertFalse(ProximityVerifier.isCovered(8f, 10f))
    }

    @Test fun `proximity needs three uninterrupted seconds`() {
        val v = ProximityVerifier()
        v.update(true, 0)
        v.update(false, 2000) // uncovered → reset
        v.update(true, 2100)
        assertTrue(v.update(true, 5000) < 1f)
        assertEquals(1f, v.update(true, 5100), 0f)
    }

    // ---------- steps

    @Test fun `step goal counts to ten and stops`() {
        val s = StepGoal(10)
        repeat(9) { s.onStep() }
        assertFalse(s.reached)
        s.onStep()
        assertTrue(s.reached)
        s.onStep()
        assertEquals(10, s.count)
    }

    // ---------- rotation

    private fun RotationSequenceDetector.hold(tilt: Float, from: Long, ms: Long = 500): RotationStage {
        var t = from
        var stage = update(tilt, t)
        while (t < from + ms) { t += 50; stage = update(tilt, t) }
        return stage
    }

    @Test fun `rotation right then left then center completes`() {
        val d = RotationSequenceDetector()
        assertEquals(RotationStage.TILT_LEFT, d.hold(40f, 0))
        assertEquals(RotationStage.RETURN_CENTER, d.hold(-40f, 1000))
        assertEquals(RotationStage.DONE, d.hold(0f, 2000))
    }

    @Test fun `rotation out of order does not advance`() {
        val d = RotationSequenceDetector()
        assertEquals(RotationStage.TILT_RIGHT, d.hold(-40f, 0)) // left first: ignored
        assertEquals(RotationStage.TILT_RIGHT, d.hold(0f, 1000)) // center first: ignored
        assertEquals(RotationStage.TILT_LEFT, d.hold(40f, 2000))
        assertEquals(RotationStage.TILT_LEFT, d.hold(40f, 3000)) // right again: ignored
        assertEquals(RotationStage.TILT_LEFT, d.hold(0f, 4000))  // center before left: ignored
    }

    @Test fun `rotation requires stable reading`() {
        val d = RotationSequenceDetector(stableMs = 400)
        d.update(40f, 0)
        d.update(40f, 300)
        d.update(10f, 350)  // jitter breaks the hold
        d.update(40f, 400)
        assertEquals(RotationStage.TILT_RIGHT, d.update(40f, 700))
        assertEquals(RotationStage.TILT_LEFT, d.update(40f, 800))
    }

    @Test fun `rotation below threshold does not count`() {
        val d = RotationSequenceDetector()
        assertEquals(RotationStage.TILT_RIGHT, d.hold(20f, 0, 2000))
    }

    // ---------- fingers

    @Test fun `finger verifier needs one hand with the right count for two seconds`() {
        val v = FingerVerifier(target = 4)
        v.update(1, 4, 0)
        assertTrue(v.update(1, 4, 1999) < 1f)
        assertEquals(1f, v.update(1, 4, 2000), 0f)
    }

    @Test fun `finger timer resets when count changes`() {
        val v = FingerVerifier(target = 4)
        v.update(1, 4, 0)
        v.update(1, 4, 1500)
        assertEquals(0f, v.update(1, 3, 1600), 0f)
        v.update(1, 4, 1700)
        assertTrue(v.update(1, 4, 3600) < 1f)
        assertEquals(1f, v.update(1, 4, 3700), 0f)
    }

    @Test fun `finger verifier rejects two hands or no hand`() {
        val v = FingerVerifier(target = 2)
        v.update(2, null, 0)
        assertEquals(0f, v.update(2, null, 5000), 0f)
        assertEquals(0f, v.update(0, null, 6000), 0f)
    }

    // ---------- colors

    private fun ColorSequenceVerifier.show(color: com.example.securelogin.domain.model.PaletteColor?, from: Long, ms: Long = 2000): Long {
        var t = from
        update(color, t)
        while (t < from + ms) { t += 100; update(color, t) }
        return t + 100
    }

    @Test fun `colors verified in order`() {
        val v = ColorSequenceVerifier(listOf(RED, BLUE, YELLOW))
        var t = v.show(RED, 0)
        assertEquals(1, v.verified)
        t = v.show(BLUE, t)
        assertEquals(2, v.verified)
        v.show(YELLOW, t)
        assertTrue(v.done)
    }

    @Test fun `any palette colors can form the sequence`() {
        val seq = listOf(
            com.example.securelogin.domain.model.PaletteColor.PURPLE,
            com.example.securelogin.domain.model.PaletteColor.BLACK,
            com.example.securelogin.domain.model.PaletteColor.ORANGE,
        )
        val v = ColorSequenceVerifier(seq)
        var t = v.show(seq[1], 0, 5000) // out of order: ignored
        assertEquals(0, v.verified)
        seq.forEach { t = v.show(it, t) }
        assertTrue(v.done)
    }

    @Test fun `wrong color does not advance`() {
        val v = ColorSequenceVerifier(listOf(RED, BLUE, YELLOW))
        var t = v.show(BLUE, 0, 5000)
        t = v.show(GREEN, t, 5000)
        assertEquals(0, v.verified)
        v.show(RED, t)
        assertEquals(1, v.verified)
    }

    @Test fun `wrong color resets confirmation timer`() {
        val v = ColorSequenceVerifier(listOf(RED, BLUE, YELLOW))
        v.update(RED, 0)
        v.update(RED, 1900)
        assertEquals(0f, v.update(GREEN, 1950), 0f)
        v.update(RED, 2000)
        v.update(RED, 3900)
        assertEquals(0, v.verified)
        v.update(RED, 4000)
        assertEquals(1, v.verified)
    }

    @Test fun `losing the color resets confirmation timer`() {
        val v = ColorSequenceVerifier(listOf(RED, BLUE, YELLOW))
        v.update(RED, 0)
        v.update(null, 1500)
        v.update(RED, 1600)
        v.update(RED, 3500)
        assertEquals(0, v.verified)
    }
}
