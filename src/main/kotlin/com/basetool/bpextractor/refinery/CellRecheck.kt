package com.basetool.bpextractor.refinery

import java.awt.image.BufferedImage
import kotlin.math.roundToInt

/** Checks sensitivity to the background glow and to the detector's crop boundaries. */
internal object CellRecheck {
    private const val GREEN_FLOOR = 90
    private const val GAIN = 2
    private const val BORDER_FRACTION = 0.2
    private const val GRAY_RGB = 0x010101

    fun stable(image: BufferedImage, digits: String, read: (BufferedImage) -> String): Boolean {
        return read(contrast(image)) == digits && read(padded(image)) == digits
    }

    fun contrast(image: BufferedImage): BufferedImage {
        val contrast = BufferedImage(image.width, image.height, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until image.height) for (x in 0 until image.width) {
            val green = (image.getRGB(x, y) ushr 8) and 0xff
            val channel = ((green - GREEN_FLOOR) * GAIN).coerceIn(0, 255)
            contrast.setRGB(x, y, channel * GRAY_RGB)
        }
        return contrast
    }

    fun padded(image: BufferedImage): BufferedImage {
        val pad = (image.height * BORDER_FRACTION).roundToInt().coerceAtLeast(1)
        val padded = BufferedImage(image.width + 2 * pad, image.height + 2 * pad, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until padded.height) for (x in 0 until padded.width) {
            val px = (x - pad).coerceIn(0, image.width - 1)
            val py = (y - pad).coerceIn(0, image.height - 1)
            padded.setRGB(x, y, image.getRGB(px, py))
        }
        return padded
    }

    /** Recheck every disputed cell of a quoted row with a known yield or explicit OFF marker. */
    fun read(row: StitchedRow, candidate: NumericTable.Row, stable: (PanelOcr.NumCell) -> Boolean): PanelOcr.RowReading? {
        val reading = candidate.reading() ?: return null
        val quality = PanelValues.toQuality(row.quality)?.toLong() ?: return null
        val qty = PanelValues.toQuantity(row.qty) ?: return null
        val output = PanelValues.toQuantity(row.yield_)
        if (output == null && row.yield_ != "--" || (output == null) != (reading.yield_ == null)) return null
        val disputes = listOfNotNull(
            candidate.quality?.takeIf { it.value != quality },
            candidate.quantity?.takeIf { it.value != qty },
            candidate.yieldCell?.takeIf { it.value != output },
        )
        return reading.takeIf { disputes.isNotEmpty() && disputes.all(stable) }
    }
}
