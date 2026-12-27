package com.basetool.bpextractor.refinery

import java.awt.image.BufferedImage
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/** Distinguishes slashed zeroes and eights in a bright, fixed-pitch numeric cell. */
internal object DigitEvidence {
    private const val MIN_HEIGHT = 8
    private const val MIN_CONTRAST = 80
    private const val INK_FRACTION = 0.6
    private const val MIN_DEPTH = 0.07
    private const val MIN_COMBINED_DEPTH = 0.28
    private const val COUNTER_CORE = 0.25
    private const val COUNTER_RADIUS = 0.23
    private const val STROKE_RADIUS = 0.4
    private const val MIN_SLANT = 0.12
    private const val MAX_STACK_OFFSET = 0.06
    private const val MAX_ALIGNMENT_ERROR = 0.65

    /** Requires a clear counter pair at every disputed position, including digits left unchanged. */
    fun resolve(image: BufferedImage, primary: Long, cell: PanelOcr.NumCell): Long? {
        val text = primary.toString()
        if (primary < 0 || text.length != cell.digits.length || cell.symbols.size != text.length) return null
        val differences = text.indices.filter { text[it] != cell.digits[it] }
        if (differences.isEmpty() || differences.any { text[it] !in "08" || cell.digits[it] !in "08" }) return null
        val ink = Ink(image)
        if (!ink.aligned(cell.symbols)) return null
        val result = text.toCharArray()
        val topology = GlyphTopology.read(image, text.length)
        for (index in differences) {
            val digit = ink.classify(index, text.length) ?: return null
            if (topology != null && topology[index] != '?' && topology[index] != digit) return null
            result[index] = digit
        }
        return result.concatToString().toLongOrNull()
    }

    private class Ink(private val image: BufferedImage) {
        private val pixels = image.getRGB(0, 0, image.width, image.height, null, 0, image.width)
        private val contrast: Int
        private var left = image.width
        private var top = image.height
        private var right = -1
        private var bottom = -1
        private val height get() = bottom - top + 1
        private val width get() = right - left + 1

        init {
            // The green channel retains luminance detail at the edges of the HUD's warm white text.
            for (i in pixels.indices) pixels[i] = (pixels[i] shr 8) and 255
            val dark = pixels.min()
            contrast = pixels.max() - dark
            val threshold = dark + contrast * INK_FRACTION
            for (i in pixels.indices) {
                if (pixels[i] <= threshold) continue
                val x = i % image.width
                val y = i / image.width
                left = minOf(left, x)
                right = maxOf(right, x)
                top = minOf(top, y)
                bottom = maxOf(bottom, y)
            }
        }

        fun aligned(symbols: List<DigitOcr.Symbol>): Boolean {
            if (contrast < MIN_CONTRAST || height < MIN_HEIGHT || left == 0 || right == image.width - 1) return false
            val pitch = width.toDouble() / symbols.size
            if (pitch / height !in 0.5..1.1) return false
            return symbols.withIndex().all { (i, symbol) ->
                val center = (symbol.left + symbol.right) / 2
                abs(center - (left + (i + 0.5) * pitch)) <= MAX_ALIGNMENT_ERROR * pitch
            }
        }

        fun classify(index: Int, count: Int): Char? {
            val pitch = width.toDouble() / count
            val center = left + (index + 0.5) * pitch - 0.5
            val upper = counter(center, pitch, 0.15, 0.42) ?: return null
            val lower = counter(center, pitch, 0.58, 0.85) ?: return null
            if (upper.depth + lower.depth < contrast * MIN_COMBINED_DEPTH) return null
            val shift = (lower.x - upper.x) / pitch
            return when {
                shift >= MIN_SLANT -> '0'
                abs(shift) <= MAX_STACK_OFFSET -> '8'
                else -> null
            }
        }

        private data class Counter(val x: Double, val depth: Int)

        /** A local dark minimum must have brighter strokes on all four sides. */
        private fun counter(center: Double, pitch: Double, start: Double, end: Double): Counter? {
            val x0 = ceil(center - pitch * COUNTER_RADIUS).toInt()
            val x1 = floor(center + pitch * COUNTER_RADIUS).toInt()
            val y0 = top + ceil((height - 1) * start).toInt()
            val y1 = top + floor((height - 1) * end).toInt()
            var best = Int.MAX_VALUE
            var depth = 0
            val radius = (pitch * STROKE_RADIUS).toInt()
            val middle = (top + bottom) / 2
            for (y in y0..y1) {
                for (x in x0..x1) {
                    val value = at(x, y)
                    if (value >= best) continue
                    val ridge = minOf(
                        (maxOf(left, x - radius) until x).maxOf { at(it, y) },
                        (x + 1..minOf(right, x + radius)).maxOf { at(it, y) },
                        ((if (y < middle) top else middle)..<y).maxOf { at(x, it) },
                        (y + 1..if (y < middle) middle else bottom).maxOf { at(x, it) },
                    )
                    if (ridge - value < MIN_DEPTH * contrast) continue
                    best = value
                    depth = ridge - value
                }
            }
            if (depth == 0) return null
            // The darkest pixel can move across a wide counter under JPEG compression.
            val cutoff = best + depth * COUNTER_CORE
            var sum = 0
            var count = 0
            for (y in y0..y1) {
                for (x in x0..x1) {
                    if (at(x, y) <= cutoff) {
                        sum += x
                        count++
                    }
                }
            }
            return Counter(sum.toDouble() / count, depth)
        }

        private fun at(x: Int, y: Int) = pixels[y * image.width + x]
    }
}
