package com.basetool.bpextractor.refinery

import kotlin.math.abs
import kotlin.math.roundToInt

internal data class SetupWord(
    val box: TextDetector.Box,
    val text: String,
    val symbols: List<DigitOcr.Symbol> = emptyList(),
) {
    val x get() = box.cx
    val y get() = box.cy
    val label get() = text.uppercase().filter(Char::isLetter)
}

/** The table grid uses the distance between QTY and YIELD as its unit. */
internal class SetupLayout private constructor(
    private val words: List<SetupWord>,
    val x: Int,
    val y: Int,
    val pitch: Double,
) {
    fun column(offset: Int) = x + (pitch * offset).roundToInt()
    private fun dx(word: SetupWord) = (word.x - x) / pitch
    private fun dy(word: SetupWord) = (word.y - y) / pitch

    val materials = words.filter {
        dx(it) in -4.25..-1.6 && dy(it) in 0.32..5.25 &&
            it.text.count(Char::isLetter) >= 3 && !it.label.endsWith("COST")
    }.sortedBy { it.y }

    fun cell(name: SetupWord, offset: Int): SetupWord? = words.singleOrNull {
        abs(it.y - name.y) < pitch * 0.24 && abs(dx(it) - offset) < 0.4
    }

    private fun total(range: ClosedFloatingPointRange<Double>) = words.singleOrNull {
        dx(it) in range && dy(it) in -3.85..-2.85 && it.text.all(Char::isDigit)
    }?.text

    private fun field(left: Double, right: Double, top: Double, bottom: Double, accept: (String) -> Boolean) =
        words.singleOrNull { dx(it) in left..right && dy(it) in top..bottom && accept(it.text) }?.text

    val cta = field(-0.5, 2.2, 7.0, 9.0) { it.uppercase() in buttons }
    val cost = field(-0.75, 1.8, 5.2, 6.45) { PanelValues.toCost(it) != null }
    val duration = field(-0.75, 2.3, 6.1, 7.9) { PanelValues.toDurationMinutes(it) != null }
    val quoted = when (cta?.uppercase()) {
        "GET QUOTE", "ANGEBOT EINHOLEN" -> false
        "CONFIRM", "BESTÄTIGEN" -> true
        else -> cost != null || duration != null || materials.any { cell(it, 1)?.text?.toLongOrNull()?.let { n -> n > 0 } == true }
    }

    fun panel(rows: List<PanelRow>) = PanelRead(
        method = field(-4.3, -0.5, -2.13, -1.26) { it.length >= 3 && it.any(Char::isLetter) }?.uppercase(),
        quoted = quoted,
        inManifest = total(-3.55..-1.8),
        toRefine = total(-0.4..1.7),
        totalCost = cost.takeIf { quoted },
        processingTime = duration.takeIf { quoted },
        cta = cta,
        rows = rows,
    )

    companion object {
        private val buttons = setOf("CONFIRM", "GET QUOTE", "BESTÄTIGEN", "ANGEBOT EINHOLEN")
        private const val MATERIAL_TO_SWITCH = 5.7

        fun find(words: List<SetupWord>): SetupLayout? {
            val name = words.firstOrNull {
                it.label.contains("SELECTED") || it.label.contains("AUSGEWÄHLT")
            } ?: return null
            val headers = words.filter { abs(it.y - name.y) <= name.box.height && it.x > name.x }
            val switch = headers.firstOrNull { it.label in setOf("REFINE", "VEREDELN", "RAFFINIEREN") } ?: return null
            val qty = headers.firstOrNull { it.label in setOf("QTY", "OTY", "MENGE") }
            val pitch = if (qty == null) (switch.x - name.x) / MATERIAL_TO_SWITCH else (switch.x - qty.x) / 2.0
            if (pitch < name.box.height || pitch <= 0) return null
            val x = qty?.x ?: (switch.x - 2 * pitch).roundToInt()
            return SetupLayout(words, x, name.y, pitch).takeIf { it.materials.isNotEmpty() }
        }

        /** Join station-name fragments on the first line below the optional system label. */
        fun location(words: List<SetupWord>): String? {
            val candidates = words.filter {
                it.text.count(Char::isLetter) >= 3 && !it.label.contains("REFINERY") &&
                    !it.label.contains("STATIONPROFILE") && !it.label.contains("WORKORDER") &&
                    !it.label.contains("SPECIALIZATIONS")
            }
            val first = candidates.minByOrNull { it.y } ?: return null
            return candidates.filter { abs(it.y - first.y) <= first.box.height / 2 }
                .sortedBy { it.x }.joinToString(" ") { it.text }.uppercase().trim()
        }
    }
}
