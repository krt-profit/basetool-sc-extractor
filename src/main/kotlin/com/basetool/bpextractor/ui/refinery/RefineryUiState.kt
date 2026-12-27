package com.basetool.bpextractor.ui.refinery

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.basetool.bpextractor.ScInstallLocator
import com.basetool.bpextractor.ScLocalization
import com.basetool.bpextractor.config.AppConfigStore
import com.basetool.bpextractor.net.TransportPolicy
import com.basetool.bpextractor.refinery.CaptureTime
import com.basetool.bpextractor.refinery.ExtractWarning
import com.basetool.bpextractor.refinery.GpuInfo
import com.basetool.bpextractor.refinery.HardwareSnapshot
import com.basetool.bpextractor.refinery.HardwareTier
import com.basetool.bpextractor.refinery.HttpModelRegistry
import com.basetool.bpextractor.refinery.HttpOllamaClient
import com.basetool.bpextractor.refinery.ImageOutcome
import com.basetool.bpextractor.refinery.JmxRamProbe
import com.basetool.bpextractor.refinery.JvmScProcessProbe
import com.basetool.bpextractor.refinery.Locate
import com.basetool.bpextractor.refinery.ModelRegistry
import com.basetool.bpextractor.refinery.OllamaApi
import com.basetool.bpextractor.refinery.OllamaModel
import com.basetool.bpextractor.refinery.PipelineCancelledException
import com.basetool.bpextractor.refinery.PipelineInput
import com.basetool.bpextractor.refinery.PipelineListener
import com.basetool.bpextractor.refinery.PipelineResult
import com.basetool.bpextractor.refinery.PipelineStage
import com.basetool.bpextractor.refinery.Preflight
import com.basetool.bpextractor.refinery.RefineryPipeline
import com.basetool.bpextractor.refinery.RegistryVersion
import com.basetool.bpextractor.refinery.SetupOcr
import com.basetool.bpextractor.refinery.TierDecision
import com.basetool.bpextractor.refinery.Validation
import com.basetool.bpextractor.refinery.WindowsGpuProbe
import com.basetool.bpextractor.refinery.model.RefineryExtract
import com.basetool.bpextractor.refinery.model.RefineryExtractGood
import com.basetool.bpextractor.refinery.model.RefineryExtractOrder
import com.basetool.bpextractor.ui.i18n.Strings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Toolkit
import java.awt.datatransfer.Transferable
import java.awt.image.BufferedImage
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.imageio.ImageIO
import javax.imageio.ImageReader

/** The Ollama-runtime card states of design spec §5.1, one object per visual state. */
sealed interface OllamaStatus {
    /** Probe in flight. */
    data object Checking : OllamaStatus

    /** Reachable and the selected model is installed. */
    data object Ready : OllamaStatus

    /** Reachable, but the selected model is not installed — offer the guided pull. */
    data class ModelMissing(val model: String) : OllamaStatus

    /** A guided `ollama pull` is streaming; progress in bytes when the registry reports it. */
    data class Pulling(val completed: Long?, val total: Long?, val status: String) : OllamaStatus

    /** The guided pull failed (network/registry error). */
    data class PullFailed(val message: String) : OllamaStatus

    /** No Ollama at the endpoint — show the 2-step install hint. */
    data class Unreachable(val message: String) : OllamaStatus
}

/** A download or removal of a model other than the run's own (§5.1 model housekeeping). */
sealed interface ModelTask {
    /** The model the task acts on. */
    val model: String

    /** A pull in flight; progress in bytes when the registry reports it. */
    data class Pulling(override val model: String, val completed: Long?, val total: Long?, val status: String) : ModelTask

    /** A removal in flight. */
    data class Removing(override val model: String) : ModelTask

    /** The pull ([removal] false) or removal that failed, with Ollama's message. */
    data class Failed(override val model: String, val removal: Boolean, val message: String) : ModelTask
}

/** An installed model whose registry tag points to a newer version, and that version's download size. */
data class ModelUpdate(val model: String, val sizeBytes: Long?)

/** The below-recommended fallback choice (§5.1 radio): compact GPU model vs. CPU-only mode. */
enum class FallbackChoice { LOW_VRAM, CPU }

/** One loaded screenshot: file + native size + crop tag + a grid thumbnail. */
data class RefineryImage(
    val file: File,
    val width: Int,
    val height: Int,
    /** True → tagged `vorgecroppt` and Locate is skipped (design §5.2 crop tags). */
    val precropped: Boolean,
    val thumbnail: ImageBitmap?,
    /** False → kept in the grid but excluded from the extraction run (§5.2 tile checkbox). */
    val selected: Boolean = true,
) {
    /**
     * Whether a non-pre-cropped capture falls below a full-HD long edge, for the capture-quality warning;
     * pre-cropped panels are exempt.
     */
    val lowResolution: Boolean get() = !precropped && maxOf(width, height) < LOW_RES_LONG_EDGE

    companion object {
        /** Below this long edge a non-pre-cropped capture is flagged low-resolution (terminal crop / sub-HD). */
        const val LOW_RES_LONG_EDGE = 1300
    }
}

