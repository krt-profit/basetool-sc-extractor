package com.basetool.bpextractor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.basetool.bpextractor.model.BlueprintEnvelope
import com.basetool.bpextractor.model.BlueprintScan
import com.basetool.bpextractor.ui.BoxTitle
import com.basetool.bpextractor.ui.Caption
import com.basetool.bpextractor.ui.CountBadge
import com.basetool.bpextractor.ui.CtaButton
import com.basetool.bpextractor.ui.GhostButton
import com.basetool.bpextractor.ui.Krt
import com.basetool.bpextractor.ui.KrtDataStyle
import com.basetool.bpextractor.ui.PickerMode
import com.basetool.bpextractor.ui.PickerRequest
import com.basetool.bpextractor.ui.RadioMark
import com.basetool.bpextractor.ui.SendController
import com.basetool.bpextractor.ui.SendKind
import com.basetool.bpextractor.ui.SendOverlay
import com.basetool.bpextractor.ui.StatusDot
import com.basetool.bpextractor.ui.StepScaffold
import com.basetool.bpextractor.ui.SyncController
import com.basetool.bpextractor.ui.SyncOverlay
import com.basetool.bpextractor.ui.hudBox
import com.basetool.bpextractor.ui.i18n.LocalStrings
import com.basetool.bpextractor.ui.i18n.Strings
import com.basetool.bpextractor.ui.i18n.StringsEn
import com.basetool.bpextractor.ui.refinery.AlertBox
import com.basetool.bpextractor.ui.refinery.KrtChip
import java.awt.Desktop
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Blueprint step 3 — Zusammenfassung (`REDESIGN_IMPLEMENTATION.md` §4.2): success alert on top,
 * then a two-column body — category bars left, the filling "most recently received" table right.
 * Jump-to-output and "Erneut" live in the head; there is no CTA on this screen.
 */
@Composable
internal fun BpSummaryStep(state: AppState) {
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    val canOpenFiles = remember { Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN) }
    val export = state.selectedExport
    val sendController = remember { SendController() }
    val syncController = remember { SyncController() }
    val langTag = if (strings === StringsEn) "en" else "de"
    val saveBlueprintJson = {
        val export = state.selectedExport
        if (export != null) {
            state.picker =
                PickerRequest(
                    mode = PickerMode.SAVE_FILE,
                    title = strings.bpPickerSaveTitle,
                    confirmLabel = strings.bpPickerSaveConfirm,
                    initialPath = state.outputFile,
                ) { path ->
                    scope.launch {
                        runCatching {
                            withContext(Dispatchers.IO) { BlueprintExtractor.writeJson(BlueprintExtractor.envelopeOf(export), File(path)) }
                        }
                            .onSuccess { state.resultFile = File(path) }
                            .onFailure { t ->
                                state.toast =
                                    ToastInfo(
                                        strings.bpToastErrorTitle,
                                        t.message ?: t::class.simpleName ?: strings.unknownError,
                                        error = true,
                                    )
                            }
                    }
                }
        }
    }
    Box(Modifier.fillMaxSize()) {
        StepScaffold(
            overline = strings.bpStepOverline(3),
            title = strings.bpSummaryTitle,
            scrollBody = false,
            footer = {
                GhostButton(strings.bpCtaExport, onClick = saveBlueprintJson)
                Spacer(Modifier.weight(1f))
                GhostButton(
                    strings.sync.button,
                    onClick = {
                        val selected = state.selectedExport
                        if (selected != null) {
                            syncController.request(
                                scope,
                                BlueprintExtractor.envelopeOf(selected).items,
                                state.selectedAccount?.handle,
                                langTag,
                                strings.send.defaultLabel,
                            )
                        }
                    },
                )
                Spacer(Modifier.width(10.dp))
                CtaButton(
                    strings.send.button,
                    onClick = {
                        val envelope = state.selectedExport?.let { BlueprintExtractor.envelopeOf(it) }
                        when {
                            envelope == null -> {}
                            envelope.items.size > BlueprintEnvelope.MAX_ITEMS ->
                                sendController.refuse(strings.send.errorTooManyItems(envelope.items.size))
                            else ->
                                sendController.request(
                                    scope,
                                    SendKind.BLUEPRINT,
                                    BlueprintExtractor.toJson(envelope),
                                    langTag,
                                    strings.send.defaultLabel,
                                )
                        }
                    },
                )
            },
            headRight = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val file = state.resultFile
                    if (canOpenFiles && file != null) {
                        file.absoluteFile.parentFile?.let { parent ->
                            GhostButton(strings.bpShowInFolder, onClick = { openWithDesktop(parent, scope, state, strings) })
                        }
                        GhostButton(strings.bpOpenJson, onClick = { openWithDesktop(file, scope, state, strings) })
                    }
                    GhostButton(
                        strings.bpAgain,
                        onClick = {
                            state.resultSummary = ""
                            state.status = ""
                            state.isError = false
                        },
                    )
                }
            },
        ) {
            BlueprintNotices(state)
            if (export != null) BlueprintResults(state, export, Modifier.weight(1f))
        }
        SendOverlay(sendController, scope, onSaveLocally = saveBlueprintJson)
        SyncOverlay(syncController, scope)
    }
}

