package com.basetool.bpextractor.refinery

import kotlin.math.abs

/** Resolves a disputed quoted cell when the verifier, OCR and a larger same-material row agree. */
internal object QuotedRowRepair {
    private const val ROUNDING_MARGIN = 1.5
    private const val MIN_DISCREPANCY = 2.0

    fun confirm(
        check: CrossModelVerify.Outcome,
        ocr: OcrCrossCheck.Result,
    ): CrossModelVerify.Outcome {
        if (!check.comparable || check.contested.isEmpty()) return check
        val confirmed = check.contested.filter { i ->
            val primary = check.rows[i]
            val second = check.secondaryRows.getOrNull(i) ?: return@filter false
            if (!primary.quotedRead || !second.quotedRead || second.contested ||
                primary.refine != "ON" || second.refine != "ON" ||
                Validation.foldMaterial(primary.name) != Validation.foldMaterial(second.name)
            ) return@filter false
            val observed = ocr.alternatives[i] ?: ocr.readings[i] ?: return@filter false
            if (!matches(second, observed) || primary.quality != second.quality) return@filter false
            val before = amounts(primary) ?: return@filter false
            val after = amounts(second) ?: return@filter false
            val (from, to) = when {
                before.qty == after.qty -> before.output to after.output
                before.output == after.output -> before.qty to after.qty
                else -> return@filter false
            }
            to in Validation.confusableEdits(from) && !ocr.glyphVeto.contradicts(i, from, to) &&
                supported(check.rows, ocr, i, before, after)
        }.toSet()
        if (confirmed.isEmpty()) return check
        val rows = check.rows.mapIndexed { i, row ->
            if (i !in confirmed) row
            else row.copy(qty = check.secondaryRows[i].qty, yield_ = check.secondaryRows[i].yield_)
        }
        return check.copy(rows = rows, corrected = check.corrected + confirmed, contested = check.contested - confirmed)
    }

    private data class Amounts(val qty: Long, val output: Long) {
        fun error(rate: Double): Double = abs(output - qty * rate)
    }

    private fun amounts(row: StitchedRow): Amounts? {
        val qty = PanelValues.toQuantity(row.qty) ?: return null
        val output = PanelValues.toQuantity(row.yield_) ?: return null
        return if (output in 1..qty) Amounts(qty, output) else null
    }

    private fun matches(row: StitchedRow, observed: PanelOcr.RowReading): Boolean =
        observed.quality != null && observed.quality == PanelValues.toQuality(row.quality)?.toLong() &&
            observed.qty == PanelValues.toQuantity(row.qty) && observed.yield_ == PanelValues.toQuantity(row.yield_)

    /** Larger batches limit the rounding error when projecting their yield rate onto a smaller one. */
    private fun supported(
        rows: List<StitchedRow>,
        ocr: OcrCrossCheck.Result,
        index: Int,
        before: Amounts,
        after: Amounts,
    ): Boolean {
        val name = Validation.foldMaterial(rows[index].name)
        var found = false
        for ((i, reading) in ocr.readings) {
            if (i == index) continue
            val peer = rows[i]
            if (!peer.quotedRead || peer.contested || peer.refine != "ON" ||
                name != Validation.foldMaterial(peer.name) || !matches(peer, reading)
            ) continue
            val batch = amounts(peer) ?: continue
            if (batch.qty < maxOf(before.qty, after.qty)) continue
            val rate = batch.output.toDouble() / batch.qty
            if (before.error(rate) <= MIN_DISCREPANCY || after.error(rate) > ROUNDING_MARGIN) return false
            found = true
        }
        return found
    }
}
