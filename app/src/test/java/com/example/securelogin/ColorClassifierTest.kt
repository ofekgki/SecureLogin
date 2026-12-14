package com.example.securelogin

import com.example.securelogin.domain.challenge.ColorClassifier
import com.example.securelogin.domain.model.PaletteColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ColorClassifierTest {

    @Test fun `hsv conversion`() {
        val (h, s, v) = ColorClassifier.rgbToHsv(255, 0, 0)
        assertEquals(0f, h, 0.01f); assertEquals(1f, s, 0.01f); assertEquals(1f, v, 0.01f)
        assertEquals(240f, ColorClassifier.rgbToHsv(0, 0, 255)[0], 0.01f)
        assertEquals(120f, ColorClassifier.rgbToHsv(0, 255, 0)[0], 0.01f)
        assertEquals(60f, ColorClassifier.rgbToHsv(255, 255, 0)[0], 0.01f)
    }

    @Test fun `pure and realistic colors classified`() {
        assertEquals(PaletteColor.RED, ColorClassifier.classifyRgb(220, 30, 40))
        assertEquals(PaletteColor.RED, ColorClassifier.classifyRgb(200, 20, 60))  // hue ~348
        assertEquals(PaletteColor.GREEN, ColorClassifier.classifyRgb(40, 180, 70))
        assertEquals(PaletteColor.BLUE, ColorClassifier.classifyRgb(30, 80, 200))
        assertEquals(PaletteColor.YELLOW, ColorClassifier.classifyRgb(240, 210, 30))
    }

    @Test fun `neutral colors verify as themselves`() {
        assertEquals(PaletteColor.GRAY, ColorClassifier.classifyRgb(128, 128, 128))
        assertEquals(PaletteColor.BLACK, ColorClassifier.classifyRgb(40, 5, 5))      // too dark for red → black
        assertEquals(PaletteColor.WHITE, ColorClassifier.classifyRgb(230, 220, 220)) // near-white
    }

    @Test fun `dominant needs enough coverage`() {
        assertEquals(PaletteColor.BLUE, ColorClassifier.dominant(mapOf(PaletteColor.BLUE to 60, PaletteColor.RED to 10), 100))
        assertNull(ColorClassifier.dominant(mapOf(PaletteColor.BLUE to 30, PaletteColor.RED to 25), 100))
        assertNull(ColorClassifier.dominant(emptyMap(), 0))
    }

    @Test fun `every regular color gets a name`() {
        assertEquals(PaletteColor.RED, ColorClassifier.paletteRgb(220, 30, 40))
        assertEquals(PaletteColor.ORANGE, ColorClassifier.paletteRgb(255, 140, 0))
        assertEquals(PaletteColor.YELLOW, ColorClassifier.paletteRgb(240, 210, 30))
        assertEquals(PaletteColor.GREEN, ColorClassifier.paletteRgb(40, 180, 70))
        assertEquals(PaletteColor.CYAN, ColorClassifier.paletteRgb(0, 200, 210))
        assertEquals(PaletteColor.BLUE, ColorClassifier.paletteRgb(30, 80, 200))
        assertEquals(PaletteColor.PURPLE, ColorClassifier.paletteRgb(130, 40, 200))
        assertEquals(PaletteColor.PINK, ColorClassifier.paletteRgb(235, 70, 160))
        assertEquals(PaletteColor.BROWN, ColorClassifier.paletteRgb(120, 70, 20))
        assertEquals(PaletteColor.WHITE, ColorClassifier.paletteRgb(240, 240, 235))
        assertEquals(PaletteColor.GRAY, ColorClassifier.paletteRgb(128, 128, 128))
        assertEquals(PaletteColor.BLACK, ColorClassifier.paletteRgb(15, 15, 20))
    }

    @Test fun `every palette color can verify a step when clear`() {
        val samples = mapOf(
            PaletteColor.RED to Triple(220, 30, 40), PaletteColor.ORANGE to Triple(255, 140, 0),
            PaletteColor.YELLOW to Triple(240, 210, 30), PaletteColor.GREEN to Triple(40, 180, 70),
            PaletteColor.CYAN to Triple(0, 200, 210), PaletteColor.BLUE to Triple(30, 80, 200),
            PaletteColor.PURPLE to Triple(130, 40, 200), PaletteColor.PINK to Triple(235, 70, 160),
            PaletteColor.BROWN to Triple(120, 70, 20), PaletteColor.WHITE to Triple(240, 240, 235),
            PaletteColor.GRAY to Triple(128, 128, 128), PaletteColor.BLACK to Triple(15, 15, 20),
        )
        assertEquals(PaletteColor.entries.toSet(), samples.keys)
        samples.forEach { (color, rgb) -> assertEquals(color, ColorClassifier.classifyRgb(rgb.first, rgb.second, rgb.third)) }
    }

    @Test fun `pale or dim colors are named but cannot verify`() {
        assertEquals(PaletteColor.PURPLE, ColorClassifier.paletteRgb(170, 140, 200)) // s ~ 0.30
        assertNull(ColorClassifier.classifyRgb(170, 140, 200))
    }

    @Test fun `pale red is named red but too weak to verify`() {
        assertEquals(PaletteColor.RED, ColorClassifier.paletteRgb(220, 150, 150)) // s ~ 0.32
        assertNull(ColorClassifier.classifyRgb(220, 150, 150))
    }

    @Test fun `frame tally reports name and match separately`() {
        val purple = ColorClassifier.Tally().apply { repeat(80) { add(130, 40, 200) }; repeat(20) { add(128, 128, 128) } }.result()
        assertEquals(PaletteColor.PURPLE, purple.detected)
        assertEquals(PaletteColor.PURPLE, purple.match)

        val paleRed = ColorClassifier.Tally().apply { repeat(100) { add(220, 150, 150) } }.result()
        assertEquals(PaletteColor.RED, paleRed.detected)
        assertNull(paleRed.match)

        val red = ColorClassifier.Tally().apply { repeat(70) { add(220, 30, 40) }; repeat(30) { add(240, 240, 235) } }.result()
        assertEquals(PaletteColor.RED, red.detected)
        assertEquals(PaletteColor.RED, red.match)

        val mixed = ColorClassifier.Tally().apply { repeat(40) { add(220, 30, 40) }; repeat(30) { add(30, 80, 200) }; repeat(30) { add(40, 180, 70) } }.result()
        assertNull(mixed.detected)
        assertNull(mixed.match)
    }
}
