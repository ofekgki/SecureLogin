package com.example.securelogin

import com.example.securelogin.domain.challenge.FingerCounter
import com.example.securelogin.domain.challenge.Point3
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

/** Synthetic hands: palm facing camera, fingers pointing +y, wrist at origin. */
class FingerCounterTest {

    private fun hand(thumb: Boolean, vararg extended: Boolean): List<Point3> {
        val p = MutableList(21) { Point3(0f, 0f, 0f) }
        // Thumb chain 1..4
        p[1] = Point3(-0.02f, 0.02f, 0f)
        p[2] = Point3(-0.04f, 0.04f, 0f)
        if (thumb) {
            p[3] = Point3(-0.06f, 0.06f, 0f); p[4] = Point3(-0.08f, 0.08f, 0f)
        } else { // folded across the palm
            p[3] = Point3(-0.02f, 0.05f, 0.01f); p[4] = Point3(0.02f, 0.04f, 0.02f)
        }
        val xs = listOf(-0.02f, 0f, 0.02f, 0.04f) // index, middle, ring, pinky
        xs.forEachIndexed { i, x ->
            val base = 5 + i * 4
            p[base] = Point3(x, 0.05f, 0f) // MCP
            p[base + 1] = Point3(x, 0.08f, 0f) // PIP
            if (extended[i]) {
                p[base + 2] = Point3(x, 0.10f, 0f); p[base + 3] = Point3(x, 0.12f, 0f)
            } else {
                p[base + 2] = Point3(x, 0.07f, 0.02f); p[base + 3] = Point3(x, 0.055f, 0.02f)
            }
        }
        return p
    }

    private fun List<Point3>.mirrored() = map { Point3(-it.x, it.y, it.z) }
    private fun List<Point3>.rotated(deg: Double): List<Point3> {
        val r = Math.toRadians(deg); val c = cos(r).toFloat(); val s = sin(r).toFloat()
        return map { Point3(it.x * c - it.y * s, it.x * s + it.y * c, it.z) }
    }

    @Test fun `counts 0 to 5`() {
        assertEquals(0, FingerCounter.count(hand(false, false, false, false, false)))
        assertEquals(1, FingerCounter.count(hand(false, true, false, false, false)))
        assertEquals(2, FingerCounter.count(hand(false, true, true, false, false)))
        assertEquals(3, FingerCounter.count(hand(false, true, true, true, false)))
        assertEquals(4, FingerCounter.count(hand(false, true, true, true, true)))
        assertEquals(5, FingerCounter.count(hand(true, true, true, true, true)))
    }

    @Test fun `thumb only`() {
        assertEquals(1, FingerCounter.count(hand(true, false, false, false, false)))
    }

    @Test fun `left and right hand (mirror) give the same count`() {
        for (n in 0..4) {
            val ext = BooleanArray(4) { it < n }
            val h = hand(n == 4, *ext)
            assertEquals(FingerCounter.count(h), FingerCounter.count(h.mirrored()))
        }
    }

    @Test fun `rotated hand gives the same count`() {
        val h = hand(true, true, true, false, false)
        listOf(30.0, 90.0, -60.0, 180.0).forEach { assertEquals(3, FingerCounter.count(h.rotated(it))) }
    }
}
