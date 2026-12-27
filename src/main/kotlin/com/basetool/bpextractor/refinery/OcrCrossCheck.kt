package com.basetool.bpextractor.refinery

import java.awt.image.BufferedImage

/**
 * Fuses the classical-OCR read ([PanelOcr]) with the stitched VLM rows into the signals [Validation]
 * consumes, from one detect-and-recognize pass per source panel:
 *
 * 1. [Result.readings]: per stitched row, the OCR reading of the same row, aligned by an exact QTY
 *    anchor.
 * 2. [Result.qtyContested]: rows whose VLM qty is absent from the OCR qty column while a single
 *    confusable-digit edit of it is present; [Result.qtyWitness] names that edit when it is the only one.
 * 3. [Result.toRefineContested]: set when the VLM TO REFINE total is absent from every panel's OCR
 *    numbers but a confusable edit of it is present.
 *
 * 4. [Result.glyphVeto]: whether a stitched row's cell visibly shows a value a repair would replace
 *    ([GlyphTopology]).
 *
 * [Result.digitFixes] requires independent shape evidence for every disputed digit.
 */
object OcrCrossCheck {

    /** Holds back a single-digit repair of a row's cell whose glyphs clearly show the unrepaired value. */
    fun interface GlyphVeto {
        /** Whether row [rowIndex]'s cell reading [from] visibly shows [from] rather than the repair [to]. */
        fun contradicts(rowIndex: Int, from: Long, to: Long): Boolean

        companion object {
            /** Never vetoes. */
            val NONE = GlyphVeto { _, _, _ -> false }
        }
    }

    /** An anchored correction corroborated by the digit shapes. */
    sealed interface DigitFix {
        data class Quality(val value: Int) : DigitFix
        data class InertQuantity(val value: Long) : DigitFix
    }

    /** The fused signals; [readings] and [qtyWitness] feed repairs, the rest flag or hold a repair back. */
    data class Result(
        val readings: Map<Int, PanelOcr.RowReading>,
        val qtyContested: Set<Int>,
        val toRefineContested: Boolean,
        val glyphVeto: GlyphVeto = GlyphVeto.NONE,
        /** Per [qtyContested] row, the one confusable edit of its VLM qty the OCR qty column shows. */
        val qtyWitness: Map<Int, Long> = emptyMap(),
        val digitFixes: Map<Int, DigitFix> = emptyMap(),
        /** Complete OCR rows anchored independently of a disputed quantity. */
        val alternatives: Map<Int, PanelOcr.RowReading> = emptyMap(),
        /** Anchored disagreements that survive both crop variations. */
        val stable: Map<Int, PanelOcr.RowReading> = emptyMap(),
    )

    fun read(
        rows: List<StitchedRow>,
        panels: Map<String, BufferedImage>,
        ocr: PanelOcr,
        toRefine: Long?,
        singleModel: Boolean = false,
    ): Result {
        val cache = HashMap<String, PanelOcr.PanelNumbers>()
        val readings = HashMap<Int, PanelOcr.RowReading>()
        val qtyContested = mutableSetOf<Int>()
        val qtyWitness = HashMap<Int, Long>()
        val fixes = mutableMapOf<Int, DigitFix>()
        val alternatives = mutableMapOf<Int, PanelOcr.RowReading>()
        val stable = mutableMapOf<Int, PanelOcr.RowReading>()
        val allVlmQtys = rows.mapNotNull { PanelValues.toQuantity(it.qty) }

        rows.forEachIndexed { i, row ->
            val panel = panels[row.sourceImage] ?: return@forEachIndexed
            val pn = cache.getOrPut(row.sourceImage) { ocr.readPanel(panel) }
            val qty = PanelValues.toQuantity(row.qty) ?: return@forEachIndexed

            val unique = allVlmQtys.count { it == qty } == 1
            val alignment = RowAlignment(rows, pn.table)
            val match = alignment.match(i, qty)
            if (match != null) {
                val reading = match.reading()
                if (reading != null) readings[i] = reading
                val primary = PanelValues.toQuality(row.quality)
                val cell = match.quality
                val yieldValue = PanelValues.toQuantity(row.yield_)
                if (cell != null && primary != null && primary in 1..1000 && yieldValue != null &&
                    yieldValue > 0 && yieldValue == match.yieldCell?.value && !row.contested &&
                    !Validation.isInertRow(row.name)
                ) {
                    val resolved = DigitEvidence.resolve(ocr.cellImage(panel, cell), primary.toLong(), cell)
                    if (resolved != null && resolved in 1L..1000L && resolved != primary.toLong()) {
                        fixes[i] = DigitFix.Quality(resolved.toInt())
                    }
                }
            }

            if (qty !in pn.qtyColumn) {
                val seen = Validation.confusableEdits(qty).filter { it in pn.qtyColumn && it !in allVlmQtys }
                if (seen.isNotEmpty()) qtyContested += i
                val witness = seen.singleOrNull() ?: return@forEachIndexed
                qtyWitness[i] = witness
                if (unique && row.quotedRead && row.refine == "ON") {
                    alignment.alternative(i, witness)?.let { alternatives[i] = it }
                }
                if (unique && !row.contested && Validation.isInertRow(row.name) && row.refine == "OFF") {
                    val cell = alignment.inertCell(i, witness) ?: return@forEachIndexed
                    if (DigitEvidence.resolve(ocr.cellImage(panel, cell), qty, cell) == witness) {
                        fixes[i] = DigitFix.InertQuantity(witness)
                    }
                }
            }
            if (singleModel && unique && row.quotedRead && !Validation.isInertRow(row.name) && i !in fixes) {
                val candidate = alignment.anchoredRow(i, qtyWitness[i] ?: qty) ?: return@forEachIndexed
                CellRecheck.read(row, candidate) { ocr.stable(panel, it) }?.let { stable[i] = it }
            }
        }

        val toRefineContested = toRefine != null &&
            cache.values.none { toRefine in it.allNumbers } &&
            Validation.confusableEdits(toRefine).any { edit -> cache.values.any { edit in it.allNumbers } }

        val glyphVeto = GlyphVeto { rowIndex, from, to ->
            val row = rows.getOrNull(rowIndex) ?: return@GlyphVeto false
            val panel = panels[row.sourceImage] ?: return@GlyphVeto false
            val numbers = cache[row.sourceImage] ?: return@GlyphVeto false
            val cell = numbers.cells.filter { it.digits.toLongOrNull() in setOf(from, to) }.singleOrNull()
                ?: return@GlyphVeto false
            GlyphTopology.arbitrate(ocr.cellImage(panel, cell), from.toString(), to.toString()) == from.toString()
        }

        return Result(readings, qtyContested, toRefineContested, glyphVeto, qtyWitness, fixes, alternatives, stable)
    }
}
