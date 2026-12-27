package com.basetool.bpextractor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.basetool.bpextractor.ui.BoxTitle
import com.basetool.bpextractor.ui.Caption
import com.basetool.bpextractor.ui.CtaButton
import com.basetool.bpextractor.ui.FieldLabel
import com.basetool.bpextractor.ui.FootNote
import com.basetool.bpextractor.ui.GhostButton
import com.basetool.bpextractor.ui.Krt
import com.basetool.bpextractor.ui.KrtDataStyle
import com.basetool.bpextractor.ui.KrtTextField
import com.basetool.bpextractor.ui.PickerMode
import com.basetool.bpextractor.ui.PickerRequest
import com.basetool.bpextractor.ui.StatusDot
import com.basetool.bpextractor.ui.StepScaffold
import com.basetool.bpextractor.ui.hudBox
import com.basetool.bpextractor.ui.i18n.LocalStrings
import com.basetool.bpextractor.ui.i18n.Strings
import java.io.File
import kotlinx.coroutines.CoroutineScope

/** A read-only validity hint for the channel-folder field, rendered under it in KRT style. */
private data class FolderHint(val dot: Color, val text: String, val textColor: Color)

/**
 * Compute a live hint for the typed channel folder. Pure local `File` stats (cheap, read-only) —
 * it never writes or browses, so it can't fail destructively; a bad path just yields a warning
 * hint, and the extraction re-validates the path itself before running.
 */
private fun channelFolderHint(path: String, strings: Strings): FolderHint {
    val p = path.trim()
    if (p.isEmpty()) {
        return FolderHint(Krt.ControlBorder, strings.bpHintReadsLogs, Krt.TextMuted)
    }
    val dir = File(p)
    if (!dir.isDirectory) {
        return FolderHint(Krt.Danger, strings.bpHintFolderMissing, Krt.DangerText)
    }
    val hasGameLog = File(dir, "Game.log").isFile
    val hasBackups = File(dir, "logbackups").isDirectory
    if (!hasGameLog && !hasBackups) {
        val loose = dir.listFiles()?.count { it.isFile && it.extension.equals("log", ignoreCase = true) } ?: 0
        if (loose > 0) {
            return FolderHint(Krt.Success, strings.bpHintArchiveFolder(loose), Krt.Gray1)
        }
        val suggestion = runCatching { ScInstallLocator.suggestChannel(dir) }.getOrNull()
        val text = suggestion?.let { strings.bpHintWrongFolder + " " + strings.bpHintChannelSuggestion(it.absolutePath) }
            ?: strings.bpHintWrongFolder
        return FolderHint(Krt.Warning, text, Krt.Gray1)
    }
    val found = listOfNotNull(
        "Game.log".takeIf { hasGameLog },
        "logbackups".takeIf { hasBackups },
    ).joinToString(" + ")
    return FolderHint(Krt.Success, strings.bpHintValidFolder(found), Krt.Gray1)
}

/**
 * Blueprint step 1, Konfiguration: the path form beside a context panel, with the start button in
 * the footer. [appScope] is the window-root scope, so the extraction outlives this composable.
 */
