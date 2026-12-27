package com.basetool.bpextractor.refinery

import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path

/**
 * Detects and reads SETUP text and numeric cells using two reusable ONNX sessions.
 * Call [close] to release both sessions.
 */
class PanelOcr private constructor(
    private val detector: TextDetector,
    private val reader: DigitOcr,
) : AutoCloseable {

    /** Load both models from files on disk (smoke harnesses / dev). */
    constructor(
        detModel: Path,
        recModel: Path,
        detParams: TextDetector.Params = TextDetector.Params.PP_OCR_V6_SMALL,
        dictionary: List<String>? = null,
    ) : this(TextDetector(detModel, detParams), DigitOcr(recModel, dictionary))

    /** Load both models from in-memory bytes (the bundled classpath resources). */
    constructor(
        detBytes: ByteArray,
        recBytes: ByteArray,
        detParams: TextDetector.Params,
        dictionary: List<String>?,
    ) : this(TextDetector(detBytes, detParams), DigitOcr(recBytes, dictionary))

    /** One recognized numeric cell: its detected box and the digits read from it. */
    data class NumCell(
        val box: TextDetector.Box,
        val digits: String,
        val symbols: List<DigitOcr.Symbol> = emptyList(),
        internal val rectified: BufferedImage? = null,
    ) {
        val value: Long get() = digits.toLong()
        val cx: Int get() = box.cx
    }

    /** One table row's numeric columns as read by OCR; any column may be absent. */
    data class RowReading(val quality: Long?, val qty: Long?, val yield_: Long?)

    /**
     * Everything one panel yields in a single detect-and-recognize pass: the per-row [RowReading]s, the
     * QTY-column values including lone cells [readRows] drops, every numeric value on the panel, and the
     * recognized cells with their boxes.
     */
    data class PanelNumbers(
        val rows: List<RowReading>,
        val qtyColumn: List<Long>,
        val allNumbers: Set<Long>,
        val cells: List<NumCell> = emptyList(),
        val table: List<NumericTable.Row> = emptyList(),
    )

    internal fun words(image: BufferedImage): List<SetupWord> = detector.detect(image).mapNotNull { box ->
        val reading = reader.recognize(crop(image, box))
        val text = reading.symbols.joinToString("") { it.label }.trim()
        if (text.isEmpty()) null else SetupWord(box, text, reading.symbols)
    }

    internal fun readDigits(image: BufferedImage): String? {
        val read = reader.recognize(image)
        return read.digits.takeIf { it.isNotEmpty() && it.length == read.symbols.size }
    }

    /** Detect + recognize every numeric cell in the panel (unordered). */
    private fun numericCells(panel: BufferedImage): List<NumCell> =
        detector.detect(panel).mapNotNull { box ->
            val result = reader.recognize(crop(panel, box))
            if (result.digits.isEmpty()) null else NumCell(box, result.digits, result.symbols)
        }

    /** Reads the table and fills isolated gaps without changing the raw detection grid. */
    fun readPanel(panel: BufferedImage): PanelNumbers {
        val cells = numericCells(panel)
        val allNumbers = cells.mapNotNull { it.digits.toLongOrNull() }.toSet()
        val rows = clusterRows(cells)
        val cols = dataColumns(rows) ?: return PanelNumbers(emptyList(), emptyList(), allNumbers, cells)
        val table = NumericTable.read(rows, cols) { box, visible ->
            val rectified = CellGeometry.rectify(panel, box, visible.first().box, visible.last().box)
            val image = rectified ?: crop(panel, box)
            if (image.width != box.width || image.height != box.height || !NumericTable.hasDigitHeight(image)) {
                return@read null
            }
            val result = reader.recognize(image)
            NumCell(box, result.digits, result.symbols, rectified)
        }
        val readings = table.mapNotNull { it.reading() }
        val qtyColumn = table.mapNotNull { it.quantity?.value }
        return PanelNumbers(readings, qtyColumn, allNumbers, cells, table)
    }

    internal fun stable(panel: BufferedImage, cell: NumCell): Boolean =
        cell.symbols.size == cell.digits.length &&
            CellRecheck.stable(cellImage(panel, cell), cell.digits, reader::readNumber)

    /** The pixels of one recognized [cell] in [panel], clamped to the panel. */
    fun cellImage(panel: BufferedImage, cell: NumCell): BufferedImage = cell.rectified ?: crop(panel, cell.box)

    /**
     * Read the panel into rows of numeric cells (top→bottom rows, left→right cells) — the raw grid
     * used by the smoke harness. Boxes whose recognition yields no digits are dropped.
     */
    fun readNumericGrid(panel: BufferedImage): List<List<NumCell>> =
        clusterRows(numericCells(panel)).map { row -> row.sortedBy { it.box.x0 } }

    /**
     * Reads the panel into per-row QUALITY/QTY/YIELD readings, one [RowReading] per data row from top to
     * bottom. The data columns are the three most-populated x-clusters (left to right QUALITY, QTY,
     * YIELD); a data row carries QUALITY and QTY.
     */
    fun readRows(panel: BufferedImage): List<RowReading> = readPanel(panel).rows

    /**
     * The three data-column x-centres (sorted L→R) or null when the panel has too few cells. Cell
     * centres from multi-cell rows are clustered by gaps > [COL_GAP]; the three largest clusters by
     * membership are the data columns (the header's two stray cells form low-membership clusters).
     */
    private fun dataColumns(rows: List<List<NumCell>>): List<Int>? {
        val xs = rows.filter { it.size >= 2 }.flatten().map { it.cx }.sorted()
        if (xs.size < 3) return null
        val clusters = mutableListOf(mutableListOf(xs.first()))
        for (x in xs.drop(1)) {
            if (x - clusters.last().last() > COL_GAP) clusters += mutableListOf(x)
            else clusters.last() += x
        }
        if (clusters.size < 3) return null
        return clusters.sortedByDescending { it.size }.take(3)
            .map { it.average().toInt() }
            .sorted()
    }

    /**
     * Cluster cells into table rows by vertical overlap: sorted top→bottom, a cell joins the
     * current row while its box overlaps that row's y-span by more than [ROW_OVERLAP] of its own
     * height, otherwise it starts a new row.
     */
    private fun clusterRows(cells: List<NumCell>): List<List<NumCell>> {
        if (cells.isEmpty()) return emptyList()
        val sorted = cells.sortedBy { it.box.cy }
        val rows = mutableListOf<MutableList<NumCell>>()
        var top = sorted.first().box.y0
        var bot = sorted.first().box.y1
        var current = mutableListOf(sorted.first())
        for (cell in sorted.drop(1)) {
            val overlap = minOf(bot, cell.box.y1) - maxOf(top, cell.box.y0)
            if (overlap > ROW_OVERLAP * cell.box.height) {
                current += cell
                top = minOf(top, cell.box.y0)
                bot = maxOf(bot, cell.box.y1)
            } else {
                rows += current
                current = mutableListOf(cell)
                top = cell.box.y0
                bot = cell.box.y1
            }
        }
        rows += current
        return rows.map { row -> row.sortedBy { it.box.x0 } }
    }

    private fun crop(img: BufferedImage, box: TextDetector.Box): BufferedImage {
        val x = box.x0.coerceIn(0, img.width - 1)
        val y = box.y0.coerceIn(0, img.height - 1)
        val w = box.width.coerceIn(1, img.width - x)
        val h = box.height.coerceIn(1, img.height - y)
        return img.getSubimage(x, y, w, h)
    }

    override fun close() {
        detector.close()
        reader.close()
    }

    companion object {
        /** Min fraction of a cell's height that must overlap a row's y-span to join it. */
        private const val ROW_OVERLAP = 0.4

        /** Max x-gap (px) within one column cluster before a new column starts. */
        private const val COL_GAP = 40

        /** Load from two model files on disk with the bundled detector parameters; null when either is missing. */
        fun fromFiles(detModel: Path, recModel: Path, dictionary: List<String>? = null): PanelOcr? =
            if (Files.isRegularFile(detModel) && Files.isRegularFile(recModel)) {
                PanelOcr(detModel, recModel, dictionary = dictionary)
            } else {
                null
            }
    }
}
