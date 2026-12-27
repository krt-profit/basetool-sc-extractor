package com.basetool.bpextractor.refinery

import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SetupOcrTest {
    private val row = PanelRow("GOLD (ORE)", "553", "24", "11", "ON", false)
    private val panel = PanelRead("FERRON EXCHANGE", true, "24", "24", "2.00", "28m", "CONFIRM", listOf(row))
    private val image = BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB)
    private val listener = object : PipelineListener {}

    private fun word(x: Int, y: Int, text: String) =
        SetupWord(TextDetector.Box(x - 10, y - 10, x + 10, y + 10), text)

    @Test
    fun `German headers define the same grid and a quote request has no amounts`() {
        val words = listOf(
            word(130, 500, "AUSGEWÄHLTE MATERIALIEN"), word(500, 500, "Menge"), word(700, 500, "Veredeln"),
            word(160, 560, "GOLD (ORE)"), word(400, 560, "553"), word(500, 560, "24"),
            word(520, 160, "24"), word(610, 1300, "ANGEBOT EINHOLEN"),
        )
        val layout = requireNotNull(SetupLayout.find(words))
        val material = layout.materials.single()
        assertEquals("24", layout.cell(material, 0)?.text)
        assertEquals("553", layout.cell(material, -1)?.text)
        assertNull(layout.cell(material, 1))
        assertEquals("24", layout.panel(emptyList()).toRefine)
        assertEquals(false, layout.quoted)
        assertNull(SetupLayout.find(words.drop(3)))
    }

    @Test
    fun `station fragments are joined without page labels`() {
        val words = listOf(
            word(80, 50, "REFINERY SYSTEM"), word(240, 150, "STATION"),
            word(120, 151, "TEST"), word(160, 200, "STATION PROFILE"),
        )
        assertEquals("TEST STATION", SetupLayout.location(words))
    }

    @Test
    fun `only catalogued ores get a corrected accented suffix`() {
        assertEquals("GOLD (ORE)", MaterialNames.clean("GOLD (ORÉ)"))
        assertEquals("OTHER (ORÉ)", MaterialNames.clean("OTHER (ORÉ)"))
        assertEquals("GOLD (ORE)", SetupOcr.canonicalName("Gold [Ore)"))
    }

    @Test
    fun `default pipeline never silently delegates missing OCR to a language model`() {
        val pipeline = RefineryPipeline(toolVersion = "1", ocr = { null })
        val error = assertFailsWith<IllegalStateException> { pipeline.extract(listOf(PipelineInput("a", image))) }
        assertEquals("Bundled OCR unavailable", error.message)
    }

    @Test
    fun `only missing values on aligned rows can be filled`() {
        val blank = panel.copy(rows = listOf(row.copy(yield_ = null)))
        assertEquals(panel, OcrAssistance.resolve(blank, panel, setOf(0)).panel)
        for (other in listOf(row.copy(name = "TIN"), row.copy(quality = "550"), row.copy(qty = "25"),
            row.copy(partial = true), row.copy(refine = "OFF"), row.copy(yield_ = "30"))) {
            assertEquals(blank, OcrAssistance.resolve(blank, panel.copy(rows = listOf(other)), setOf(0)).panel)
        }
        assertEquals(blank, OcrAssistance.resolve(blank, panel.copy(quoted = false), setOf(0)).panel)
        assertEquals(blank, OcrAssistance.resolve(blank, panel.copy(toRefine = "25"), setOf(0)).panel)
    }

    @Test
    fun `models skip confident panels and stop once a reader resolves a gap`() {
        val calls = mutableListOf<String>()
        val assistant = OcrAssistance(listOf("first", "second"), { model, _ -> calls += model; panel }, { calls += it }, { true })
        val blank = panel.copy(rows = listOf(row.copy(yield_ = null)))
        assistant.register("ok", SetupOcr.Read(panel, emptySet()))
        assistant.register("check", SetupOcr.Read(blank, setOf(0)))
        val reads = mutableListOf(ImageRead("ok", panel), ImageRead("check", blank))
        assistant.check(mapOf("ok" to image, "check" to image), reads, listener)
        assertEquals(listOf("first", "first"), calls)
        assertEquals(panel, reads.last().panel)
    }

    @Test
    fun `OCR review follows the uncertain row after stitching`() {
        val assistant = OcrAssistance(emptyList(), { _, _ -> error("unexpected model") }, {}, { true })
        val read = panel.copy(rows = listOf(row, row.copy(qty = "12", yield_ = "5")), toRefine = "36")
        assistant.register("a", SetupOcr.Read(read, setOf(1)))
        val reads = mutableListOf(ImageRead("a", read))
        assistant.check(mapOf("a" to image), reads, listener)
        val result = assistant.flag(Validation.validate(Stitcher.stitch(reads)), reads)
        assertTrue(result.goods.first().confidence >= 0.90)
        assertEquals(Validation.CONFIDENCE_OCR_CORRECTED, result.goods.last().confidence)
        assertTrue(assistant.used.isEmpty())
    }

    @Test
    fun `model outages and disagreement preserve OCR and release each reader`() {
        val released = mutableListOf<String>()
        val assistant = OcrAssistance(
            listOf("first", "second"),
            { model, _ ->
                if (model == "first") error("offline")
                panel.copy(rows = listOf(row.copy(quality = "558")))
            },
            { released += it },
            { true },
        )
        assistant.register("a", SetupOcr.Read(panel, setOf(0)))
        val reads = mutableListOf(ImageRead("a", panel))
        assistant.check(mapOf("a" to image), reads, listener)
        assertEquals(listOf("first", "second"), released)
        assertEquals(panel, reads.single().panel)
        val result = assistant.flag(Validation.validate(Stitcher.stitch(reads)), reads)
        assertTrue(ExtractWarning.OCR_REVIEW in result.warnings)
        assertTrue(ExtractWarning.VERIFY_MISMATCH in result.warnings)
    }
}
