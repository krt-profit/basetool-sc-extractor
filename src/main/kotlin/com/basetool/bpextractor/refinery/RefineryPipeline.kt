package com.basetool.bpextractor.refinery

import com.basetool.bpextractor.refinery.model.RefineryExtract
import com.basetool.bpextractor.refinery.model.RefineryExtractImage
import kotlinx.serialization.json.Json
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Base64
import javax.imageio.ImageIO

/** One input screenshot, already decoded — decoding stays at the edge so tests build images. */
data class PipelineInput(
    val name: String,
    val image: BufferedImage,
    /** Capture instant ([CaptureTime], read at the file edge); null when undeterminable. */
    val capturedAt: Instant? = null,
)

/** The per-image pipeline stages, in run order — the §5.3 stage track of the extraction UI. */
enum class PipelineStage { LOCATE, NORMALIZE, READ, VERIFY }

/** Per-image outcome for the UI: crop mode, quoted state (§5.3 amber warning) and row count. */
data class ImageOutcome(
    val name: String,
    val cropMode: String,
    /** Whether this capture saw the quoted state; null when the read failed entirely. */
    val quoted: Boolean?,
    /** Parsed (non-partial) rows this capture contributed. */
    val rows: Int,
)

/** Progress callbacks for the extraction UI; every method defaults to no-op. */
interface PipelineListener {
    /** [stage] started for image [index] ([name]) — exactly one image is active at a time. */
    fun onStage(index: Int, name: String, stage: PipelineStage) {}

    /** Image [index] finished all stages. */
    fun onImageDone(index: Int, outcome: ImageOutcome) {}

    /** One console line (§5.3 console pane). */
    fun onLog(line: String) {}
}

/** Thrown when the caller's `isActive` gate turned false between images. */
class PipelineCancelledException : RuntimeException("extraction cancelled")

/** The full pipeline result: the contract document + the pre-export review data. */
data class PipelineResult(
    val extract: RefineryExtract,
    val validated: ValidatedOrder,
    val location: String?,
    val outcomes: List<ImageOutcome>,
)

/**
 * Orchestrates one extraction run: Locate, Normalize and Read for each screenshot strictly one at a
 * time, then Stitch, Validate and assemble the [RefineryExtract]. The location is read once from the
 * first full-frame capture's header strip; each model is released via [OllamaApi.unload] as soon as
 * the run is done with it (best-effort).
 */
