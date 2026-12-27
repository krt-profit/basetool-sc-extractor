package com.basetool.bpextractor.refinery

import java.awt.Color
import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScrollCoverageTest {
    private fun capture(
        position: IntRange,
        height: Int = 1000,
        trackTop: Int = 400,
        trackLength: Int = 300,
        columns: List<Int> = listOf(450),
        track: Color = Color.GRAY,
        thumb: Color = Color.WHITE,
    ): BufferedImage {
        val image = BufferedImage(600, height, BufferedImage.TYPE_INT_RGB)
        val graphics = image.createGraphics()
        try {
            for (x in columns) {
                graphics.color = track
                graphics.fillRect(x, trackTop, 3, trackLength)
                graphics.color = thumb
                val top = trackTop + trackLength * position.first / 100
                graphics.fillRect(x, top, 3, trackLength * (position.last + 1 - position.first) / 100)
            }
        } finally {
            graphics.dispose()
        }
        return image
    }

    private fun read(name: String, offset: Int): ImageRead {
        val rows = List(6) {
            val id = offset + it
            PanelRow("Ore $id", (500 + id).toString(), (100 + id).toString(), (40 + id).toString(), "ON", false)
        }
        return ImageRead(name, PanelRead(null, true, null, null, null, null, "CONFIRM", rows))
    }

    private val first = read("top", 0)
    private val last = read("bottom", 10)
    private val top = capture(0 until 38)
    private val bottom = capture(60 until 100, height = 800, trackTop = 350, trackLength = 200, columns = listOf(400))
    private val panels = mapOf(first.imageName to top, last.imageName to bottom)

    @Test
    fun `different scales and reversed input still reveal an uncovered region without changing rows`() {
        val reads = listOf(last, first)
        val result = Stitcher.stitch(reads, panels)
        assertTrue(result.scrollGap)
        assertTrue(ExtractWarning.SCROLL_GAP in Validation.validate(result).warnings)
        assertEquals(Stitcher.stitch(reads).rows, result.rows)
    }

    @Test
    fun `a missing start or end also needs a complete additional row`() {
        assertTrue(Stitcher.stitch(listOf(first), mapOf(first.imageName to top)).scrollGap)
        assertTrue(Stitcher.stitch(listOf(last), mapOf(last.imageName to bottom)).scrollGap)
        assertFalse(Stitcher.stitch(listOf(first), mapOf(first.imageName to capture(6 until 94))).scrollGap)
    }

    @Test
    fun `a dim track at the right edge reveals a missing start or end`() {
        fun dim(range: IntRange, column: Int = 580, thumb: Int = 92): BufferedImage =
            capture(range, columns = listOf(column), track = Color(42, 42, 42), thumb = Color(thumb, thumb, thumb))

        fun gap(image: BufferedImage) = Stitcher.stitch(listOf(first), mapOf(first.imageName to image)).scrollGap

        assertTrue(gap(dim(26 until 100)))
        assertTrue(gap(dim(0 until 74)))
        assertFalse(gap(dim(0 until 74, column = 390)))
        assertFalse(gap(dim(0 until 74, thumb = 51)))
        assertFalse(gap(dim(0 until 100)))
        val overlapping = mapOf("top" to dim(0 until 74), "bottom" to dim(26 until 100))
        assertFalse(Stitcher.stitch(listOf(first, last), overlapping).scrollGap)
    }

    @Test
    fun `a fading track still has a consistent thumb across adjacent columns`() {
        fun faded(column: Int, shift: Int = 0): Boolean {
            val image = capture(0 until 25, columns = listOf(column))
            for (y in 400 until 700) {
                image.setRGB(column + 1, y, when (y) {
                    in 400 + shift until 475 + shift -> Color.WHITE.rgb
                    in 400 until 630 -> Color.GRAY.rgb
                    else -> Color.BLACK.rgb
                })
            }
            return Stitcher.stitch(listOf(first), mapOf(first.imageName to image)).scrollGap
        }
        assertTrue(faded(580))
        assertFalse(faded(580, shift = 50))
        assertFalse(faded(420))
    }

    @Test
    fun `opposite ends of a track can fade in different columns`() {
        val image = capture(30 until 65, columns = listOf(580))
        for (y in 400 until 480) image.setRGB(580, y, Color.BLACK.rgb)
        for (y in 610 until 700) image.setRGB(582, y, Color.BLACK.rgb)
        assertTrue(Stitcher.stitch(listOf(first), mapOf(first.imageName to image)).scrollGap)
        for (x in 581..582) {
            for (y in 550 until 700) image.setRGB(x, y, Color.BLACK.rgb)
        }
        assertFalse(Stitcher.stitch(listOf(first), mapOf(first.imageName to image)).scrollGap)
    }

    @Test
    fun `duplicate captures add no coverage`() {
        val duplicate = read("copy", 0)
        val result = Stitcher.stitch(listOf(first, duplicate, last), panels + ("copy" to top))
        assertTrue(result.scrollGap)
        assertEquals(12, result.rows.size)
    }

    @Test
    fun `a middle screenshot bridges the gap even without recognized row matches`() {
        val middle = read("middle", 20)
        val captures = panels + (middle.imageName to capture(30 until 70))
        assertFalse(Stitcher.stitch(listOf(first, last, middle), captures).scrollGap)
    }

    @Test
    fun `a row overlap takes precedence over contradictory scrollbar positions`() {
        val overlap = read(last.imageName, 4)
        assertFalse(Stitcher.stitch(listOf(first, overlap), panels).scrollGap)
    }

    @Test
    fun `adjacent overlapping and nearly touching windows do not prove a missing row`() {
        for (start in listOf(44, 49, 53)) {
            val captures = mapOf(first.imageName to capture(0 until 49), last.imageName to capture(start until 100))
            assertFalse(Stitcher.stitch(listOf(first, last), captures).scrollGap)
        }
    }

    @Test
    fun `missing ambiguous or inconsistent scrollbar evidence cannot establish a gap`() {
        val reads = listOf(first, last)
        assertFalse(Stitcher.stitch(reads).scrollGap)
        assertFalse(Stitcher.stitch(reads, panels - first.imageName).scrollGap)
        assertFalse(Stitcher.stitch(reads, panels + ("unreadable" to top)).scrollGap)
        val uncertain = listOf(
            capture(0 until 38, columns = emptyList()),
            capture(0 until 38, columns = listOf(340, 450)),
            capture(0 until 20),
            capture(0 until 38, trackLength = 160),
        )
        for (image in uncertain) {
            assertFalse(Stitcher.stitch(reads, panels + (first.imageName to image)).scrollGap)
        }
    }
}