@Composable
private fun BlueprintNotices(state: AppState) {
    val strings = LocalStrings.current
    val export = state.selectedExport
    AlertBox(Krt.SuccessText) {
        Text(strings.bpSumSuccessTitle, style = MaterialTheme.typography.bodyMedium, color = Krt.Gray1)
        if (export != null) {
            Spacer(Modifier.height(4.dp))
            val savedPrefix = state.resultFile?.let { "${it.absolutePath} · " } ?: ""
            Text(
                savedPrefix + "${BlueprintEnvelope.FORMAT} ${BlueprintEnvelope.FORMAT_VERSION} · " +
                    strings.bpSumSuccessDetail(export.blueprintCount, export.logFilesScanned),
                style = MaterialTheme.typography.bodySmall,
                color = Krt.TextMuted,
            )
        }
    }
    if (state.isError && state.status.isNotBlank()) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusDot(Krt.Danger)
            Text(state.status, style = MaterialTheme.typography.bodySmall, color = Krt.DangerText)
        }
    }
    if (state.skippedFiles.isNotEmpty()) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusDot(Krt.Orange)
            Text(
                strings.bpSkippedNote(state.skippedFiles.size, state.skippedFiles.joinToString(", ")),
                style = MaterialTheme.typography.bodySmall,
                color = Krt.Gray1,
                maxLines = 2,
            )
        }
    }
    if (export != null && export.blueprintCount == 0) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusDot(Krt.ControlBorder)
            Column {
                Text(strings.bpSumZeroTitle, style = MaterialTheme.typography.bodySmall, color = Krt.Gray1)
                Text(strings.bpSumZeroBody, style = MaterialTheme.typography.bodySmall, color = Krt.TextMuted)
                state.localization.activeLanguage?.let { lang ->
                    Text(
                        strings.bpSumZeroLanguage(lang),
                        style = MaterialTheme.typography.bodySmall,
                        color = Krt.TextMuted,
                    )
                }
                state.localization.activeLanguageWithoutLabel()?.let { lang ->
                    Text(
                        strings.bpSumZeroLabelMissing(lang),
                        style = MaterialTheme.typography.bodySmall,
                        color = Krt.WarningText,
                    )
                }
            }
        }
    } else if (export != null) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusDot(Krt.ControlBorder)
            Text(
                strings.bpSumRetentionNote,
                style = MaterialTheme.typography.bodySmall,
                color = Krt.TextMuted,
            )
        }
    }
    Spacer(Modifier.height(14.dp))
}