/**
 * All UI state of the refinery workflow plus the glue driving the preflight probes, the model pull,
 * folder loading and the extraction pipeline. Heavy work runs on [Dispatchers.IO]; every state write
 * happens on the scope the caller passes, which must be the UI scope, because a lazy list measured
 * while another thread changes its backing list fails with an `IndexOutOfBoundsException`.
 */
class RefineryUiState(
    /** Ollama client factory — injectable so UI logic could be exercised without a server. */
    private val clientFor: (String) -> OllamaApi = { HttpOllamaClient(it) },
    /** Where the preflight looks up a model's current version — injectable like [clientFor]. */
    private val registry: ModelRegistry = HttpModelRegistry(),
    /** The hardware probe behind the tier decision — injectable like [clientFor]. */
    private val probeHardware: () -> HardwareSnapshot = {
        Preflight.snapshot(JvmScProcessProbe(), JmxRamProbe(), WindowsGpuProbe())
    },
) {
    var step by mutableStateOf(0)
    var maxReached by mutableStateOf(0)

    var endpoint by mutableStateOf(HttpOllamaClient.DEFAULT_ENDPOINT)
        private set
    val endpointAllowed get() = TransportPolicy.isLocalOrigin(endpoint)

    fun editEndpoint(value: String) {
        if (!canChooseAssistance || value == endpoint) return
        probe?.cancel()
        endpoint = value
        verifyAvailable = false
        installedExtractorModels = emptyList()
        ollamaStatus = OllamaStatus.Unreachable("")
        maxReached = 0
    }

    var ollamaStatus by mutableStateOf<OllamaStatus>(OllamaStatus.Checking)
    var hardware by mutableStateOf<HardwareSnapshot?>(null)
    var decision by mutableStateOf<TierDecision?>(null)
    var fallback by mutableStateOf(FallbackChoice.LOW_VRAM)
    var scAcknowledged by mutableStateOf(false)
    private var preflightRan = false
    private var probe: Job? = null
    var usePrimary by mutableStateOf(false)
        internal set
    var useSecondary by mutableStateOf(false)
        internal set
    val assistanceEnabled get() = usePrimary || useSecondary
    val canChooseAssistance get() = !modelTaskRunning && ollamaStatus !is OllamaStatus.Pulling

    fun chooseAssistance(scope: CoroutineScope, primary: Boolean, secondary: Boolean) {
        if (!canChooseAssistance) return
        probe?.cancel()
        usePrimary = primary
        useSecondary = secondary
        verifyAvailable = false
        preflightRan = false
        ollamaStatus = OllamaStatus.Checking
        runPreflight(scope)
    }

    var folder by mutableStateOf("")

    /** The path the loaded [images] reflect — guards the auto-load from rescanning the same dir. */
    var loadedFolder by mutableStateOf<String?>(null)
    val images = mutableStateListOf<RefineryImage>()
    var imagesNote by mutableStateOf<String?>(null)
    var loadingImages by mutableStateOf(false)

    /** Paths the user removed via the tile ✕ — the §5.2 folder watch must not re-add them. */
    private val dismissedPaths: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** True while a folder-watch tick is diffing — overlapping ticks are skipped. */
    private var rescanning by mutableStateOf(false)

    /** The selection snapshot the active/last run works on (drives the §5.3 stage rows). */
    val runImages = mutableStateListOf<RefineryImage>()
    var running by mutableStateOf(false)

    /** Whether the active/last run includes the cross-model verify pass (the VERIFY stage). */
    var runVerify by mutableStateOf(false)
        private set
    var currentIndex by mutableStateOf(-1)
    val stageReached = mutableStateMapOf<Int, PipelineStage>()
    val outcomes = mutableStateMapOf<Int, ImageOutcome>()
    val console = mutableStateListOf<String>()
    var extractError by mutableStateOf<String?>(null)
    var cancelRequested by mutableStateOf(false)
    var result by mutableStateOf<PipelineResult?>(null)

    /** The order header with the user's corrections applied; null until the first header edit. */
    var editedOrder by mutableStateOf<RefineryExtractOrder?>(null)
        private set

    /** Row index → manually corrected goods row (exported at [CONFIDENCE_MANUAL]). */
    val editedGoods = mutableStateMapOf<Int, RefineryExtractGood>()

    /**
     * The order as the review shows and the export writes it: the machine read overlaid with the
     * user's corrections. `layoutConfidence` and the order warnings stay machine-derived — they
     * document the READ quality; only corrected rows carry the manual confidence.
     */
    val reviewedOrder: RefineryExtractOrder?
        get() {
            val machine = result?.extract?.orders?.firstOrNull() ?: return null
            val base = editedOrder ?: machine
            return base.copy(goods = machine.goods.map { editedGoods[it.rowIndex] ?: it })
        }

    /** Apply a header correction (location/method/cost/duration) on top of earlier ones. */
    fun editHeader(transform: (RefineryExtractOrder) -> RefineryExtractOrder) {
        val base = editedOrder ?: result?.extract?.orders?.firstOrNull() ?: return
        editedOrder = transform(base)
    }

    /**
     * Commit a corrected goods row. A row whose values equal the machine read again drops back
     * to un-edited (keeps the derived confidence); otherwise the row exports at
     * [CONFIDENCE_MANUAL] — the user has looked at the screenshot, which beats any heuristic.
     */
    fun editGood(original: RefineryExtractGood, edited: RefineryExtractGood) {
        if (edited.copy(confidence = original.confidence) == original) {
            editedGoods.remove(original.rowIndex)
        } else {
            editedGoods[original.rowIndex] = edited.copy(confidence = CONFIDENCE_MANUAL)
        }
    }

    /** Restore the machine read of one goods row (the ↺ action). */
    fun revertGood(rowIndex: Int) {
        editedGoods.remove(rowIndex)
    }

    /**
     * Machine warnings the user's corrections have resolved, recomputed against [reviewedOrder]. Only the
     * value-dependent warnings (SUM_MISMATCH, IMPLAUSIBLE_CELL, YIELD_RATIO_OUTLIER) can resolve;
     * read-provenance warnings stay.
     */
    val resolvedWarnings: Set<ExtractWarning>
        get() {
            val validated = result?.validated ?: return emptySet()
            if (editedGoods.isEmpty()) return emptySet()
            val goods = reviewedOrder?.goods ?: return emptySet()
            val resolved = mutableSetOf<ExtractWarning>()
            if (ExtractWarning.SUM_MISMATCH in validated.warnings &&
                !Validation.sumMismatch(goods, validated.toRefineTotal)
            ) {
                resolved += ExtractWarning.SUM_MISMATCH
            }
            if (ExtractWarning.IMPLAUSIBLE_CELL in validated.warnings && goods.none(::implausibleReviewed)) {
                resolved += ExtractWarning.IMPLAUSIBLE_CELL
            }
            if (ExtractWarning.YIELD_RATIO_OUTLIER in validated.warnings &&
                Validation.yieldRatioOutliers(goods).isEmpty()
            ) {
                resolved += ExtractWarning.YIELD_RATIO_OUTLIER
            }
            return resolved
        }

    /** Reviewed-state implausibility: an edited row is judged by its values, an unedited one by its machine confidence. */
    private fun implausibleReviewed(good: RefineryExtractGood): Boolean {
        val output = good.outputQuantity
        val input = good.inputQuantity
        val yieldExceedsQty = output != null && input != null && output > input
        val machineImplausible = good.rowIndex !in editedGoods &&
            good.confidence == Validation.CONFIDENCE_IMPLAUSIBLE
        return yieldExceedsQty || machineImplausible
    }

    private fun clearReviewEdits() {
        editedOrder = null
        editedGoods.clear()
    }

    var exportedFile by mutableStateOf<File?>(null)
    var exportError by mutableStateOf<String?>(null)

    /** The model the run will use: the auto decision, overridden by the §5.1 fallback radio. */
    val selectedModel: String
        get() {
            if (!usePrimary && useSecondary) return Preflight.MODEL_VERIFY
            val d = decision ?: return Preflight.MODEL_RECOMMENDED
            return if (d.tier == HardwareTier.RECOMMENDED) d.model else Preflight.MODEL_MINIMUM
        }

    /** Whether the run uses the GPU (false = forced CPU mode via `num_gpu 0`). */
    val gpuMode: Boolean
        get() {
            val d = decision ?: return true
            return when (d.tier) {
                HardwareTier.RECOMMENDED -> true
                HardwareTier.MINIMUM, HardwareTier.CPU -> fallback != FallbackChoice.CPU
            }
        }

    /** True when the cross-model verify partner is installed (probed alongside the model check). */
    var verifyAvailable by mutableStateOf(false)
        internal set

    val verifyModel: String?
        get() = Preflight.MODEL_VERIFY.takeIf { usePrimary && useSecondary && verifyAvailable }

    private val requested: List<String>
        get() = listOfNotNull(selectedModel.takeIf { usePrimary }, Preflight.MODEL_VERIFY.takeIf { useSecondary })

    val recognitionLabel get() = (listOf(SetupOcr.MODEL) + requested).joinToString(" + ")

    /** Per-image ETA for the effective model and mode, in seconds. */
    val etaSecondsPerImage: Int
        get() = if (!assistanceEnabled) 1 else Preflight.etaSecondsPerImage(selectedModel, gpuMode) +
            (if (verifyModel != null) Preflight.ETA_GPU_MINIMUM_S else 0)

    /** Only selected assistants require a successful preflight. */
    val preflightReady: Boolean
        get() = !assistanceEnabled || endpointAllowed && ollamaStatus == OllamaStatus.Ready && verifyOffer == null &&
            (hardware?.scRunning != true || scAcknowledged)

    /** Run (or re-run) the §5.1 probes: hardware snapshot + Ollama reachability + model check. */
    fun runPreflight(scope: CoroutineScope, force: Boolean = false) {
        if (!assistanceEnabled || preflightRan && !force) return
        preflightRan = true
        ollamaStatus = OllamaStatus.Checking
        probe?.cancel()
        probe = scope.launch { probeThenCheck() }
    }

    private suspend fun probeThenCheck() {
        val snapshot = withContext(Dispatchers.IO) { probeHardware() }
        hardware = snapshot
        val auto = Preflight.decide(snapshot.gpu?.vramBytes)
        decision = auto
        fallback = if (auto.tier == HardwareTier.CPU) FallbackChoice.CPU else FallbackChoice.LOW_VRAM
        checkOllama()
    }

    /** Re-check Ollama only (the §5.1 "Erneut prüfen" ghost action + after endpoint edits). */
    fun recheckOllama(scope: CoroutineScope) {
        if (!assistanceEnabled || !endpointAllowed) return
        if (decision == null) return runPreflight(scope, force = true)
        probe?.cancel()
        ollamaStatus = OllamaStatus.Checking
        probe = scope.launch { checkOllama() }
    }

    private suspend fun checkOllama() {
        if (!endpointAllowed) {
            ollamaStatus = OllamaStatus.Unreachable("")
            return
        }
        val model = selectedModel
        val client = clientFor(endpoint)
        val installed = try {
            withContext(Dispatchers.IO) { client.installedModels() }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            ollamaStatus = OllamaStatus.Unreachable(t.message ?: t::class.simpleName ?: "?")
            return
        }
        verifyAvailable = installed.any { Preflight.isModel(it.name, Preflight.MODEL_VERIFY) }
        installedExtractorModels = installed.filter { m -> Preflight.EXTRACTOR_MODELS.any { Preflight.isModel(m.name, it) } }
        ollamaStatus = if (installed.any { Preflight.isModel(it.name, model) }) {
            OllamaStatus.Ready
        } else {
            OllamaStatus.ModelMissing(model)
        }
        askRegistry()
    }

    /** The registry's current version of each model asked about this session. */
    internal val registryVersions = mutableStateMapOf<String, RegistryVersion>()

    /** Models already asked about this session, so the registry is asked once per model and run. */
    private val registryAsked = mutableSetOf<String>()

    /** Asks the registry, once per session, for the current version of every installed model this tier uses. */
    private suspend fun askRegistry() {
        val due = requested.filter { needed ->
            needed !in registryAsked && installedExtractorModels.any { Preflight.isModel(it.name, needed) }
        }
        for (model in due) {
            withContext(Dispatchers.IO) { registry.latest(model) }?.let { registryVersions[model] = it }
            registryAsked += model
        }
    }

    /**
     * Installed models this tier uses whose registry tag now points to another version, with the
     * download size; offered for update, never updated unasked.
     */
    val updatableModels: List<ModelUpdate>
        get() {
            if (ollamaStatus != OllamaStatus.Ready) return emptyList()
            return requested.mapNotNull { needed ->
                val installed = installedExtractorModels.firstOrNull { Preflight.isModel(it.name, needed) }
                val latest = registryVersions[needed]
                if (installed?.digest == null || latest == null || latest.digest == installed.digest) {
                    null
                } else {
                    ModelUpdate(installed.name, latest.sizeBytes)
                }
            }
        }

    /** Pulls the registry's current version of [model], one of [updatableModels]; progress lands in [modelTask]. */
    fun updateModel(scope: CoroutineScope, model: String) {
        if (modelTaskRunning || updatableModels.none { it.model == model }) return
        modelTask = ModelTask.Pulling(model, null, null, "")
        pullThenCheck(
            scope,
            model,
            onProgress = { completed, total, status -> modelTask = ModelTask.Pulling(model, completed, total, status) },
            onFailure = { modelTask = ModelTask.Failed(model, removal = false, message = it) },
            onSuccess = { modelTask = null },
        )
    }

    /** The guided `ollama pull` of the missing model with streaming progress (§5.1). */
    fun pullModel(scope: CoroutineScope) {
        ollamaStatus = OllamaStatus.Pulling(null, null, "")
        pullThenCheck(
            scope,
            selectedModel,
            onProgress = { completed, total, status -> ollamaStatus = OllamaStatus.Pulling(completed, total, status) },
            onFailure = { ollamaStatus = OllamaStatus.PullFailed(it) },
        )
    }

    /** The extractor models installed at the last Ollama check, with their sizes. */
    var installedExtractorModels by mutableStateOf<List<OllamaModel>>(emptyList())
        internal set

    /** The verify-partner download or model removal in flight, or the last one that failed. */
    var modelTask by mutableStateOf<ModelTask?>(null)
        internal set

    private val modelTaskRunning: Boolean
        get() = modelTask is ModelTask.Pulling || modelTask is ModelTask.Removing

    /** Offer the second download only when both readers were requested. */
    val verifyOffer: String?
        get() = Preflight.MODEL_VERIFY.takeIf {
            ollamaStatus == OllamaStatus.Ready && usePrimary && useSecondary && !verifyAvailable
        }

    /** Installed extractor models this PC's tier never uses; offered for removal, never removed unasked. */
    val removableModels: List<OllamaModel>
        get() {
            val tier = decision?.tier ?: return emptyList()
            if (ollamaStatus != OllamaStatus.Ready) return emptyList()
            return Preflight.unneededModels(installedExtractorModels, tier).filterNot { model ->
                requested.any { Preflight.isModel(model.name, it) }
            }
        }

    /** Pulls the offered verify partner ([verifyOffer]); progress and failure land in [modelTask]. */
    fun pullVerifyModel(scope: CoroutineScope) {
        val model = verifyOffer ?: return
        if (modelTaskRunning) return
        modelTask = ModelTask.Pulling(model, null, null, "")
        pullThenCheck(
            scope,
            model,
            onProgress = { completed, total, status -> modelTask = ModelTask.Pulling(model, completed, total, status) },
            onFailure = { modelTask = ModelTask.Failed(model, removal = false, message = it) },
            onSuccess = { modelTask = null },
        )
    }

    /** Removes [model] from Ollama once the member confirmed it; only a model in [removableModels]. */
    fun removeModel(scope: CoroutineScope, model: String) {
        if (modelTaskRunning || removableModels.none { it.name == model }) return
        val client = clientFor(endpoint)
        modelTask = ModelTask.Removing(model)
        scope.launch {
            try {
                withContext(Dispatchers.IO) { client.delete(model) }
                checkOllama()
                modelTask = null
            } catch (t: Throwable) {
                modelTask = ModelTask.Failed(model, removal = true, message = t.message ?: t::class.simpleName ?: "?")
            }
        }
    }

    /**
     * Pulls [model], then re-checks Ollama and calls [onSuccess]. A progress update still queued when the
     * pull has returned is dropped, so it cannot overwrite the result.
     */
    private fun pullThenCheck(
        scope: CoroutineScope,
        model: String,
        onProgress: (Long?, Long?, String) -> Unit,
        onFailure: (String) -> Unit,
        onSuccess: () -> Unit = {},
    ) {
        val client = clientFor(endpoint)
        var pullReturned = false
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    client.pull(model) { completed, total, status ->
                        scope.launch { if (!pullReturned) onProgress(completed, total, status) }
                    }
                }
                pullReturned = true
                checkOllama()
                onSuccess()
            } catch (t: Throwable) {
                pullReturned = true
                onFailure(t.message ?: t::class.simpleName ?: "?")
            }
        }
    }

    /** Load every PNG/JPG of [path] (1 folder = 1 order): native size + crop tag + thumbnail. */
    fun loadFolder(scope: CoroutineScope, path: String) {
        folder = path
        loadedFolder = path
        loadingImages = true
        imagesNote = null
        dismissedPaths.clear()
        images.clear()
        scope.launch {
            try {
                val loaded = withContext(Dispatchers.IO) { loadImages(imageFilesIn(File(path))) }
                images.clear()
                images.addAll(loaded)
            } finally {
                loadingImages = false
            }
        }
    }

    /**
     * One folder-watch poll: diffs [path] against the loaded grid, appending new images (selected) and
     * dropping vanished ones while keeping each tile's checkbox state. Images removed via the tile ✕ stay
     * out ([dismissedPaths]). No-op while a load or tick is in flight or [path] is no longer the loaded
     * folder.
     */
    fun rescanFolder(scope: CoroutineScope, path: String) {
        if (loadingImages || rescanning || path != loadedFolder) return
        rescanning = true
        val known = images.mapTo(HashSet()) { it.file.absolutePath }
        scope.launch {
            try {
                val dir = File(path)
                val scan = withContext(Dispatchers.IO) {
                    if (!dir.isDirectory) return@withContext null
                    val files = imageFilesIn(dir)
                    val added = loadImages(
                        files.filter { it.absolutePath !in known && it.absolutePath !in dismissedPaths },
                    )
                    files.mapTo(HashSet()) { it.absolutePath } to added
                } ?: return@launch
                val (onDisk, added) = scan
                if (path == loadedFolder) {
                    images.removeAll {
                        it.file.absoluteFile.parentFile == dir.absoluteFile &&
                            it.file.absolutePath !in onDisk
                    }
                    images.addAll(added)
                }
            } finally {
                rescanning = false
            }
        }
    }

    /** Drop one loaded image from the order (the §5.2 tile's remove action). */
    fun removeImage(image: RefineryImage) {
        dismissedPaths += image.file.absolutePath
        images.remove(image)
    }

    /** The images the next extraction run will use (the §5.2 tile checkboxes). */
    val selectedImages: List<RefineryImage>
        get() = images.filter { it.selected }

    /** Toggle whether [image] is part of the extraction run (the §5.2 tile checkbox). */
    fun toggleImageSelected(image: RefineryImage) {
        val index = images.indexOf(image)
        if (index >= 0) images[index] = images[index].copy(selected = !images[index].selected)
    }

    /** §5.2 bulk action: tick or untick every loaded image in one click. */
    fun setAllImagesSelected(selected: Boolean) {
        for (i in images.indices) {
            val img = images[i]
            if (img.selected != selected) images[i] = img.copy(selected = selected)
        }
    }

    /**
     * Enters the extraction step, discarding any previous result so the run restarts with the current
     * selection and the stepper ceiling drops back to this step.
     */
    fun startExtraction() {
        if (running) return
        result = null
        extractError = null
        cancelRequested = false
        currentIndex = -1
        stageReached.clear()
        outcomes.clear()
        console.clear()
        clearReviewEdits()
        step = 2
        maxReached = 2
    }

    /** True when any loaded image sits in the session temp folder (shows the §5.2 temp note). */
    val hasTempImages: Boolean
        get() = images.any { ImageIntake.isTempFile(it.file) }

    /**
     * §5.2 intake — add the images carried by [t] (Strg+V clipboard paste or external drag &
     * drop). Files are persisted via [ImageIntake]: into the picked folder when one is set,
     * otherwise into the session temp folder that is deleted on exit. Returns false when [t]
     * carries nothing usable, so key-event callers can leave the event to e.g. a text field.
     */
    fun importTransferable(scope: CoroutineScope, t: Transferable): Boolean {
        if (!ImageIntake.accepts(t)) return false
        if (loadingImages) return true
        loadingImages = true
        val known = images.mapTo(HashSet()) { it.file.absolutePath }
        val dir = intakeDir()
        scope.launch {
            try {
                val loaded = withContext(Dispatchers.IO) {
                    val saved = ImageIntake.imageFilesFrom(t).mapNotNullTo(mutableListOf()) { file ->
                        runCatching { ImageIntake.copyInto(file, dir) }.getOrNull()
                    }
                    if (saved.isEmpty()) {
                        ImageIntake.rawImageFrom(t)?.let { saved += ImageIntake.saveClipboardImage(it, dir) }
                    }
                    loadImages(saved.filter { it.absolutePath !in known }.distinct())
                }
                loaded.forEach { dismissedPaths -= it.file.absolutePath }
                images.addAll(loaded)
            } finally {
                loadingImages = false
            }
        }
        return true
    }

    /** Strg+V handler: import the system clipboard. False when it holds no image content. */
    fun pasteFromClipboard(scope: CoroutineScope): Boolean {
        val t = runCatching { Toolkit.getDefaultToolkit().systemClipboard.getContents(null) }
            .getOrNull() ?: return false
        return importTransferable(scope, t)
    }

    /**
     * Whether new clipboard images are taken in automatically while the images step is shown, so a
     * PrtScn in the game needs no switch to this window. Session-only, off at every start.
     */
    var watchClipboard by mutableStateOf(false)
        private set

    /** The fingerprint of the clipboard image already seen, so each capture is taken once. */
    private var lastClipboardImage: Long? = null

    /** Turns [watchClipboard] on or off; turning it on ignores the image the clipboard holds right now. */
    fun setClipboardWatch(on: Boolean) {
        lastClipboardImage = if (on) currentClipboardImage()?.let(ImageIntake::fingerprint) else null
        watchClipboard = on
    }

    /** One [watchClipboard] tick: takes in the clipboard image when it is a new one. */
    fun pollClipboard(scope: CoroutineScope) {
        if (!watchClipboard || loadingImages || running) return
        val image = currentClipboardImage() ?: return
        val print = ImageIntake.fingerprint(image)
        if (print == lastClipboardImage) return
        lastClipboardImage = print
        loadingImages = true
        val dir = intakeDir()
        scope.launch {
            try {
                val loaded = withContext(Dispatchers.IO) {
                    loadImages(listOf(ImageIntake.saveClipboardImage(image, dir)))
                }
                loaded.forEach { dismissedPaths -= it.file.absolutePath }
                images.addAll(loaded)
            } finally {
                loadingImages = false
            }
        }
    }

    /**
     * Whether the member's Star Citizen install runs German (`g_language` in its `user.cfg`), so the
     * read also names the German panel labels; `false` whenever no install is found.
     */
    private fun detectGermanClient(): Boolean = runCatching {
        val remembered = AppConfigStore.shared.load().lastChannelFolder
        val channel = ScInstallLocator.locate(remembered) ?: return@runCatching false
        ScLocalization.isGerman(ScLocalization.activeLanguage(channel))
    }.getOrDefault(false)

    /** The raw image on the system clipboard, or `null` when it holds none or is busy. */
    private fun currentClipboardImage(): BufferedImage? = runCatching {
        val t = Toolkit.getDefaultToolkit().systemClipboard.getContents(null) ?: return@runCatching null
        ImageIntake.rawImageFrom(t)
    }.getOrNull()

    /** Where pastes/drops are persisted: the picked folder if valid, else the temp folder. */
    private fun intakeDir(): File {
        val picked = File(folder.trim())
        if (folder.isNotBlank() && picked.isDirectory) return picked
        return ImageIntake.tempFolder()
    }

    /** Start the §5.3 extraction run over the SELECTED images, one at a time. */
    fun runExtraction(scope: CoroutineScope, toolVersion: String) {
        val snapshot = selectedImages
        if (running || snapshot.isEmpty() || (assistanceEnabled && !endpointAllowed)) return
        running = true
        cancelRequested = false
        extractError = null
        result = null
        currentIndex = -1
        stageReached.clear()
        outcomes.clear()
        console.clear()
        clearReviewEdits()
        runImages.clear()
        runImages.addAll(snapshot)
        val selected = requested
        runVerify = selected.isNotEmpty()
        val pipeline = RefineryPipeline(
            ollama = if (selected.isEmpty()) null else clientFor(endpoint),
            assistants = selected,
            toolVersion = toolVersion,
            isActive = { !cancelRequested },
            numGpu = if (gpuMode) null else 0,
            germanClient = selected.isNotEmpty() && detectGermanClient(),
        )
        val listener = object : PipelineListener {
            override fun onStage(index: Int, name: String, stage: PipelineStage) {
                scope.launch {
                    currentIndex = index
                    stageReached[index] = stage
                }
            }

            override fun onImageDone(index: Int, outcome: ImageOutcome) {
                scope.launch { outcomes[index] = outcome }
            }

            override fun onLog(line: String) {
                scope.launch { console += line }
            }
        }
        scope.launch {
            try {
                result = withContext(Dispatchers.IO) {
                    val inputs = snapshot.map {
                        PipelineInput(it.file.name, readFull(it.file), CaptureTime.of(it.file))
                    }
                    pipeline.extract(inputs, listener)
                }
            } catch (c: PipelineCancelledException) {
                extractError = CANCELLED_MARKER
            } catch (t: Throwable) {
                extractError = t.message ?: t::class.simpleName ?: "?"
            } finally {
                running = false
            }
        }
    }

    /**
     * The contract extract with the user's review corrections overlaid, used for both sending and writing
     * the JSON; `null` until an extraction produced a reviewable order.
     */
    fun reviewedExtract(): RefineryExtract? {
        val machine = result?.extract ?: return null
        val order = reviewedOrder ?: return null
        return machine.copy(orders = listOf(order))
    }

    /**
     * Write the reviewed contract JSON to [target] — the export step's "save JSON" alternative to
     * sending. Does NOT advance the step (the user is already on the export screen); on success it
     * sets [exportedFile] so the screen shows the written path. Failures surface in [exportError].
     */
    fun export(scope: CoroutineScope, target: File, strings: Strings) {
        val extract = reviewedExtract() ?: return
        exportError = null
        scope.launch {
            try {
                withContext(Dispatchers.IO) { RefineryPipeline.writeJson(extract, target) }
                exportedFile = target
            } catch (t: Throwable) {
                exportError = strings.rfExportFailed(t.message ?: t::class.simpleName ?: strings.unknownError)
            }
        }
    }

    /** Navigate to [target] step, tracking the furthest step reached (stepper back-nav). */
    fun goTo(target: Int) {
        step = target
        if (target > maxReached) maxReached = target
    }

    /** Reset images/extraction/export for a fresh run, keeping the preflight results (§5.5). */
    fun newExtraction() {
        folder = ""
        loadedFolder = null
        images.clear()
        imagesNote = null
        dismissedPaths.clear()
        runImages.clear()
        running = false
        cancelRequested = false
        extractError = null
        result = null
        currentIndex = -1
        stageReached.clear()
        outcomes.clear()
        console.clear()
        clearReviewEdits()
        exportedFile = null
        exportError = null
        maxReached = 1
        step = 1
    }

    /** The PNG/JPG files of [dir], name-sorted — the view shared by [loadFolder] and the watch. */
    private fun imageFilesIn(dir: File): List<File> =
        dir.listFiles { f -> f.isFile && f.extension.lowercase() in ImageIntake.IMAGE_EXTENSIONS }
            ?.sortedBy { it.name.lowercase() } ?: emptyList()

    /**
     * Turns [files] into grid tiles, decoding up to [DECODE_PARALLELISM] at once on [Dispatchers.IO].
     * Order follows [files]; unreadable files are dropped.
     */
    private suspend fun loadImages(files: List<File>): List<RefineryImage> = coroutineScope {
        files.map { file -> async(imageDecode) { loadImage(file) } }.awaitAll().filterNotNull()
    }

    private fun readFull(file: File): BufferedImage =
        requireNotNull(ImageIO.read(file)) { "cannot decode ${file.name}" }

    companion object {
        /** Sentinel in [extractError] marking a user cancel (rendered as a neutral note). */
        const val CANCELLED_MARKER = "cancelled"

        /** Exported confidence of a row the user corrected by hand in the review (§5.4). */
        const val CONFIDENCE_MANUAL = 1.0

        /** Long edge of a grid thumbnail, in pixels. */
        internal const val THUMB_LONG_EDGE = 240

        /**
         * How many screenshots [loadImages] decodes at once, bounded so it does not monopolise the shared IO
         * pool.
         */
        private const val DECODE_PARALLELISM = 4

        /** The bounded IO pool the grid decodes run on (see [DECODE_PARALLELISM]). */
        private val imageDecode = Dispatchers.IO.limitedParallelism(DECODE_PARALLELISM)

        /**
         * Decodes [file] into a grid tile (native size, crop tag, thumbnail), or `null` when unreadable. The
         * native size comes from the image header and the thumbnail is decoded with source subsampling; the
         * full frame is decoded only by the extraction run ([readFull]).
         */
        internal fun loadImage(file: File): RefineryImage? = runCatching {
            ImageIO.createImageInputStream(file)?.use { input ->
                val reader = ImageIO.getImageReaders(input).asSequence().firstOrNull() ?: return@runCatching null
                try {
                    reader.setInput(input, true, true)
                    val width = reader.getWidth(0)
                    val height = reader.getHeight(0)
                    val step = maxOf(1, maxOf(width, height) / THUMB_LONG_EDGE)
                    val param = reader.defaultReadParam.apply { setSourceSubsampling(step, step, 0, 0) }
                    val preview = reader.read(0, param)
                    RefineryImage(
                        file = file,
                        width = width,
                        height = height,
                        precropped = Locate.isPrecropped(width, height),
                        thumbnail = thumbnail(preview, width, height),
                    )
                } finally {
                    reader.dispose()
                }
            }
        }.getOrNull()

        /** The grid-thumbnail size for a native [width] × [height]: long edge [THUMB_LONG_EDGE]. */
        internal fun thumbnailSize(width: Int, height: Int): Pair<Int, Int> {
            val factor = THUMB_LONG_EDGE.toDouble() / maxOf(width, height)
            return maxOf(1, (width * factor).toInt()) to maxOf(1, (height * factor).toInt())
        }

        /**
         * Scale [preview] (already subsampled) to [thumbnailSize] of the native [width] × [height]
         * and convert it for Compose.
         */
        private fun thumbnail(preview: BufferedImage, width: Int, height: Int): ImageBitmap {
            val (w, h) = thumbnailSize(width, height)
            val out = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
            val g = out.createGraphics()
            try {
                g.drawImage(preview, 0, 0, w, h, null)
            } finally {
                g.dispose()
            }
            return out.toComposeImageBitmap()
        }
    }
}

/** Human-readable GiB rendering for the hardware rows ("16,0 GB" style, locale-neutral dot). */
fun bytesToGb(bytes: Long?): String? = bytes?.let { String.format("%.1f GB", it / 1073741824.0) }

/** Compact VRAM line for the GPU row: name + VRAM when both are known. */
fun gpuLabel(gpu: GpuInfo?, unknown: String): String = gpu?.name ?: unknown