@Composable
internal fun BpConfigStep(state: AppState, appScope: CoroutineScope) {
    val strings = LocalStrings.current
    StepScaffold(
        overline = strings.bpStepOverline(1),
        title = strings.bpSteps[0],
        subtitle = strings.bpConfigSubtitle,
        scrollBody = false,
        footer = {
            if (state.isError && state.status.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusDot(Krt.Danger)
                    Text(state.status, style = MaterialTheme.typography.bodySmall, color = Krt.DangerText)
                }
            } else {
                FootNote(strings.bpFootReadOnly)
            }
            Spacer(Modifier.weight(1f))
            CtaButton(
                strings.bpCta,
                enabled = !state.running,
                onClick = { runExtraction(appScope, state, strings) },
            )
        },
    ) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val showContext = maxWidth >= 760.dp
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(modifier = Modifier.weight(1.25f).fillMaxHeight().hudBox().padding(16.dp)) {
                    FieldLabel(strings.bpLabelChannelFolder)
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KrtTextField(
                            value = state.channelFolder,
                            onValueChange = { state.channelFolder = it; state.channelError = null },
                            placeholder = strings.bpPlaceholderChannel,
                            enabled = !state.running,
                            isError = state.channelError != null,
                            supportingText = state.channelError,
                            modifier = Modifier.weight(1f),
                        )
                        GhostButton(
                            strings.browse,
                            enabled = !state.running,
                            modifier = Modifier.height(56.dp),
                            onClick = {
                                state.picker = PickerRequest(
                                    mode = PickerMode.FOLDER,
                                    title = strings.bpPickerChannelTitle,
                                    confirmLabel = strings.bpPickerChannelConfirm,
                                    initialPath = state.channelFolder,
                                ) { state.channelFolder = it; state.channelError = null }
                            },
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    if (state.channelError == null) {
                        val channelHint = remember(state.channelFolder, strings) { channelFolderHint(state.channelFolder, strings) }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusDot(channelHint.dot)
                            Text(
                                channelHint.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = channelHint.textColor,
                            )
                        }
                        val sibling = remember(state.channelFolder) {
                            BlueprintExtractor.siblingChannelFolder(File(state.channelFolder.trim()))
                        }
                        if (sibling != null) {
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatusDot(Krt.Orange)
                                Text(
                                    strings.bpSiblingChannelNote(sibling.name),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Krt.Gray1,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    FieldLabel(strings.bpLabelOutputJson)
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KrtTextField(
                            value = state.outputFile,
                            onValueChange = { state.outputFile = it; state.outputError = null },
                            placeholder = strings.bpPlaceholderOutput,
                            enabled = !state.running,
                            isError = state.outputError != null,
                            supportingText = state.outputError,
                            modifier = Modifier.weight(1f),
                        )
                        GhostButton(
                            strings.browse,
                            enabled = !state.running,
                            modifier = Modifier.height(56.dp),
                            onClick = {
                                state.picker = PickerRequest(
                                    mode = PickerMode.SAVE_FILE,
                                    title = strings.bpPickerSaveTitle,
                                    confirmLabel = strings.bpPickerSaveConfirm,
                                    initialPath = state.outputFile,
                                ) { state.outputFile = it; state.outputError = null }
                            },
                        )
                    }

                    Spacer(Modifier.weight(1f))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Krt.Hairline))
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusDot(Krt.ControlBorder)
                        Text(strings.bpFootAnchored, style = MaterialTheme.typography.bodySmall, color = Krt.TextMuted)
                    }
                }

                if (showContext) BlueprintContext(state, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun BlueprintContext(state: AppState, modifier: Modifier) {
    val strings = LocalStrings.current
    Column(
        modifier = modifier.fillMaxHeight().hudBox(bracket = Krt.Hairline).padding(16.dp),
    ) {
        BoxTitle(strings.bpCtxTitle)
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            strings.bpCtxItems.forEach { item ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    StatusDot(Krt.Orange)
                    Text(item, style = MaterialTheme.typography.bodySmall, color = Krt.Gray1)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Krt.Hairline))
        Spacer(Modifier.height(10.dp))
        Caption(strings.bpCtxLastRun)
        Spacer(Modifier.height(6.dp))
        val export = state.selectedExport
        if (export == null) {
            Text(strings.bpCtxNoRun, style = MaterialTheme.typography.bodySmall, color = Krt.TextMuted)
        } else {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    state.selectedAccount?.handle ?: strings.bpSummaryNoPlayer,
                    style = MaterialTheme.typography.bodySmall,
                    color = Krt.TextMuted,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    strings.bpSumSuccessDetail(export.blueprintCount, export.logFilesScanned),
                    style = KrtDataStyle,
                    color = Krt.Gray1,
                )
            }
        }
    }
}
