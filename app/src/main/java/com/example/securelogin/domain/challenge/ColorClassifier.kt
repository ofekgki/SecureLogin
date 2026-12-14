package com.example.securelogin.domain.challenge

import com.example.securelogin.domain.model.ColorReading
import com.example.securelogin.domain.model.PaletteColor

/**
 * HSV colour classification, pure Kotlin so it can be unit-tested off-device.
 *
 * Two tiers: every pixel gets a human-readable [PaletteColor] (for display), but colored pixels
 * only count towards verifying a sequence step when they are saturated and bright enough.
 * White / gray / black are defined by low saturation, so their name is already strict.
 */
object ColorClassifier {
    /** Below this saturation a pixel is white / gray / black. */
    const val CHROMA_SATURATION = 0.25f
    /** Verification needs a clearly saturated, reasonably lit color. */
    const val MIN_SATURATION = 0.45f
    const val MIN_VALUE = 0.30f
    /** Share of sampled pixels that must agree before a colour counts as present. */
    const val MIN_COVERAGE = 0.45f

    /** Returns hue (0..360), saturation and value (0..1) for 8-bit RGB. */
    fun rgbToHsv(r: Int, g: Int, b: Int): FloatArray {
        val rf = r / 255f; val gf = g / 255f; val bf = b / 255f
        val max = maxOf(rf, gf, bf); val min = minOf(rf, gf, bf)
        val delta = max - min
        val h = when {
            delta == 0f -> 0f
            max == rf -> 60f * (((gf - bf) / delta) % 6f)
            max == gf -> 60f * ((bf - rf) / delta + 2f)
            else -> 60f * ((rf - gf) / delta + 4f)
        }.let { if (it < 0) it + 360f else it }
        val s = if (max == 0f) 0f else delta / max
        return floatArrayOf(h, s, max)
    }

    /** Human-readable name for any pixel. */
    fun palette(h: Float, s: Float, v: Float): PaletteColor {
        if (v < 0.20f) return PaletteColor.BLACK
        if (s < CHROMA_SATURATION) return when {
            v >= 0.80f -> PaletteColor.WHITE
            v < 0.30f -> PaletteColor.BLACK
            else -> PaletteColor.GRAY
        }
        return when {
            h < 15f || h >= 345f -> PaletteColor.RED
            h < 40f -> if (v < 0.55f) PaletteColor.BROWN else PaletteColor.ORANGE
            h < 70f -> PaletteColor.YELLOW
            h < 165f -> PaletteColor.GREEN
            h < 195f -> PaletteColor.CYAN
            h < 260f -> PaletteColor.BLUE
            h < 290f -> PaletteColor.PURPLE
            else -> PaletteColor.PINK
        }
    }

    /** Color this pixel can verify, or null if it is a pale / dim version of a color. */
    fun match(h: Float, s: Float, v: Float): PaletteColor? {
        val name = palette(h, s, v)
        if (name.chromatic && (s < MIN_SATURATION || v < MIN_VALUE)) return null
        return name
    }

    fun paletteRgb(r: Int, g: Int, b: Int): PaletteColor {
        val (h, s, v) = rgbToHsv(r, g, b)
        return palette(h, s, v)
    }

    fun classifyRgb(r: Int, g: Int, b: Int): PaletteColor? {
        val (h, s, v) = rgbToHsv(r, g, b)
        return match(h, s, v)
    }

    /** The key covering at least [MIN_COVERAGE] of the samples, or null. */
    fun <T> dominant(counts: Map<T, Int>, totalSamples: Int): T? {
        if (totalSamples == 0) return null
        val (key, n) = counts.maxByOrNull { it.value } ?: return null
        return key.takeIf { n.toFloat() / totalSamples >= MIN_COVERAGE }
    }

    /** Tallies per-pixel results into one frame reading. Input is (h, s, v) per sample. */
    class Tally {
        private val names = HashMap<PaletteColor, Int>()
        private val matches = HashMap<PaletteColor, Int>()
        private var samples = 0

        fun add(r: Int, g: Int, b: Int) {
            val (h, s, v) = rgbToHsv(r, g, b)
            val name = palette(h, s, v)
            names[name] = (names[name] ?: 0) + 1
            match(h, s, v)?.let { matches[it] = (matches[it] ?: 0) + 1 }
            samples++
        }

        fun result() = ColorReading(dominant(names, samples), dominant(matches, samples))
    }
}
