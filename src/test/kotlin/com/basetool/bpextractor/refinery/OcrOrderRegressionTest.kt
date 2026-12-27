package com.basetool.bpextractor.refinery

import java.io.File
import java.time.Instant
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Compares deterministic offline exports and review findings against a private baseline. */
class OcrOrderRegressionTest {
    @Test
    fun compareOrders() {
        val root = System.getenv("OCR_ORDERS_DIR")?.let(::File) ?: return
        val baseline = File(requireNotNull(System.getenv("OCR_ORDERS_BASELINE")))
        val record = System.getenv("OCR_ORDERS_RECORD") == "1"
        if (record) check(baseline.mkdir())
        val folders = requireNotNull(root.listFiles(File::isDirectory)).sortedBy { it.name }
        assertTrue(folders.isNotEmpty())
        val pipeline = RefineryPipeline(toolVersion = "test", now = { Instant.EPOCH })
        for (folder in folders) {
            val inputs = requireNotNull(folder.listFiles())
                .filter { it.extension.lowercase() in setOf("png", "jpg", "jpeg") }
                .sortedBy { it.name }
                .map { PipelineInput(it.name, ImageIO.read(it), CaptureTime.of(it)) }
            val result = pipeline.extract(inputs)
            val snapshot = RefineryPipeline.toJson(result.extract) + "\n" + result.validated.warnings
            val file = File(baseline, "${folder.name}.txt")
            if (record) file.writeText(snapshot)
            assertEquals(file.readText(), snapshot, folder.name)
        }
        assertEquals(folders.size, requireNotNull(baseline.listFiles()).size)
    }
}
