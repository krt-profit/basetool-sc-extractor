package com.basetool.bpextractor.refinery

import com.basetool.bpextractor.refinery.PanelOcr.NumCell
import java.awt.image.BufferedImage
import kotlin.math.abs

/** Locates numeric columns and rereads isolated detector misses inside a regular table. */
object NumericTable {
    private const val COLUMN_TOLERANCE = 45
    private const val MIN_ROW_SPACING = 2
    private const val MAX_ROW_SPACING = 6
    private const val MAX_DRIFT = 0.15
    private const val HALF_CELL = 0.4

    /** Cells retain their pixel boxes even when a row is incomplete. */
    data class Row(val quality: NumCell?, val quantity: NumCell?, val yieldCell: NumCell?) {
        fun reading(): PanelOcr.RowReading? {
            if (quality == null || quantity == null) return null
            return PanelOcr.RowReading(quality.value, quantity.value, yieldCell?.value)
        }
    }

    internal fun read(
        lines: List<List<NumCell>>,
        centers: List<Int>,
        recognize: (TextDetector.Box, List<NumCell>) -> NumCell?,
    ): List<Row> {
        val pitch = minOf(centers[1] - centers[0], centers[2] - centers[1])
        val columns = lines.map { line ->
            line.filter { it.digits.toLongOrNull() != null }
                .groupBy { cell -> centers.indices.minBy { abs(cell.cx - centers[it]) } }
                .mapValues { (index, cells) -> cells.filter { abs(it.cx - centers[index]) < COLUMN_TOLERANCE } }
        }
        val anchors = columns.filter { line -> line.values.count { it.size == 1 } >= 2 }
        return columns.map { line ->
            val cells = centers.indices.map { line[it]?.singleOrNull() }.toMutableList()
            val missing = centers.indices.singleOrNull { cells[it] == null }
            if (missing != null && line[missing].isNullOrEmpty()) {
                val column = anchors.mapNotNull { it[missing]?.singleOrNull() }
                val visible = cells.filterNotNull()
                val box = inferBox(visible, column, pitch)
                if (box != null) {
                    val read = recognize(box, visible)
                    if (read != null && read.digits.toLongOrNull() != null && read.digits.length == read.symbols.size) {
                        cells[missing] = read
                    }
                }
            }
            Row(cells[0], cells[1], cells[2])
        }
    }

    /** Rejects the narrow horizontal strokes of an absent yield before recognition. */
    internal fun hasDigitHeight(image: BufferedImage): Boolean {
        var occupied = 0
        for (y in 0 until image.height) {
            if ((0 until image.width).any { x -> ((image.getRGB(x, y) shr 8) and 255) >= 160 }) occupied++
        }
        return occupied >= image.height * 0.35
    }

    internal fun adjacent(distance: Int, height: Int): Boolean =
        distance in MIN_ROW_SPACING * height..MAX_ROW_SPACING * height

    private fun inferBox(
        visible: List<NumCell>,
        anchors: List<NumCell>,
        pitch: Int,
    ): TextDetector.Box? {
        if (anchors.size < 2) return null
        val height = visible.maxOf { it.box.height }
        val y = visible.map { it.box.cy }.average().toInt()
        if (height <= 0 || pitch < MIN_ROW_SPACING * height) return null
        val nearby = anchors.filter { anchor ->
            adjacent(abs(anchor.box.cy - y), height) && abs(anchor.box.height - height) < height / 2
        }
        val reference = nearby.minByOrNull { abs(it.box.cy - y) } ?: return null
        val x = reference.cx
        if (visible.any { abs(it.cx - x) < pitch * (1 - MAX_DRIFT) }) return null
        if (anchors.count { abs(it.cx - x) < MAX_DRIFT * pitch } < 2) return null
        val halfWidth = (pitch * HALF_CELL).toInt()
        return TextDetector.Box(x - halfWidth, y - height / 2, x + halfWidth, y + height / 2)
    }
}
