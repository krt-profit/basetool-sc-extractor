package com.basetool.bpextractor.refinery

import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

class NumericTableTest {
    private val centers = listOf(50, 130, 210)

    private fun row(y: Int, vararg values: String): List<PanelOcr.NumCell> =
        values.mapIndexedNotNull { column, value ->
            val x = centers[column]
            if (value.isEmpty()) null else PanelOcr.NumCell(TextDetector.Box(x - 12, y - 10, x + 12, y + 10), value)
        }

    private val top = row(50, "345", "101", "40")
    private val bottom = row(190, "234", "202", "80")

    @Test
    fun `a missing middle column is reread once at the row and column intersection`() {
        val lines = listOf(top, row(120, "456", "", "60"), bottom)
        var calls = 0
        val table = NumericTable.read(lines, centers) { box, _ ->
            calls++
            assertEquals(130, box.cx)
            assertEquals(120, box.cy)
            PanelOcr.NumCell(box, "79", listOf(DigitOcr.Symbol("7", 24.0, 28.0), DigitOcr.Symbol("9", 32.0, 36.0)))
        }

        assertEquals(1, calls)
        assertEquals(PanelOcr.RowReading(456, 79, 60), table[1].reading())
    }

    @Test
    fun `placeholder dashes lack the height of digits`() {
        val image = BufferedImage(60, 20, BufferedImage.TYPE_INT_RGB)
        for (x in 18..41) if (x !in 28..31) image.setRGB(x, 10, 0xFFFFFF)
        assertFalse(NumericTable.hasDigitHeight(image))
        for (y in 5..14) image.setRGB(30, y, 0xFFFFFF)
        assertTrue(NumericTable.hasDigitHeight(image))
    }

    @Test
    fun `blank and mixed rereads cannot invent a yield`() {
        val lines = listOf(top, row(120, "456", "150"), bottom)
        val blank = NumericTable.read(lines, centers) { box, _ -> PanelOcr.NumCell(box, "") }
        val mixed = NumericTable.read(lines, centers) { box, _ ->
            PanelOcr.NumCell(box, "0", listOf(DigitOcr.Symbol("0", 1.0, 3.0), DigitOcr.Symbol("%", 3.0, 6.0)))
        }
        assertNull(blank[1].yieldCell)
        assertNull(mixed[1].yieldCell)
    }

    @Test
    fun `lone rows conflicting cells and distant headings cannot supply an inferred box`() {
        val middle = row(120, "456", "", "60")
        val duplicate = middle + row(120, "", "65") + row(120, "", "67")
        for (lines in listOf(
            listOf(top, middle),
            listOf(top, row(120, "", "42"), bottom),
            listOf(top, duplicate, bottom),
            listOf(top, bottom, row(490, "3", "6")),
        )) {
            val table = NumericTable.read(lines, centers) { _, _ -> fail("Unexpected reread") }
            if (lines[1] == duplicate) assertNull(table[1].quantity)
        }
    }
}
