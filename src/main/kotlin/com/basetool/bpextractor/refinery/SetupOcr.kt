package com.basetool.bpextractor.refinery

import java.awt.image.BufferedImage

/** Reads a SETUP panel without calls to a language model. */
internal class SetupOcr(private val engine: PanelOcr) {
    data class Read(val panel: PanelRead, val uncertain: Set<Int>)

    fun location(image: BufferedImage): String? = SetupLayout.location(engine.words(image))

    fun read(image: BufferedImage): Read? {
        val grid = SetupLayout.find(engine.words(image)) ?: return null
        val uncertain = mutableSetOf<Int>()
        val rows = grid.materials.mapIndexed { index, name ->
            val cells = Cells(image, grid, name)
            val material = MaterialNames.clean(canonicalName(name.text))
            val inert = Validation.isInertRow(material)
            val quality = if (inert) "0" else cells.number(-1)
            val quantity = cells.number(0)
            val output = when {
                !grid.quoted -> "--"
                inert -> "0"
                else -> cells.number(1)
            }
            val toggle = when {
                inert -> "OFF"
                output != null && output != "--" && output != "0" -> "ON"
                else -> cells.toggle()
            }
            val yieldText = output ?: "--".takeIf { toggle == "OFF" }
            if (cells.uncertain || quantity == null || quality == null || yieldText == null || toggle == "?") {
                uncertain += index
            }
            PanelRow(material, quality, quantity, yieldText, toggle, false)
        }
        return Read(grid.panel(rows), uncertain)
    }

    private inner class Cells(
        private val image: BufferedImage,
        private val grid: SetupLayout,
        private val name: SetupWord,
    ) {
        var uncertain = false
            private set

        fun number(offset: Int): String? {
            val word = grid.cell(name, offset)
            if (word != null && word.text.all(Char::isDigit) && word.text.toLongOrNull() != null) {
                if (offset == -1 && '8' in word.text) return checkQuality(word)
                return word.text
            }
            val crop = columnImage(offset) ?: return null
            if (!NumericTable.hasDigitHeight(crop)) return null
            uncertain = true
            val tight = columnImage(offset, TIGHT_HEIGHT)?.let(engine::readDigits)
            if (tight != null && tight == columnImage(offset, CHECK_HEIGHT)?.let(engine::readDigits)) return tight
            return engine.readDigits(crop)
        }

        private fun checkQuality(word: SetupWord): String {
            val cell = PanelOcr.NumCell(word.box, word.text, word.symbols)
            val crop = engine.cellImage(image, cell)
            val contrast = engine.readDigits(CellRecheck.contrast(crop))
            val padded = engine.readDigits(CellRecheck.padded(crop))
            if (contrast != word.text || padded != word.text) uncertain = true
            if (contrast != null && contrast == padded && contrast != word.text &&
                contrast.toLongOrNull() in Validation.confusableEdits(cell.value)
            ) return contrast
            for (i in word.text.indices) {
                if (word.text[i] != '8' || i == 0) continue
                val alternate = word.text.replaceRange(i, i + 1, "0").toLong()
                if (DigitEvidence.resolve(crop, alternate, cell) == alternate) {
                    uncertain = true
                    return alternate.toString()
                }
            }
            return word.text
        }

        private fun columnImage(offset: Int, height: Double = CELL_HEIGHT): BufferedImage? {
            val w = (grid.pitch * CELL_WIDTH).toInt()
            val h = (grid.pitch * height).toInt()
            val x = grid.column(offset) - w / 2
            val y = name.y + DIGIT_BASELINE_OFFSET - h / 2
            if (w <= 0 || h <= 0 || x < 0 || y < 0 || x + w > image.width || y + h > image.height) return null
            return image.getSubimage(x, y, w, h)
        }

        /** The switch knob is brighter and wider than the frame on the selected side. */
        fun toggle(): String {
            val region = columnImage(2) ?: return "?"
            var left = 0
            var right = 0
            for (y in 0 until region.height) for (x in 0 until region.width) {
                val rgb = region.getRGB(x, y)
                if (((rgb ushr 16) and 255) < KNOB_RED || (rgb and 255) > KNOB_BLUE) continue
                if (x < region.width / 2) left++ else right++
            }
            val minimum = region.width * region.height * MIN_KNOB_AREA
            return when {
                left > right * KNOB_RATIO && left > minimum -> "OFF"
                right > left * KNOB_RATIO && right > minimum -> "ON"
                else -> "?"
            }
        }
    }

    companion object {
        const val MODEL = "PP-OCRv6_small"
        private const val DIGIT_BASELINE_OFFSET = 1
        private const val CELL_WIDTH = 0.76
        private const val CELL_HEIGHT = 0.30
        private const val TIGHT_HEIGHT = 0.24
        private const val CHECK_HEIGHT = 0.26
        private const val KNOB_RED = 170
        private const val KNOB_BLUE = 150
        private const val KNOB_RATIO = 1.5
        private const val MIN_KNOB_AREA = 0.035

        private val suffix = Regex("""\s*[(\[](ORE|RAW)[)\]]$""")

        internal fun canonicalName(raw: String): String {
            val name = raw.trim().uppercase()
            if (name == "INERTMATERIALS") return "INERT MATERIALS"
            if (name.startsWith("INERT ") && Validation.isInertRow(name)) return "INERT MATERIALS"
            return suffix.replace(name) { " (${it.groupValues[1]})" }
        }
    }
}
