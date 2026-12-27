package com.basetool.bpextractor.refinery

import java.awt.image.BufferedImage

/** Asks the selected readers about uncertain captures, retaining the OCR evidence on disagreement. */
internal class OcrAssistance(
    private val models: List<String>,
    private val read: (String, BufferedImage) -> PanelRead?,
    private val unload: (String) -> Unit,
    private val isActive: () -> Boolean,
) {
    val used = linkedSetOf<String>()
    private val pending = linkedMapOf<String, Set<Int>>()
    private val affected = mutableMapOf<String, Set<Int>>()
    private val disputed = mutableSetOf<String>()

    fun register(name: String, result: SetupOcr.Read?) {
        val uncertain = result?.uncertain.orEmpty()
        if (result != null && uncertain.isEmpty()) return
        pending[name] = uncertain
        affected[name] = uncertain
    }

    /** Checks one model at a time to avoid keeping both language models in memory. */
    fun check(
        panels: Map<String, BufferedImage>,
        reads: MutableList<ImageRead>,
        listener: PipelineListener,
    ) {
        for (model in models) {
            if (pending.isEmpty()) break
            try {
                for ((index, entry) in panels.entries.withIndex()) {
                    val (name, image) = entry
                    val uncertain = pending[name] ?: continue
                    if (!isActive()) throw PipelineCancelledException()
                    listener.onStage(index, name, PipelineStage.VERIFY)
                    used += model
                    val proposal = try {
                        read(model, image)
                    } catch (e: PipelineCancelledException) {
                        throw e
                    } catch (e: Exception) {
                        listener.onLog("⚠ Verify — $model unavailable: ${e.message}")
                        break
                    }
                    if (!isActive()) throw PipelineCancelledException()
                    if (proposal == null || proposal.rows.none { !it.partial && PanelValues.toQuantity(it.qty) != null }) continue
                    val position = reads.indexOfFirst { it.imageName == name }
                    if (position < 0) {
                        val insert = panels.keys.take(index).count { key -> reads.any { it.imageName == key } }
                        reads.add(insert, ImageRead(name, proposal))
                        pending.remove(name)
                        continue
                    }
                    val current = reads[position].panel
                    val merged = resolve(current, proposal, uncertain)
                    reads[position] = ImageRead(name, merged.panel)
                    if (merged.uncertain.isEmpty()) {
                        pending.remove(name)
                        disputed.remove(name)
                    } else {
                        disputed += name
                        pending[name] = merged.uncertain
                    }
                }
            } finally {
                if (model in used) unload(model)
            }
        }
    }

    fun flag(order: ValidatedOrder, reads: List<ImageRead>): ValidatedOrder {
        if (affected.isEmpty()) return order
        val warnings = order.warnings + ExtractWarning.OCR_REVIEW
        val flagged = reads.associate { read ->
            val indices = affected[read.imageName]
            read.imageName to read.panel.rows.filterIndexed { index, _ ->
                indices != null && (indices.isEmpty() || index in indices)
            }
        }
        val goods = order.goods.map { good ->
            val review = flagged[good.sourceImage].orEmpty().any { row ->
                row.name == good.rawMaterialName && PanelValues.toQuantity(row.qty) == good.inputQuantity
            }
            if (review) good.copy(confidence = minOf(good.confidence, Validation.CONFIDENCE_OCR_CORRECTED)) else good
        }
        val average = if (goods.isEmpty()) 0.0 else goods.sumOf { it.confidence } / goods.size
        return order.copy(
            goods = goods,
            warnings = if (disputed.isNotEmpty()) warnings + ExtractWarning.VERIFY_MISMATCH else warnings,
            layoutConfidence = minOf(order.layoutConfidence, average),
        )
    }

    companion object {
        /** Fill blanks only on a matching row with an independent numeric anchor. */
        fun resolve(current: PanelRead, proposal: PanelRead, uncertain: Set<Int>): SetupOcr.Read {
            if (current.rows.size != proposal.rows.size || current.quoted != proposal.quoted ||
                current.toRefine != null && proposal.toRefine != null && current.toRefine != proposal.toRefine
            ) return SetupOcr.Read(current, uncertain)
            val remaining = uncertain.toMutableSet()
            val rows = current.rows.mapIndexed { i, row ->
                if (i !in uncertain) return@mapIndexed row
                val other = proposal.rows[i]
                if (other.partial || row.refine != "?" && row.refine != other.refine ||
                    Validation.foldMaterial(row.name) != Validation.foldMaterial(other.name) ||
                    !(row.qty != null && row.qty == other.qty || row.quality != null && row.quality == other.quality) ||
                    row.qty != null && row.qty != other.qty || row.quality != null && row.quality != other.quality ||
                    row.yield_ != null && row.yield_ != other.yield_
                ) return@mapIndexed row
                val filled = row.copy(
                    quality = row.quality ?: other.quality?.takeIf { PanelValues.toQuality(it) in 0..1000 },
                    qty = row.qty ?: other.qty?.takeIf { PanelValues.toQuantity(it) != null },
                    yield_ = row.yield_ ?: other.yield_?.takeIf { it == "--" || PanelValues.toQuantity(it) != null },
                    refine = if (row.refine == "?") other.refine else row.refine,
                )
                val qty = PanelValues.toQuantity(filled.qty)
                val output = PanelValues.toQuantity(filled.yield_)
                if (qty != null && output != null && output > qty ||
                    filled.refine == "OFF" && output != null && output > 0 ||
                    filled.refine == "ON" && current.quoted && filled.yield_ == "--"
                ) return@mapIndexed row
                if (filled.quality != null && filled.qty != null && filled.yield_ != null &&
                    (filled.refine == "ON" || filled.refine == "OFF")
                ) remaining -= i
                filled
            }
            return SetupOcr.Read(current.copy(rows = rows), remaining)
        }
    }
}
