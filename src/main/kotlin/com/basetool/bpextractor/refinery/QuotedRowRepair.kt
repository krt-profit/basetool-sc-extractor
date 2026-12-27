package com.basetool.bpextractor.refinery

import com.basetool.bpextractor.refinery.model.RefineryExtractGood
import kotlin.math.abs

/** Resolves quoted amounts against OCR and a same-material yield rate. */
internal object QuotedRowRepair {
    private const val ROUNDING_MARGIN = 1.5
    private const val MIN_DISCREPANCY = 2.0
    private val THREE_DIGIT_QUALITY = 100L..999L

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
            supported(check.rows, ocr, i, before, after)
        }.toSet()
        if (confirmed.isEmpty()) return check
        val rows = check.rows.mapIndexed { i, row ->
            if (i !in confirmed) row
            else row.copy(qty = check.secondaryRows[i].qty, yield_ = check.secondaryRows[i].yield_)
        }
        return check.copy(rows = rows, corrected = check.corrected + confirmed, contested = check.contested - confirmed)
    }

    /** Single-model repairs require stable cell reads and must preserve the one-sided header bound. */
    fun recheckAmounts(
        stitch: StitchResult,
        goods: MutableList<RefineryExtractGood>,
        ocr: OcrCrossCheck.Result,
    ): Boolean {
        var changed = false
        val total = PanelValues.toQuantity(stitch.toRefine)
        for ((i, observed) in ocr.stable) {
            val row = stitch.rows[i]
            val good = goods[i]
            if (!row.quotedRead || !good.refine || good.quality?.toLong() != observed.quality) continue
            val before = amounts(row) ?: continue
            val after = Amounts(observed.qty ?: continue, observed.yield_ ?: continue)
            if (after.output !in 1..after.qty || !supported(stitch.rows, ocr, i, before, after, rechecked = true)) continue
            val corrected = good.copy(
                inputQuantity = after.qty,
                outputQuantity = after.output,
                confidence = minOf(good.confidence, Validation.CONFIDENCE_OCR_CORRECTED),
            )
            if (after.qty > before.qty) {
                if (total == null || ocr.toRefineContested) continue
                val proposed = goods.map { if (it.rowIndex == i) corrected else it }
                if (Validation.sumMismatch(proposed, total)) continue
            }
            goods[i] = corrected
            changed = true
        }
        return changed
    }

    /** Both amounts must agree after independent checksum and yield repairs. */
    fun recheckQuality(
        stitch: StitchResult,
        goods: MutableList<RefineryExtractGood>,
        ocr: OcrCrossCheck.Result,
    ): Boolean {
        var changed = false
        for ((i, observed) in ocr.stable) {
            val good = goods[i]
            val from = good.quality?.toLong() ?: continue
            val to = observed.quality ?: continue
            if (from == to || from !in THREE_DIGIT_QUALITY || to !in THREE_DIGIT_QUALITY || stitch.rows[i].contested ||
                i in ocr.digitFixes || good.inputQuantity != observed.qty || good.outputQuantity != observed.yield_ ||
                ocr.glyphVeto.contradicts(i, from, to)
            ) continue
            val a = from.toString()
            val b = to.toString()
            val digit = a.indices.singleOrNull { a[it] != b[it] } ?: continue
            if (to !in Validation.confusableEdits(from) && !(a[digit] == '9' && b[digit] == '3')) continue
            goods[i] = good.copy(
                quality = to.toInt(),
                confidence = minOf(good.confidence, Validation.CONFIDENCE_OCR_CORRECTED),
            )
            changed = true
        }
        return changed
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

    /** Limit rounding amplification from a smaller reference batch to threefold for rechecked yields. */
    private const val MAX_YIELD_PROJECTION = 3

    private fun supported(
        rows: List<StitchedRow>,
        ocr: OcrCrossCheck.Result,
        index: Int,
        before: Amounts,
        after: Amounts,
        rechecked: Boolean = false,
    ): Boolean {
        val (from, to) = when {
            before.qty == after.qty -> before.output to after.output
            before.output == after.output -> before.qty to after.qty
            else -> return false
        }
        if (to !in Validation.confusableEdits(from) || ocr.glyphVeto.contradicts(index, from, to)) return false
        val projection = if (rechecked && before.qty == after.qty) MAX_YIELD_PROJECTION else 1
        val name = Validation.foldMaterial(rows[index].name)
        var found = false
        for ((i, reading) in ocr.readings) {
            if (i == index) continue
            val peer = rows[i]
            if (!peer.quotedRead || peer.contested || peer.refine != "ON" ||
                name != Validation.foldMaterial(peer.name) || !matches(peer, reading)
            ) continue
            val batch = amounts(peer) ?: continue
            if (batch.qty * projection < maxOf(before.qty, after.qty)) continue
            val rate = batch.output.toDouble() / batch.qty
            if (before.error(rate) <= MIN_DISCREPANCY || after.error(rate) > ROUNDING_MARGIN) return false
            found = true
        }
        return found
    }
}
