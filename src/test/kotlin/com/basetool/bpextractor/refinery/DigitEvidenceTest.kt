package com.basetool.bpextractor.refinery

import java.awt.Color
import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DigitEvidenceTest {
    @Test
    fun `CTC retains runs and discarded symbols at their actual crop coordinates`() {
        val labels = listOf("blank", "8", ":", "0")
        val classes = listOf(0, 1, 1, 0, 1, 2, 0, 3)
        val predictions = Array(classes.size) { frame ->
            FloatArray(labels.size).also { it[classes[frame]] = 1f }
        }

        val result = DigitOcr.decode(predictions, labels, 40)

        assertEquals("880", result.digits)
        assertEquals(
            listOf(
                DigitOcr.Symbol("8", 5.0, 15.0),
                DigitOcr.Symbol("8", 20.0, 25.0),
                DigitOcr.Symbol(":", 25.0, 30.0),
                DigitOcr.Symbol("0", 35.0, 40.0),
            ),
            result.symbols,
        )
    }

    @Test
    fun `two wrong readings can each supply one correct digit`() {
        val image = render("880")
        assertEquals(880L, DigitEvidence.resolve(image, 800, cell("888")))
        assertEquals(880L, DigitEvidence.resolve(image, 888, cell("800")))
    }

    @Test
    fun `a slashed zero requires two distinct enclosed counters`() {
        assertEquals(808L, DigitEvidence.resolve(render("808"), 888, cell("808")))
        assertNull(DigitEvidence.resolve(render("8?8"), 888, cell("808")))
        assertNull(DigitEvidence.resolve(render("8?0"), 800, cell("888")))
    }

    @Test
    fun `mixed text wrong length and displaced CTC output cannot authorize a repair`() {
        val image = render("880")
        val raw = cell("888")
        val mixed = raw.copy(symbols = raw.symbols + DigitOcr.Symbol(".", 26.0, 28.0))
        val shifted = raw.copy(symbols = raw.symbols.reversed())
        assertNull(DigitEvidence.resolve(image, 800, mixed))
        assertNull(DigitEvidence.resolve(image, 800, shifted))
        assertNull(DigitEvidence.resolve(image, 80, raw))
        assertNull(DigitEvidence.resolve(image, 860, raw))
        assertNull(DigitEvidence.resolve(BufferedImage(28, 16, BufferedImage.TYPE_INT_RGB), 800, raw))
    }

    @Test
    fun `compression noise across wide counters must not turn an eight into a zero`() {
        val image = render("888")
        for (x in 12..14) {
            image.setRGB(x, 5, Color(24, 24, 24).rgb)
            image.setRGB(x, 10, Color(24, 24, 24).rgb)
        }
        image.setRGB(12, 5, Color.BLACK.rgb)
        image.setRGB(14, 10, Color.BLACK.rgb)
        assertEquals(888L, DigitEvidence.resolve(image, 808, cell("888")))
    }

    private fun cell(text: String): PanelOcr.NumCell {
        val symbols = text.mapIndexed { i, ch ->
            DigitOcr.Symbol(ch.toString(), 4.0 + 8 * i, 8.0 + 8 * i)
        }
        return PanelOcr.NumCell(TextDetector.Box(0, 0, 28, 16), text, symbols)
    }

    private fun render(text: String): BufferedImage {
        val image = BufferedImage(28, 16, BufferedImage.TYPE_INT_RGB)
        val graphics = image.createGraphics()
        try {
            text.forEachIndexed { index, digit ->
                val x = 2 + index * 8
                graphics.color = Color.WHITE
                graphics.fillRect(x, 2, 7, 12)
                graphics.color = Color.BLACK
                graphics.fillRect(x + 3, 5, 1, 1)
                if (digit != '?') graphics.fillRect(x + if (digit == '0') 4 else 3, 10, 1, 1)
            }
        } finally {
            graphics.dispose()
        }
        return image
    }
}
