package com.basetool.bpextractor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.basetool.bpextractor.config.AppConfigStore
import com.basetool.bpextractor.model.BlueprintScan
import com.basetool.bpextractor.model.LogAccount
import com.basetool.bpextractor.ui.CommandStrip
import com.basetool.bpextractor.ui.Krt
import com.basetool.bpextractor.ui.KrtDataStyle
import com.basetool.bpextractor.ui.KrtProgressBar
import com.basetool.bpextractor.ui.KrtSpinner
import com.basetool.bpextractor.ui.KrtToast
import com.basetool.bpextractor.ui.PickerRequest
import com.basetool.bpextractor.ui.StatusDot
import com.basetool.bpextractor.ui.StepScaffold
import com.basetool.bpextractor.ui.hudBox
import com.basetool.bpextractor.ui.i18n.LocalStrings
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay

/** A transient completion notification (success or failure), shown as a toast. */
internal data class ToastInfo(val title: String, val message: String, val error: Boolean)

/** UI state for the blueprint workflow. */
internal class AppState {
    var channelFolder by mutableStateOf(defaultChannelFolder())
    var outputFile by mutableStateOf(defaultOutputPath())
    var running by mutableStateOf(false)
    var progressDone by mutableStateOf(0)
    var progressTotal by mutableStateOf(0)

    /** Byte progress across all files — drives the bar fill within one huge Game.log. */
    var bytesDone by mutableStateOf(0L)
    var bytesTotal by mutableStateOf(0L)

    /** Log files the last run skipped because they could not be read (locked/corrupt). */
    var skippedFiles by mutableStateOf<List<String>>(emptyList())

    /**
     * The localisation the last run detected for the picked install, surfaced only when a run found no
     * blueprints.
     */
    var localization by mutableStateOf(ScLocalization.Detected.NONE)

    /**
     * Live status line. Blank means "initial" — the screen then renders the localized initial
     * hint from the active string catalogue, so the pre-first-action text follows the DE/EN
     * toggle. Event-driven statuses are localized at event time.
     */
    var status by mutableStateOf("")
    var resultSummary by mutableStateOf("")
    var resultFile by mutableStateOf<File?>(null)

    /**
     * The last successful export, feeding the summary screen and the config screen's "last run" line.
     * Not cleared by "Erneut"; only a new run replaces it.
     */
    var resultExport by mutableStateOf<BlueprintScan?>(null)

    /** The accounts the last run found, the preselected one first. */
    var resultAccounts by mutableStateOf<List<LogAccount>>(emptyList())

    /** The member's own account among [resultAccounts]; only its blueprints are shown, saved and sent. */
    var selectedAccount by mutableStateOf<LogAccount?>(null)

    /** [resultExport] narrowed to [selectedAccount]. */
    val selectedExport: BlueprintScan?
        get() {
            val export = resultExport ?: return null
            val account = selectedAccount ?: return export
            return BlueprintExtractor.exportFor(export, account)
        }
    var isError by mutableStateOf(false)
    var channelError by mutableStateOf<String?>(null)
    var outputError by mutableStateOf<String?>(null)
    var toast by mutableStateOf<ToastInfo?>(null)

    /** When non-null, the KRT file/folder picker overlay is shown for this request. */
    var picker by mutableStateOf<PickerRequest?>(null)

    private companion object {
        fun defaultOutputPath(): String {
            val docs = File(System.getProperty("user.home"), "Documents")
            val base = if (docs.isDirectory) docs else File(System.getProperty("user.home"))
            return File(base, "blueprints.json").absolutePath
        }

        /** Returns the folder of the last successful run, else the channel [ScInstallLocator] finds, else empty. */
        fun defaultChannelFolder(): String {
            val remembered = runCatching { AppConfigStore.shared.load().lastChannelFolder }.getOrNull()
            return runCatching { ScInstallLocator.locate(remembered)?.absolutePath }.getOrNull().orEmpty()
        }
    }
}

/**
 * Maps the state to the blueprint step: Konfiguration while idle or on error, Extraktion while
 * running, Zusammenfassung once a result exists. Shared by the [CommandStrip] stepper and the screen
 * body.
 */
internal fun blueprintStep(state: AppState): Int = when {
    state.running -> 1
    state.resultSummary.isNotBlank() -> 2
    else -> 0
}

@Composable
internal fun ExtractorScreen(state: AppState, appScope: CoroutineScope) {
    Box(modifier = Modifier.fillMaxSize().background(Krt.Canvas)) {
        when (blueprintStep(state)) {
            0 -> BpConfigStep(state, appScope)
            1 -> BpRunningStep(state)
            else -> BpSummaryStep(state)
        }

        state.toast?.let { t ->
            LaunchedEffect(t) {
                delay(4500)
                state.toast = null
            }
            Box(
                modifier = Modifier.fillMaxSize().padding(end = 24.dp, bottom = 88.dp),
                contentAlignment = Alignment.BottomEnd,
            ) {
                KrtToast(title = t.title, message = t.message, error = t.error)
            }
        }
    }
}
/** Blueprint step 2 — the transient extraction screen: progress centred in the body. */
@Composable
private fun BpRunningStep(state: AppState) {
    val strings = LocalStrings.current
    StepScaffold(
        overline = strings.bpStepOverline(2),
        title = strings.bpRunningTitle,
        scrollBody = false,
    ) {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().hudBox().padding(20.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(Krt.Orange)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.bpStatusSearching, style = MaterialTheme.typography.bodyMedium, color = Krt.Gray1)
                    Spacer(Modifier.weight(1f))
                    if (state.progressTotal > 0) {
                        Text("${state.progressDone} / ${state.progressTotal}", style = KrtDataStyle, color = Krt.Gray1)
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (state.progressTotal == 0) {
                    KrtSpinner(22.dp)
                } else {
                    val fraction = if (state.bytesTotal > 0) {
                        state.bytesDone.toFloat() / state.bytesTotal
                    } else {
                        state.progressDone.toFloat() / state.progressTotal
                    }
                    KrtProgressBar(fraction = fraction)
                }
                Spacer(Modifier.height(12.dp))
                Text(state.status, style = KrtDataStyle, color = Krt.TextMuted, maxLines = 2)
            }
        }
    }
}
