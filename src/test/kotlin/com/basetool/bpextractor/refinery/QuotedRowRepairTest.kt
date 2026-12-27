package com.basetool.bpextractor.refinery

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class QuotedRowRepairTest {
    private val first = StitchedRow("ORE", "420", "200", "180", "ON", "panel", true)
    private val verified = first.copy(yield_ = "100")
    private val sibling = first.copy(qty = "600", yield_ = "300", quality = "600")
    private val reading = PanelOcr.RowReading(420, 200, 100)

    private fun validate(
        primary: StitchedRow = first,
        second: StitchedRow = verified,
        peer: StitchedRow = sibling,
        observed: PanelOcr.RowReading = reading,
        veto: OcrCrossCheck.GlyphVeto = OcrCrossCheck.GlyphVeto.NONE,
    ): ValidatedOrder {
        val stitch = StitchResult(null, true, "2000", "1800", null, null, listOf(primary, peer))
        val checked = CrossModelVerify.merge(stitch, stitch.copy(rows = listOf(second, peer)))
        val ocr = OcrCrossCheck.Result(
            readings = mapOf(
                0 to observed,
                1 to PanelOcr.RowReading(600, peer.qty?.toLong(), peer.yield_?.toLong()),
            ),
            qtyContested = emptySet(),
            toRefineContested = false,
            glyphVeto = veto,
        )
        return Validation.validateWithOcr(stitch, checked, ocr)
    }

    @Test
    fun `a stable recheck can correct a shared quality error on a disabled row`() {
        val row = first.copy(quality = "518", qty = "323", refine = "OFF", yield_ = "--")
        val stitch = StitchResult(null, true, "500", "177", null, null, listOf(row))
        val checked = CrossModelVerify.merge(stitch, stitch)
        val evidence = mapOf(0 to PanelOcr.RowReading(510, 323, null))
        val ocr = OcrCrossCheck.Result(evidence, emptySet(), false, stable = evidence)
        val result = Validation.validateWithOcr(stitch, checked, ocr)
        assertEquals(510, result.goods.single().quality)
        assertTrue(ExtractWarning.OCR_RECHECKED in result.warnings)
    }

    @Test
    fun `a stable recheck and a smaller peer can support a disputed yield`() {
        val primary = first.copy(qty = "547", yield_ = "286")
        val second = primary.copy(yield_ = "266")
        val peer = sibling.copy(qty = "207", yield_ = "101")
        val stitch = StitchResult(null, true, "754", "754", null, null, listOf(primary, peer))
        val checked = CrossModelVerify.merge(stitch, stitch.copy(rows = listOf(second, peer)))
        val evidence = mapOf(0 to PanelOcr.RowReading(420, 547, 266), 1 to PanelOcr.RowReading(600, 207, 101))
        val ocr = OcrCrossCheck.Result(evidence, emptySet(), false, stable = evidence)
        val result = Validation.validateWithOcr(stitch, checked, ocr)
        assertEquals(266L, result.goods.first().outputQuantity)
        assertTrue(ExtractWarning.VERIFY_MISMATCH !in result.warnings)
    }

    @Test
    fun `a verifier and OCR agreement supported by a larger peer resolves an overlapping yield`() {
        val result = validate(primary = first.copy(contested = true))
        assertEquals(100L, result.goods.first().outputQuantity)
        assertTrue(ExtractWarning.VERIFY_CORRECTED in result.warnings)
        assertTrue(ExtractWarning.STITCH_CONTESTED in result.warnings)
        assertTrue(result.goods.first().confidence <= Validation.CONFIDENCE_VERIFY_CORRECTED)
    }

    @Test
    fun `an independently anchored quantity can resolve a shortfall without assuming a complete order`() {
        val rows = listOf(verified.copy(qty = "290"), sibling)
        val stitch = StitchResult(null, true, "2000", "1800", null, null, rows)
        val check = CrossModelVerify.merge(stitch, stitch.copy(rows = listOf(verified, sibling)))
        val ocr = OcrCrossCheck.Result(
            readings = mapOf(1 to PanelOcr.RowReading(600, 600, 300)),
            qtyContested = setOf(0),
            toRefineContested = false,
            alternatives = mapOf(0 to reading),
        )
        val result = Validation.validateWithOcr(stitch, check, ocr)
        assertEquals(200L, result.goods.first().inputQuantity)
        assertEquals(1800L, result.toRefineTotal)
        assertTrue(ExtractWarning.VERIFY_CORRECTED in result.warnings)
        val unanchored = Validation.validateWithOcr(stitch, check, ocr.copy(alternatives = emptyMap()))
        assertEquals(290L, unanchored.goods.first().inputQuantity)
    }

    @Test
    fun `rounding ambiguity and smaller batches cannot settle a disagreement`() {
        val small = sibling.copy(qty = "100", yield_ = "50")
        assertEquals(180L, validate(peer = small).goods.first().outputQuantity)
        val plausible = first.copy(yield_ = "109")
        val close = verified.copy(yield_ = "108")
        val peer = sibling.copy(yield_ = "324")
        val result = validate(plausible, close, peer, reading.copy(yield_ = 108))
        assertEquals(109L, result.goods.first().outputQuantity)
        assertTrue(ExtractWarning.VERIFY_MISMATCH in result.warnings)
    }

    @Test
    fun `a partial order alone cannot justify a change`() {
        assertEquals(180L, validate(peer = sibling.copy(name = "OTHER")).goods.first().outputQuantity)
        assertEquals(180L, validate(second = verified.copy(name = "OTHER")).goods.first().outputQuantity)
        assertEquals(180L, validate(observed = reading.copy(quality = 421)).goods.first().outputQuantity)
        assertEquals(180L, validate(observed = reading.copy(yield_ = 106)).goods.first().outputQuantity)
        assertEquals(180L, validate(veto = { _, _, _ -> true }).goods.first().outputQuantity)
        assertEquals(180L, validate(primary = first.copy(quotedRead = false)).goods.first().outputQuantity)
        assertEquals(180L, validate(peer = sibling.copy(yield_ = "200")).goods.first().outputQuantity)
    }
}
