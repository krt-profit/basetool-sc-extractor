package com.basetool.bpextractor.refinery

import com.basetool.bpextractor.net.TransportPolicy
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import java.io.BufferedReader
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/**
 * One model entry from `GET /api/tags` (installed) or `GET /api/ps` (loaded); [digest] is the SHA-256 of
 * the registry manifest the model was pulled from.
 */
data class OllamaModel(val name: String, val sizeBytes: Long?, val sizeVramBytes: Long?, val digest: String? = null)

/** The result of one chat read: the raw answer text + why generation stopped. */
data class ChatResult(val text: String, val doneReason: String?)

/**
 * The Ollama surface the refinery pipeline needs — behind an interface so the pipeline, the
 * preflight decision logic and the UI are unit-testable without a running Ollama (master plan
 * Phase 3: "all behind interfaces"). [HttpOllamaClient] is the production implementation.
 */
interface OllamaApi {
    /** Installed model tags (`GET /api/tags`); empty list on a reachable-but-empty install. */
    fun installedModels(): List<OllamaModel>

    /** Currently loaded models with VRAM split (`GET /api/ps`) — the "does it fit" probe. */
    fun loadedModels(): List<OllamaModel>

    /**
     * One vision chat call (`POST /api/chat`): [prompt] + one base64 [imageB64], temperature 0, no
     * thinking pass, [numPredict] output budget, [keepAlive] model retention (e.g. `"10m"`, `"0"` to
     * release).
     * [numGpu] = 0 forces CPU-only inference (the below-minimum hardware tier); null keeps
     * Ollama's automatic GPU offload.
     */
    fun chat(model: String, prompt: String, imageB64: String, numPredict: Int, keepAlive: String, numGpu: Int? = null): ChatResult

    /**
     * Pulls [model] (`POST /api/pull`, streaming): [onProgress] receives (completedBytes,
     * totalBytes, status) per progress line. Returns when the pull completes; throws on failure.
     */
    fun pull(model: String, onProgress: (Long?, Long?, String) -> Unit)

    /**
     * Release [model] from (V)RAM now (`POST /api/chat` with an empty message list and
     * `keep_alive 0` — Ollama's documented unload). Unloading a model that is not loaded is a
     * harmless no-op.
     */
    fun unload(model: String)

    /** Removes [model] from the Ollama install (`DELETE /api/delete`); throws when Ollama refuses. */
    fun delete(model: String)
}

/**
 * Production [OllamaApi] over the JDK's [HttpClient], against a configurable endpoint (Ollama's
 * default is `http://localhost:11434`). Connect timeouts are short, read timeouts generous.
 */
class HttpOllamaClient(endpoint: String = DEFAULT_ENDPOINT) : OllamaApi {

    private val endpoint = endpoint.removeSuffix("/")

    init {
        require(TransportPolicy.isLocalOrigin(endpoint)) { "Ollama requires a loopback origin" }
    }

    private val http: HttpClient = HttpClient.newBuilder()
        .proxy(HttpClient.Builder.NO_PROXY)
        .connectTimeout(Duration.ofSeconds(3))
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    override fun installedModels(): List<OllamaModel> = modelList("/api/tags", "models")

    override fun loadedModels(): List<OllamaModel> = modelList("/api/ps", "models")

