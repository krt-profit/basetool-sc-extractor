package com.basetool.bpextractor.refinery

import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CellRecheckTest {
    private val first = StitchedRow("ORE", "420", "200", "180", "ON", "a", true)
    private val sibling = first.copy(quality = "601", qty = "610", yield_ = "305")
    private val reading = PanelOcr.RowReading(420, 200, 100)

    private fun evaluate(
        row: StitchedRow = first,
        peer: StitchedRow = sibling,
        observed: PanelOcr.RowReading = reading,
        stable: Boolean = true,
        veto: Boolean = false,
        total: String = "1500",
    ): ValidatedOrder {
        val stitch = StitchResult(null, true, null, total, null, null, listOf(row, peer))
        val peerReading = PanelOcr.RowReading(601, peer.qty?.toLong(), peer.yield_?.toLong())
        val ocr = OcrCrossCheck.Result(
            readings = mapOf(0 to observed, 1 to peerReading),
            qtyContested = emptySet(),
            toRefineContested = false,
            stable = if (stable) mapOf(0 to observed) else emptyMap(),
            glyphVeto = { _, _, _ -> veto },
        )
        return Validation.validateWithOcr(stitch, null, ocr)
    }

    @Test
    fun `both transformations must reproduce the disputed digits`() {
        val cell = BufferedImage(12, 10, BufferedImage.TYPE_INT_RGB)
        cell.setRGB(0, 0, 0x00aa11)
        val widths = mutableListOf<Int>()
        assertTrue(CellRecheck.stable(cell, "420") {
            widths += it.width
            assertEquals(if (it.width == 12) 0xa0a0a0 else 0x00aa11, it.getRGB(0, 0) and 0xffffff)
            "420"
        })
        assertEquals(listOf(12, 16), widths)
        for (unstable in widths) {
            assertFalse(CellRecheck.stable(cell, "420") { if (it.width == unstable) "428" else "420" })
        }
    }

    @Test
    fun `a disputed yield needs stable OCR and a reliable same material rate`() {
        val small = sibling.copy(qty = "80", yield_ = "40")
        val result = evaluate(first.copy(contested = true), small)
        assertEquals(100L, result.goods.first().outputQuantity)
        assertTrue(ExtractWarning.OCR_RECHECKED in result.warnings)
        assertTrue(ExtractWarning.STITCH_CONTESTED in result.warnings)
        assertTrue(result.goods.first().confidence <= Validation.CONFIDENCE_OCR_CORRECTED)
        assertEquals(180L, evaluate(peer = small.copy(qty = "10", yield_ = "5")).goods.first().outputQuantity)
        assertEquals(180L, evaluate(peer = sibling.copy(name = "TIN")).goods.first().outputQuantity)
        assertEquals(180L, evaluate(peer = sibling.copy(contested = true)).goods.first().outputQuantity)
        assertEquals(180L, evaluate(stable = false).goods.first().outputQuantity)
        assertEquals(180L, evaluate(veto = true).goods.first().outputQuantity)
    }

    @Test
    fun `a quantity repair respects the upper bound even when the order is partial`() {
        val row = first.copy(qty = "280", yield_ = "100")
        assertEquals(200L, evaluate(row).goods.first().inputQuantity)
        val increase = first.copy(yield_ = "140")
        val proposed = reading.copy(qty = 280, yield_ = 140)
        assertEquals(200L, evaluate(increase, observed = proposed, total = "810").goods.first().inputQuantity)
    }

    @Test
    fun `an explicit off marker allows a single digit quality repair with a matching quantity`() {
        val off = first.copy(quality = "428", yield_ = "--")
        val observed = reading.copy(yield_ = null)
        val result = evaluate(off, observed = observed)
        assertEquals(420, result.goods.first().quality)
        assertFalse(result.goods.first().refine)
        assertTrue(ExtractWarning.OCR_RECHECKED in result.warnings)
        assertFalse(ExtractWarning.OCR_CONTESTED in result.warnings)
        assertEquals(428, evaluate(off, observed = observed, veto = true).goods.first().quality)
        assertEquals(428, evaluate(off, observed = observed, stable = false).goods.first().quality)
        assertEquals(428, evaluate(off.copy(contested = true), observed = observed).goods.first().quality)
        assertEquals(428, evaluate(off, observed = observed.copy(qty = 208)).goods.first().quality)
        assertEquals(428, evaluate(off, observed = observed.copy(quality = 620)).goods.first().quality)
    }
}
