package com.basetool.bpextractor.refinery

import com.basetool.bpextractor.refinery.TextDetector.Box
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import kotlin.math.abs
import kotlin.math.roundToInt

/** Rectifies a missing middle cell when both neighbouring text boxes describe the same tilt. */
internal object CellGeometry {
    private const val MIN_RISE = 0.2
    private const val MAX_RISE = 0.6
    private const val MAX_HEIGHT_DRIFT = 0.15

    /** Interpolates the upper and lower edges across the gap. A null result keeps the rectangular crop. */
    fun rectify(panel: BufferedImage, box: Box, left: Box, right: Box): BufferedImage? {
        if (box.x0 < left.x1 || box.x1 > right.x0 || box.x0 < 0 || box.x1 > panel.width) return null
        val topRise = right.y0 - left.y0
        val bottomRise = right.y1 - left.y1
        if (topRise * bottomRise <= 0 || abs(left.height - right.height) > MAX_HEIGHT_DRIFT * box.height) return null
        val range = MIN_RISE * box.height..MAX_RISE * box.height
        if (abs(topRise).toDouble() !in range || abs(bottomRise).toDouble() !in range) return null
        if (minOf(left.y0, right.y0) < 0 || maxOf(left.y1, right.y1) > panel.height) return null

        val image = BufferedImage(box.width, box.height, BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            for (x in 0 until box.width) {
                val sourceX = box.x0 + x
                val fraction = (sourceX - left.cx).toDouble() / (right.cx - left.cx)
                val top = left.y0 + (fraction * topRise).roundToInt()
                val bottom = left.y1 + (fraction * bottomRise).roundToInt()
                g.drawImage(panel, x, 0, x + 1, image.height, sourceX, top, sourceX + 1, bottom, null)
            }
        } finally {
            g.dispose()
        }
        return image
    }
}
