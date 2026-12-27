package com.basetool.bpextractor.refinery

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.nio.FloatBuffer
import java.nio.file.Path
import kotlin.math.ceil

/**
 * Classical-OCR digit reader (PP-OCR recognition, CTC, via ONNX Runtime), a decorrelated second
 * opinion on numeric cells the VLM misreads.
 *
 * Reads a single cropped cell only and is never used standalone; the result is filtered to `0-9`.
 * The ONNX session is heavyweight: construct once and reuse; [close] releases it.
 */
class DigitOcr private constructor(
    private val env: OrtEnvironment,
    private val session: OrtSession,
    dictionary: List<String>?,
) : AutoCloseable {

    /**
     * Load from a model file on disk (smoke harnesses / dev).
     *
     * @param dictionary the recognition dictionary, one entry per line; null reads it from the model's
     *   ONNX `character` metadata.
     */
    constructor(modelPath: Path, dictionary: List<String>? = null) : this(
        OrtEnvironment.getEnvironment(),
        OrtEnvironment.getEnvironment().createSession(modelPath.toString(), OrtSession.SessionOptions()),
        dictionary,
    )

    /** Load from in-memory model bytes (the bundled classpath resource — no temp file needed). */
    constructor(modelBytes: ByteArray, dictionary: List<String>? = null) : this(
        OrtEnvironment.getEnvironment(),
        OrtEnvironment.getEnvironment().createSession(modelBytes, OrtSession.SessionOptions()),
        dictionary,
    )

    /**
     * CTC labels: index 0 = blank, then the model's dictionary, then a trailing space (PP-OCR order).
     * Must match the model's output class count, or every digit would shift.
     */
    private val labels: List<String> = buildList {
        add("blank")
        val dict = dictionary
            ?: session.metadata.customMetadata["character"]?.split("\n")
            ?: error("rec model carries no 'character' metadata")
        dict.forEach { add(it.trimEnd('\r')) }
        add(" ")
    }.also { labels ->
        val classes = (session.outputInfo.values.first().info as? TensorInfo)?.shape?.lastOrNull() ?: -1L
        check(classes < 0 || classes == labels.size.toLong()) {
            "rec model has $classes output classes but the dictionary yields ${labels.size} labels"
        }
    }

    /** The model's single input name (PP-OCR rec uses `x`); read it rather than hard-coding. */
    private val inputName: String = session.inputNames.first()

    /** Recognize the digits in a single-line cell crop; "" when no digit is read. */
    fun readNumber(cell: BufferedImage): String = recognize(cell).digits

    /** Decode one cell with the horizontal location of each emitted symbol. */
    internal fun recognize(cell: BufferedImage): Reading {
        val (data, width) = preprocess(cell)
        val shape = longArrayOf(1, 3, IMG_HEIGHT.toLong(), width.toLong())
        OnnxTensor.createTensor(env, FloatBuffer.wrap(data), shape).use { tensor ->
            session.run(mapOf(inputName to tensor)).use { result ->
                @Suppress("UNCHECKED_CAST")
                val preds = (result[0].value as Array<Array<FloatArray>>)[0]
                return decode(preds, labels, cell.width)
            }
        }
    }

    /**
     * PP-OCR rec preprocessing: resize to a fixed height keeping aspect, BGR channel order, normalise
     * to [-1, 1] (`v / 127.5 - 1`), CHW layout. Width is dynamic (the model accepts any), so no
     * right-padding is needed for a single crop.
     */
    private fun preprocess(img: BufferedImage): Pair<FloatArray, Int> {
        val width = maxOf(1, ceil(IMG_HEIGHT.toDouble() * img.width / img.height).toInt())
        val scaled = BufferedImage(width, IMG_HEIGHT, BufferedImage.TYPE_INT_RGB)
        scaled.createGraphics().run {
            setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            drawImage(img, 0, 0, width, IMG_HEIGHT, null)
            dispose()
        }
        val plane = IMG_HEIGHT * width
        val data = FloatArray(3 * plane)
        for (y in 0 until IMG_HEIGHT) {
            for (x in 0 until width) {
                val rgb = scaled.getRGB(x, y)
                val i = y * width + x
                data[i] = (rgb and 0xFF) / 127.5f - 1f
                data[plane + i] = ((rgb shr 8) and 0xFF) / 127.5f - 1f
                data[2 * plane + i] = ((rgb shr 16) and 0xFF) / 127.5f - 1f
            }
        }
        return data to width
    }

    /** A run of one non-blank CTC label, projected onto the unpadded cell in pixels. */
    data class Symbol(val label: String, val left: Double, val right: Double)

    /** Keeps punctuation in the alignment so a mixed cell cannot support a digit repair. */
    data class Reading(val symbols: List<Symbol>) {
        val digits = buildString {
            for (symbol in symbols) {
                val ch = symbol.label.singleOrNull() ?: continue
                if (ch in '0'..'9') append(ch)
            }
        }
    }

    override fun close() = session.close()

    companion object {
        /** Collapses consecutive labels and projects their frame ranges onto the unpadded input. */
        internal fun decode(predictions: Array<FloatArray>, labels: List<String>, width: Int): Reading {
            val symbols = mutableListOf<Symbol>()
            val scale = width.toDouble() / predictions.size.coerceAtLeast(1)
            var previous = 0
            var start = 0
            for (frame in 0..predictions.size) {
                val step = predictions.getOrNull(frame)
                var best = 0
                if (step != null) {
                    for (i in 1 until step.size) if (step[i] > step[best]) best = i
                }
                if (best == previous) continue
                if (previous != 0) symbols += Symbol(labels[previous], start * scale, frame * scale)
                previous = best
                start = frame
            }
            return Reading(symbols)
        }

        /** PP-OCR rec fixed input height (`rec_img_shape = [3, 48, 320]`). */
        private const val IMG_HEIGHT = 48
    }
}