    private fun modelList(path: String, key: String): List<OllamaModel> {
        val response = http.send(
            HttpRequest.newBuilder(URI.create(endpoint + path))
                .timeout(Duration.ofSeconds(5))
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        check(response.statusCode() == 200) { "GET $path failed: HTTP ${response.statusCode()}" }
        val root = json.parseToJsonElement(response.body()).jsonObject
        return (root[key]?.jsonArray ?: return emptyList()).map { element ->
            val obj = element.jsonObject
            OllamaModel(
                name = obj["name"]?.jsonPrimitive?.content ?: "",
                sizeBytes = obj["size"]?.jsonPrimitive?.long,
                sizeVramBytes = obj["size_vram"]?.jsonPrimitive?.long,
                digest = obj["digest"]?.jsonPrimitive?.content,
            )
        }
    }

    override fun chat(
        model: String,
        prompt: String,
        imageB64: String,
        numPredict: Int,
        keepAlive: String,
        numGpu: Int?,
    ): ChatResult {
        val body = buildJsonObject {
            put("model", model)
            put("stream", false)
            put("keep_alive", keepAlive)
            put("think", false)
            put(
                "messages",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("role", "user")
                            put("content", prompt)
                            put("images", buildJsonArray { add(imageB64) })
                        },
                    )
                },
            )
            put(
                "options",
                buildJsonObject {
                    put("temperature", 0)
                    put("num_predict", numPredict)
                    put("num_ctx", NUM_CTX)
                    if (numGpu != null) {
                        put("num_gpu", numGpu)
                    }
                },
            )
        }
        val response = sendWithOneRetry(
            HttpRequest.newBuilder(URI.create("$endpoint/api/chat"))
                .timeout(Duration.ofMinutes(CHAT_TIMEOUT_MINUTES))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build(),
        )
        check(response.statusCode() == 200) { "POST /api/chat failed: HTTP ${response.statusCode()} ${response.body()}" }
        val root = json.parseToJsonElement(response.body()).jsonObject
        return ChatResult(
            text = root["message"]?.jsonObject?.get("content")?.jsonPrimitive?.content ?: "",
            doneReason = root["done_reason"]?.jsonPrimitive?.content,
        )
    }

    override fun unload(model: String) {
        val body = buildJsonObject {
            put("model", model)
            put("messages", buildJsonArray {})
            put("keep_alive", 0)
            put("stream", false)
        }
        val response = http.send(
            HttpRequest.newBuilder(URI.create("$endpoint/api/chat"))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        check(response.statusCode() == 200) { "POST /api/chat (unload) failed: HTTP ${response.statusCode()}" }
    }

    override fun delete(model: String) {
        val body = buildJsonObject { put("model", model) }
        val response = http.send(
            HttpRequest.newBuilder(URI.create("$endpoint/api/delete"))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .method("DELETE", HttpRequest.BodyPublishers.ofString(body.toString()))
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        check(response.statusCode() == 200) { "DELETE /api/delete failed: HTTP ${response.statusCode()} ${response.body()}" }
    }

    /**
     * One retry on a TRANSIENT transport failure (connection reset/refused mid-batch — e.g. an
     * Ollama restart between reads). HTTP error answers are never retried: the server spoke, the
     * caller's status check is the right reaction. The request body publisher is reusable.
     */
    private fun sendWithOneRetry(request: HttpRequest): HttpResponse<String> =
        try {
            http.send(request, HttpResponse.BodyHandlers.ofString())
        } catch (_: java.io.IOException) {
            http.send(request, HttpResponse.BodyHandlers.ofString())
        }

    override fun pull(model: String, onProgress: (Long?, Long?, String) -> Unit) {
        val body = buildJsonObject {
            put("model", model)
            put("stream", true)
        }
        val response = http.send(
            HttpRequest.newBuilder(URI.create("$endpoint/api/pull"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build(),
            HttpResponse.BodyHandlers.ofInputStream(),
        )
        check(response.statusCode() == 200) { "POST /api/pull failed: HTTP ${response.statusCode()}" }
        response.body().bufferedReader().use { reader: BufferedReader ->
            reader.lineSequence().filter { it.isNotBlank() }.forEach { line ->
                val obj: JsonObject = json.parseToJsonElement(line).jsonObject
                obj["error"]?.jsonPrimitive?.content?.let { error("ollama pull failed: $it") }
                onProgress(
                    obj["completed"]?.jsonPrimitive?.long,
                    obj["total"]?.jsonPrimitive?.long,
                    obj["status"]?.jsonPrimitive?.content ?: "",
                )
            }
        }
    }

    companion object {
        /** Ollama's default local endpoint. */
        const val DEFAULT_ENDPOINT = "http://localhost:11434"

        /**
         * Pinned Ollama context window: holds the largest prompt plus the full retry output budget
         * (`PanelReader.NUM_PREDICT_RETRY`) while using far less VRAM than Ollama's 32k default.
         */
        const val NUM_CTX = 12288

        /** Generous read budget: a CPU-mode panel read takes ~a minute (PHASE0_FINDINGS §5). */
        private const val CHAT_TIMEOUT_MINUTES = 10L
    }
}