@Composable
private fun BlueprintResults(state: AppState, export: BlueprintScan, modifier: Modifier) {
    val strings = LocalStrings.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(modifier = Modifier.width(290.dp).fillMaxHeight().hudBox(bracket = Krt.Hairline).padding(14.dp)) {
            BoxTitle(strings.bpSummaryByCategory.removeSuffix(":")) {
                CountBadge(export.blueprintCount)
            }
            val categories = remember(export) {
                export.blueprints.groupingBy { it.category }.eachCount()
                    .toList().sortedByDescending { it.second }
            }
            val maxCount = (categories.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.Center,
            ) {
                categories.forEach { (category, count) ->
                    Column(Modifier.padding(vertical = 5.dp)) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                category,
                                style = MaterialTheme.typography.bodySmall,
                                color = Krt.Gray1,
                                modifier = Modifier.weight(1f),
                            )
                            Text("$count", style = KrtDataStyle, color = Krt.Strong)
                        }
                        Spacer(Modifier.height(3.dp))
                        Box(Modifier.fillMaxWidth().height(6.dp).background(Krt.Bar)) {
                            Box(
                                Modifier
                                    .fillMaxWidth(count.toFloat() / maxCount)
                                    .height(6.dp)
                                    .background(Krt.Orange),
                            )
                        }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Krt.Hairline))
            Spacer(Modifier.height(8.dp))
            Caption(strings.bpSummaryPlayers.removeSuffix(":"))
            Spacer(Modifier.height(4.dp))
            AccountSelector(state)
        }

        Column(modifier = Modifier.weight(1f).fillMaxHeight().hudBox(bracket = Krt.Hairline)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Krt.Bar)
                    .drawBehind { drawLine(Krt.Orange, Offset(0f, size.height), Offset(size.width, size.height), 2.dp.toPx()) }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
            ) {
                Text(
                    strings.bpSummaryRecent.uppercase().removeSuffix(":"),
                    style = MaterialTheme.typography.labelMedium,
                    color = Krt.Gray1,
                )
            }
            Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                export.blueprints.asReversed().forEachIndexed { index, bp ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (index % 2 == 1) Krt.TableStripe else Color.Transparent)
                            .drawBehind { drawLine(Krt.Hairline, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            bp.productName,
                            style = MaterialTheme.typography.bodySmall,
                            color = Krt.Strong,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        KrtChip(bp.category)
                        Text(
                            bp.receivedAt.take(16).replace('T', ' '),
                            style = KrtDataStyle,
                            color = Krt.TextMuted,
                        )
                    }
                }
            }
        }
    }
}

/**
 * The accounts the logs belong to, as a radio list: the selected one is checked, and a click selects
 * another. With several accounts a hint says that only the selected one leaves the PC.
 */
@Composable
private fun AccountSelector(state: AppState) {
    val strings = LocalStrings.current
    val accounts = state.resultAccounts
    if (accounts.isEmpty()) {
        Text(strings.bpSummaryNoPlayer, style = MaterialTheme.typography.bodySmall, color = Krt.TextMuted)
        return
    }
    accounts.forEach { account ->
        val selected = account == state.selectedAccount
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectable(selected = selected, enabled = accounts.size > 1, role = Role.RadioButton) { state.selectedAccount = account }
                .padding(vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RadioMark(selected, enabled = accounts.size > 1)
            Text(
                account.handle ?: strings.bpAccountUnknown,
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) Krt.Strong else Krt.TextMuted,
                modifier = Modifier.weight(1f),
            )
            Text(
                strings.bpAccountDetail(account.logFiles, account.blueprintCount),
                style = KrtDataStyle,
                color = if (selected) Krt.Gray1 else Krt.TextMuted,
            )
        }
    }
    if (accounts.size > 1) {
        Spacer(Modifier.height(4.dp))
        Text(strings.bpAccountHint, style = MaterialTheme.typography.bodySmall, color = Krt.InfoText)
    }
}

/**
 * Open [target] (the output file or its containing folder) in the OS default
 * handler. Runs off the UI thread; any failure is reported in the status line
 * rather than thrown. Callers only show the buttons when [Desktop] OPEN is
 * supported, but the try/catch still guards the headless/unsupported edge.
 */
private fun openWithDesktop(target: File, scope: CoroutineScope, state: AppState, strings: Strings) {
    scope.launch {
        try {
            withContext(Dispatchers.IO) { Desktop.getDesktop().open(target) }
        } catch (t: Throwable) {
            state.isError = true
            state.status = strings.cannotOpen(target.name, t.message ?: t::class.simpleName ?: strings.unknownError)
        }
    }
}
