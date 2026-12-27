package com.basetool.bpextractor.config

import com.basetool.bpextractor.net.TransportPolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

/**
 * Non-secret app configuration, persisted in `%APPDATA%\Basetool SC Extractor\config.json` outside
 * the install directory. Two flows write it, so every write is load, `copy(…)`, save.
 *
 * @param ingestBaseUrl base URL of the ingest gateway the export is sent to
 * @param consentGiven `true` once the user accepted the first-send consent
 * @param lastChannelFolder the folder of the last successful extraction, pre-filled on the next
 *   start; `null` until the first run
 * @param installationLabel the label the member chose for this installation in the Basetool's
 *   „Verbundene Anwendungen" (REQ-XCH-007); `null` until they chose one
 * @param blueprintSyncEnabled `true` once the member switched the direct blueprint sync on
 */
@Serializable
data class AppConfig(
    val ingestBaseUrl: String = DEFAULT_INGEST_BASE_URL,
    val consentGiven: Boolean = false,
    val lastChannelFolder: String? = null,
    val installationLabel: String? = null,
    val blueprintSyncEnabled: Boolean = false,
) {
    companion object {
        /** Prod ingest gateway host (behind the basetool's edge proxy); override in config.json for dev. */
        const val DEFAULT_INGEST_BASE_URL = TransportPolicy.PRODUCTION_INGEST
    }
}

enum class SettingsProblem { READ, CORRUPT, WRITE }

/** Persists settings outside the install directory and exposes failures to the window. */
class AppConfigStore(private val dir: File = defaultDir()) {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }
    private val file = File(dir, "config.json")
    private val pending = MutableStateFlow<SettingsProblem?>(null)
    val problem = pending.asStateFlow()
    private val gateway = MutableStateFlow<String?>(null)
    val localGateway = gateway.asStateFlow()

    fun acknowledge(issue: SettingsProblem) {
        pending.compareAndSet(issue, null)
    }

    private fun report(issue: SettingsProblem) {
        System.getLogger("settings").log(System.Logger.Level.WARNING, "Settings operation failed: {0}", issue)
        pending.value = issue
    }

    private fun read(): AppConfig {
        if (Files.notExists(file.toPath())) return AppConfig()
        val source = file.readText()
        return try {
            json.decodeFromString<AppConfig>(source)
        } catch (_: SerializationException) {
            val backup = generateSequence(0) { it + 1 }
                .map { File(dir, if (it == 0) "config.json.bak" else "config.json.bak.$it") }
                .first { !it.exists() }
            Files.move(file.toPath(), backup.toPath())
            report(SettingsProblem.CORRUPT)
            AppConfig()
        }
    }

    @Synchronized
    fun load(): AppConfig = try {
        read().also { gateway.value = it.ingestBaseUrl.takeIf(TransportPolicy::isLocalOrigin) }
    } catch (_: IOException) {
        report(SettingsProblem.READ)
        AppConfig()
    }

    fun save(config: AppConfig): Boolean = update { config }

    /** Serializes read-modify-write across the folder, consent and sync flows. */
    @Synchronized
    fun update(change: (AppConfig) -> AppConfig): Boolean = try {
        Files.createDirectories(dir.toPath())
        val content = json.encodeToString(AppConfig.serializer(), change(read()))
        val pendingFile = Files.createTempFile(dir.toPath(), "config-", ".tmp")
        try {
            Files.writeString(pendingFile, content)
            Files.move(pendingFile, file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(pendingFile)
        }
        true
    } catch (_: IOException) {
        report(SettingsProblem.WRITE)
        false
    }

    companion object {
        val shared by lazy { AppConfigStore() }

        /**
         * {@code %APPDATA%\Basetool SC Extractor} (Roaming), falling back to
         * {@code ~/AppData/Roaming}. Roaming, not Local, so this data dir is outside the
         * {@code %LOCALAPPDATA%} install dir and the MSI uninstall stays restloss.
         */
        private fun defaultDir(): File {
            val appData =
                System.getenv("APPDATA")
                    ?: (System.getProperty("user.home") + File.separator + "AppData" + File.separator + "Roaming")
            return File(appData, "Basetool SC Extractor")
        }
    }
}
