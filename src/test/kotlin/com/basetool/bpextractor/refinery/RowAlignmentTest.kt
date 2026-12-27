package com.basetool.bpextractor.refinery

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RowAlignmentTest {
    private fun model(qty: Int, quality: Int, source: String = "panel") =
        StitchedRow("ORE", quality.toString(), qty.toString(), "12", "ON", source, true)

    private fun observed(y: Int, qty: Int, quality: Int?): NumericTable.Row {
        fun cell(x: Int, v: Int) = PanelOcr.NumCell(TextDetector.Box(x, y, x + 24, y + 18), v.toString())
        val output = if (quality == null) 0 else 12
        return NumericTable.Row(quality?.let { cell(30, it) }, cell(110, qty), cell(190, output))
    }

    private val rows = listOf(model(33, 330), model(99, 990), model(33, 440))
    private val table = listOf(observed(20, 33, 330), observed(90, 99, 990), observed(160, 33, 440))

    @Test
    fun `a common neighbor anchors equal quantities in their respective positions`() {
        val alignment = RowAlignment(rows, table)
        assertEquals(330L, alignment.match(0, 33)?.quality?.value)
        assertEquals(440L, alignment.match(2, 33)?.quality?.value)
    }

    @Test
    fun `missing duplicates or anchors on another panel cannot disambiguate equal quantities`() {
        assertNull(RowAlignment(rows, table.dropLast(1)).match(0, 33))
        val split = listOf(rows.first(), model(99, 990, "other"), rows.last())
        assertNull(RowAlignment(split, table).match(0, 33))
        assertNull(RowAlignment(rows, listOf(table.first(), table.last())).match(2, 33))
    }

    @Test
    fun `a quoted alternative needs one adjacent anchor and a unique quantity`() {
        val candidate = observed(20, 38, 330)
        val matching = listOf(candidate, table[1])
        assertEquals(38L, RowAlignment(rows, matching).alternative(0, 38)?.qty)
        assertNull(RowAlignment(rows, matching + candidate).alternative(0, 38))
        assertNull(RowAlignment(rows, listOf(candidate)).alternative(0, 38))
    }

    @Test
    fun `an inert witness must be next to a matching row and have no nonzero quality`() {
        val inert = StitchedRow("INERT MATERIALS", "0", "288", "0", "OFF", "panel", true)
        val stitched = rows.take(1) + inert
        fun evidence(candidate: NumericTable.Row) = RowAlignment(stitched, listOf(table.first(), candidate))
            .inertCell(1, 208)

        assertEquals(208L, evidence(observed(90, 208, null))?.value)
        assertNull(evidence(observed(90, 208, 333)))
        assertNull(evidence(observed(400, 208, null)))
    }

    @Test
    fun `validated corrections are visible and never inflate confidence`() {
        val inert = StitchedRow("INERT MATERIALS", "0", "288", "0", "OFF", "panel", true)
        val stitch = StitchResult(null, true, "33", "33", null, null, listOf(model(33, 800), inert))
        val evidence = OcrCrossCheck.Result(
            readings = mapOf(0 to PanelOcr.RowReading(888, 33, 12)),
            qtyContested = setOf(1),
            toRefineContested = false,
            digitFixes = mapOf(
                0 to OcrCrossCheck.DigitFix.Quality(880),
                1 to OcrCrossCheck.DigitFix.InertQuantity(208),
            ),
        )
        val order = Validation.validateWithOcr(stitch, null, evidence)
        assertEquals(880, order.goods.first().quality)
        assertEquals(208L, order.goods.last().inputQuantity)
        assertEquals(setOf(ExtractWarning.DIGIT_CORRECTED), order.warnings)
        assertTrue(order.goods.all { it.confidence <= Validation.CONFIDENCE_OCR_CORRECTED })
    }
}