class RefineryPipeline(
    private val ollama: OllamaApi? = null,
    private val model: String = SetupOcr.MODEL,
    private val toolVersion: String,
    /** Injectable clock (the contract's `generatedAt`); tests pin it. */
    private val now: () -> Instant = Instant::now,
    /** Cooperative-cancel gate, checked between images. */
    private val isActive: () -> Boolean = { true },
    /** `0` forces CPU-only inference (below-minimum tier); null = automatic GPU offload. */
    private val numGpu: Int? = null,
    /**
     * Cross-model verify partner ([CrossModelVerify]); null disables the verify pass. All images
     * are read with the primary model first and with the verify model after — ONE model switch
     * per run instead of one per image (the swap, not the read, is what costs time).
     */
    private val verifyModel: String? = null,
    /**
     * Classical-OCR cross-reader provider ([OcrCrossCheck], default the bundled [OcrModels]).
     * Resolved lazily on the first run so a blueprint-only session never loads the models, and
     * injectable as `{ null }` so unit tests stay fast and offline (no ONNX). Null ⇒ no OCR pass.
     */
    private val ocr: () -> PanelOcr? = { OcrModels.get() },
    /** Whether the captures come from a German-language client ([PanelReader.PROMPT_GERMAN_CLIENT]). */
    private val germanClient: Boolean = false,
    private val assistants: List<String> = emptyList(),
) {

    /**
     * Run the pipeline over [inputs] (all captures of ONE order — 1 folder = 1 order). Throws
     * [PipelineCancelledException] when cancelled and [IllegalStateException] when not a single
     * image produced a readable panel.
     */
    fun extract(inputs: List<PipelineInput>, listener: PipelineListener = object : PipelineListener {}): PipelineResult {
        require(inputs.isNotEmpty()) { "no input images" }
        val setup = if (model == SetupOcr.MODEL) SetupOcr(checkNotNull(ocr()) { "Bundled OCR unavailable" }) else null
        fun vision(tag: String) = PanelReader(requireNotNull(ollama), tag, numGpu, germanClient)
        val reader = if (setup == null) vision(model) else null
        val assist = setup?.let {
            OcrAssistance(
                assistants,
                read = { tag, image -> vision(tag).readPanel(toBase64Png(image)) },
                unload = { unload(it, listener) },
                isActive = isActive,
            )
        }
        if (germanClient && (reader != null || assistants.isNotEmpty())) listener.onLog("· Read — German client (user.cfg): the prompt also names the German panel labels")

        val reads = mutableListOf<ImageRead>()
        val sourceImages = mutableListOf<RefineryExtractImage>()
        val outcomes = mutableListOf<ImageOutcome>()
        val verifyQueue = mutableListOf<Pair<String, String>>()
        val panels = mutableMapOf<String, BufferedImage>()
        var location: String? = null
        var locationRead = false

        inputs.forEachIndexed { index, input ->
            if (!isActive()) throw PipelineCancelledException()
            val name = input.name

            listener.onStage(index, name, PipelineStage.LOCATE)
            val precropped = Locate.isPrecropped(input.image.width, input.image.height)
            val located = if (precropped) null else Locate.locatePanelOrNull(input.image)
            val box = if (precropped) null else located ?: Locate.fallbackPanel(input.image)
            listener.onLog(
                when {
                    box == null -> "· Locate — $name: pre-cropped panel, skipping"
                    located != null -> "· Locate — $name: panel at ${box.x},${box.y} ${box.width}×${box.height}"
                    else ->
                        "⚠ Locate — $name: colour anchors found nothing, using the fixed fallback " +
                            "geometry ${box.x},${box.y} ${box.width}×${box.height} — verify the crop"
                },
            )

            listener.onStage(index, name, PipelineStage.NORMALIZE)
            var prepared = Locate.prepare(input.image, box)
            listener.onLog("· Normalize — $name: ${prepared.readImage.width}×${prepared.readImage.height} (${prepared.cropMode})")

            listener.onStage(index, name, PipelineStage.READ)
            var scan = setup?.read(prepared.readImage)
            var panelB64 = reader?.let { toBase64Png(prepared.readImage) }
            var panel = scan?.panel ?: reader?.readPanel(requireNotNull(panelB64))
            if (box != null && panel.lacksQuantities()) {
                val extentBox = Locate.terminalExtentBox(input.image)
                if (extentBox != null && extentBox != box) {
                    val rescued = Locate.prepare(input.image, extentBox)
                    val rescuedScan = setup?.read(rescued.readImage)
                    val rescuedB64 = reader?.let { toBase64Png(rescued.readImage) }
                    val rescuedPanel = rescuedScan?.panel ?: reader?.readPanel(requireNotNull(rescuedB64))
                    if (!rescuedPanel.lacksQuantities()) {
                        listener.onLog(
                            "· Locate — $name: per-panel crop read no numbers (clipped), " +
                                "rescued via the terminal extent ${extentBox.width}×${extentBox.height}",
                        )
                        prepared = rescued
                        scan = rescuedScan
                        panelB64 = rescuedB64
                        panel = rescuedPanel
                    }
                }
            }
            panels[name] = prepared.readImage
            assist?.register(name, scan)
            if (verifyModel != null && panelB64 != null) {
                verifyQueue += name to panelB64
            }
            if (!locationRead && prepared.locationImage != null) {
                location = setup?.location(prepared.locationImage) ?: reader?.readLocation(toBase64Png(prepared.locationImage))
                locationRead = true
                listener.onLog("· Location — $name: ${location ?: "not readable"}")
            }

            sourceImages += RefineryExtractImage(
                name = name,
                width = input.image.width,
                height = input.image.height,
                cropMode = prepared.cropMode,
                capturedAt = input.capturedAt?.truncatedTo(ChronoUnit.SECONDS)?.toString(),
            )
            val outcome = if (panel == null) {
                listener.onLog("⚠ Read — $name: no recognizable panel layout in the answer")
                ImageOutcome(name, prepared.cropMode, quoted = null, rows = 0)
            } else {
                reads += ImageRead(name, panel)
                val rows = panel.rows.count { !it.partial }
                listener.onLog("✓ Read — $name: $rows row(s)${if (!panel.quoted) ", un-quoted (GET-QUOTE state)" else ""}")
                ImageOutcome(name, prepared.cropMode, quoted = panel.quoted, rows = rows)
            }
            outcomes += outcome
            listener.onImageDone(index, outcome)
        }

        assist?.check(panels, reads, listener)
        if (assist != null && assist.used.isNotEmpty()) {
            for ((index, outcome) in outcomes.withIndex()) {
                if (outcome.quoted != null) continue
                val recovered = reads.firstOrNull { it.imageName == outcome.name }?.panel ?: continue
                outcomes[index] = outcome.copy(quoted = recovered.quoted, rows = recovered.rows.count { !it.partial })
                listener.onImageDone(index, outcomes[index])
            }
        }
        check(reads.isNotEmpty()) { "none of the ${inputs.size} image(s) produced a readable panel" }

        var stitched = Stitcher.stitch(reads, panels)
        val crossCheck = if (reader != null && verifyModel != null) {
            unload(model, listener)
            runVerifyPass(verifyQueue, stitched, listener, verifyModel)
        } else {
            null
        }
        if (reader != null) unload(verifyModel ?: model, listener)
        if (crossCheck != null) {
            stitched = stitched.copy(rows = crossCheck.rows)
        }
        val ocrResult = if (setup != null) null else ocr()?.let { engine ->
            runCatching {
                OcrCrossCheck.read(
                    stitched.rows, panels, engine, PanelValues.toQuantity(stitched.toRefine),
                )
            }
                .onFailure { listener.onLog("⚠ OCR — cross-check failed (${it.message}), keeping the VLM read") }
                .getOrNull()
        }
        if (ocrResult != null) {
            listener.onLog("· OCR — cross-checked ${ocrResult.readings.size} row(s) against the classical reader")
        }
        val base = Validation.validateWithOcr(stitched, crossCheck, ocrResult)
        val validated = assist?.flag(base, reads) ?: base
        listener.onLog("✓ Stitch — ${validated.goods.size} row(s) from ${reads.size} read(s)")
        if (validated.warnings.isNotEmpty()) {
            listener.onLog("⚠ Validation — ${validated.warnings.joinToString(", ")}")
        }

        val extract = RefineryExtract(
            tool = TOOL,
            toolVersion = toolVersion,
            model = (listOf(model) + assist?.used.orEmpty()).joinToString("+"),
            generatedAt = now().truncatedTo(ChronoUnit.SECONDS).toString(),
            orders = listOf(validated.toContractOrder(sourceImages, location)),
        )
        return PipelineResult(extract, validated, location, outcomes)
    }

    /** Best-effort model release — a failed unload must never fail the run. */
    private fun unload(model: String, listener: PipelineListener) {
        runCatching { requireNotNull(ollama).unload(model) }
            .onFailure { listener.onLog("⚠ Unload — $model: ${it.message} (model stays on its keep_alive TTL)") }
    }

    /**
     * The cross-model verify pass: re-read every prepared panel with [verifyModel] (surfaced as
     * the per-image VERIFY stage), stitch, and merge against the primary [stitched] result
     * ([CrossModelVerify]). Failures are never fatal: the pass degrades to "no verify" with a
     * console line, the primary result stands.
     */
    private fun runVerifyPass(
        queue: List<Pair<String, String>>,
        stitched: StitchResult,
        listener: PipelineListener,
        verifyModel: String,
    ): CrossModelVerify.Outcome? {
        val verifier = PanelReader(requireNotNull(ollama), verifyModel, numGpu, germanClient)
        return try {
            val secondReads = mutableListOf<ImageRead>()
            queue.forEachIndexed { i, (name, b64) ->
                if (!isActive()) throw PipelineCancelledException()
                listener.onStage(i, name, PipelineStage.VERIFY)
                val panel = verifier.readPanel(b64)
                if (panel == null) {
                    listener.onLog("⚠ Verify — $name: no recognizable panel layout in the answer")
                } else {
                    secondReads += ImageRead(name, panel)
                }
            }
            if (secondReads.size < queue.size) {
                listener.onLog("⚠ Verify — incomplete second read, skipping the cross-check")
                return null
            }
            val outcome = CrossModelVerify.merge(stitched, Stitcher.stitch(secondReads))
            listener.onLog(
                if (!outcome.comparable) {
                    "⚠ Verify — $verifyModel reads a different row set, cross-check not comparable"
                } else {
                    "✓ Verify — $verifyModel: ${outcome.corrected.size} corrected, ${outcome.contested.size} contested row(s)"
                },
            )
            outcome
        } catch (e: PipelineCancelledException) {
            throw e
        } catch (e: Exception) {
            listener.onLog("⚠ Verify — pass failed (${e.message}), keeping the primary read")
            null
        }
    }

    /** Encode a prepared image as base64 PNG for the Ollama `images` field. */
    private fun toBase64Png(img: BufferedImage): String {
        val buffer = ByteArrayOutputStream()
        ImageIO.write(img, "png", buffer)
        return Base64.getEncoder().encodeToString(buffer.toByteArray())
    }

    companion object {
        /**
         * Contract `tool` field (provenance): the extractor's machine name, the same value as its Keycloak
         * client id and the blueprint envelope's generator.
         */
        const val TOOL = "basetool-sc-extractor"

        private val JSON = Json {
            prettyPrint = true
            encodeDefaults = true
        }

        private val DRAFT_JSON = Json {
            encodeDefaults = true
            explicitNulls = false
        }

        /** Serialize the contract document to the exact JSON [writeJson] writes, without disk I/O. */
        fun toJson(extract: RefineryExtract): String =
            JSON.encodeToString(RefineryExtract.serializer(), extract)

        /**
         * Serialize the contract document as the exchange's refinery draft: every value the read produced,
         * and no field it left unread, because `refinery-draft.schema.json` admits no `null`.
         */
        fun toDraftJson(extract: RefineryExtract): String =
            DRAFT_JSON.encodeToString(RefineryExtract.serializer(), extract)

        /** Write the contract document as pretty-printed JSON (every field explicit). */
        fun writeJson(extract: RefineryExtract, target: File) {
            target.absoluteFile.parentFile?.mkdirs()
            target.writeText(toJson(extract))
        }
    }
}

/**
 * Whether no row carries a quantity or the read failed, meaning the number columns were cut off;
 * triggers the ultrawide terminal-extent rescue in [RefineryPipeline.extract].
 */
private fun PanelRead?.lacksQuantities(): Boolean = this == null || rows.none { it.qty != null }
