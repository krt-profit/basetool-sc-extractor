package com.basetool.bpextractor.refinery

/** Aligns model rows to OCR cells on one screenshot, preserving ambiguous quantities for review. */
internal class RowAlignment(
    private val rows: List<StitchedRow>,
    private val table: List<NumericTable.Row>,
) {
    fun match(index: Int, quantity: Long): NumericTable.Row? {
        val indexes = rows.indices.filter {
            rows[it].sourceImage == rows[index].sourceImage && PanelValues.toQuantity(rows[it].qty) == quantity
        }
        val candidates = table.indices.filter { table[it].quantity?.value == quantity }
        if (indexes.size != candidates.size || candidates.isEmpty()) return null
        if (candidates.size == 1) return table[candidates.single()]
        val position = candidates[indexes.indexOf(index).takeIf { it >= 0 } ?: return null]
        if (!anchored(index, position)) return null
        val row = table[position]
        val quality = PanelValues.toQuality(rows[index].quality)?.toLong()
        val output = PanelValues.toQuantity(rows[index].yield_)
        return row.takeIf {
            quality != null && quality == it.quality?.value || output != null && output == it.yieldCell?.value
        }
    }

    /** A disputed quantity requires a unique candidate beside an independently matched row. */
    fun alternative(index: Int, witness: Long): PanelOcr.RowReading? = anchoredRow(index, witness)?.reading()

    fun anchoredRow(index: Int, witness: Long): NumericTable.Row? {
        val position = table.indices.singleOrNull { table[it].quantity?.value == witness } ?: return null
        return table[position].takeIf { anchored(index, position) }
    }

    /** Inert quantities can be detected alone when both zero cells are too small. */
    fun inertCell(index: Int, witness: Long): PanelOcr.NumCell? {
        val position = table.indices.singleOrNull { table[it].quantity?.value == witness } ?: return null
        val candidate = table[position]
        if ((candidate.quality?.value ?: 0L) != 0L || (candidate.yieldCell?.value ?: 0L) != 0L) return null
        return candidate.quantity?.takeIf { anchored(index, position) }
    }

    private fun anchored(index: Int, position: Int): Boolean {
        val quantity = table[position].quantity ?: return false
        for (offset in listOf(-1, 1)) {
            val neighbor = rows.getOrNull(index + offset) ?: continue
            if (neighbor.sourceImage != rows[index].sourceImage || neighbor.contested) continue
            val anchor = table.getOrNull(position + offset) ?: continue
            val qty = anchor.quantity ?: continue
            val quality = anchor.quality ?: continue
            if (qty.value != PanelValues.toQuantity(neighbor.qty) ||
                quality.value != PanelValues.toQuality(neighbor.quality)?.toLong()
            ) continue
            if (table.count { it.quantity?.value == qty.value && it.quality?.value == quality.value } != 1) continue
            val distance = (qty.box.cy - quantity.box.cy) * offset
            if (NumericTable.adjacent(distance, qty.box.height)) return true
        }
        return false
    }
}
