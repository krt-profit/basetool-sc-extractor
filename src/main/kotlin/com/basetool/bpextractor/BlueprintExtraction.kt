package com.basetool.bpextractor

import com.basetool.bpextractor.config.AppConfigStore
import com.basetool.bpextractor.ui.i18n.Strings
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun runExtraction(
    scope: CoroutineScope,
    state: AppState,
    strings: Strings,
) {
    val folder = File(state.channelFolder.trim())
    state.toast = null

    var valid = true
    when {
        state.channelFolder.isBlank() -> {
            state.channelError = strings.bpErrSelectChannel
            valid = false
        }
        !folder.isDirectory -> {
            state.channelError = strings.bpErrFolderNotFound(folder.absolutePath)
            valid = false
        }
        else -> state.channelError = null
    }
    state.outputError = null
    if (!valid) {
        state.isError = true
        state.resultSummary = ""
        state.status = strings.bpStatusFixFields
        return
    }

    state.running = true
    state.isError = false
    state.resultSummary = ""
    state.progressDone = 0
    state.progressTotal = 0
    state.bytesDone = 0L
    state.bytesTotal = 0L
    state.skippedFiles = emptyList()
    state.status = strings.bpStatusSearching

    scope.launch {
        try {
            val result = withContext(Dispatchers.IO) {
                BlueprintExtractor.extract(folder) { done, total, bytesDone, bytesTotal, current ->
                    val label = if (current.isBlank()) strings.bpStatusEvaluating else current
                    scope.launch {
                        state.progressDone = done
                        state.progressTotal = total
                        state.bytesDone = bytesDone
                        state.bytesTotal = bytesTotal
                        state.status = strings.bpStatusProcessing(done, total, label)
                    }
                }
            }
            val export = result.export
            state.skippedFiles = result.skippedFiles
            state.localization = result.localization

            if (export.logFilesScanned == 0) {
                state.isError = true
                if (result.skippedFiles.isEmpty()) {
                    state.status = strings.bpStatusNoLogs
                    state.toast = ToastInfo(strings.bpToastNoLogsTitle, strings.bpToastNoLogsBody, error = true)
                } else {
                    state.status = strings.bpStatusAllSkipped(result.skippedFiles.size)
                    state.toast = ToastInfo(strings.bpToastErrorTitle, strings.bpStatusAllSkipped(result.skippedFiles.size), error = true)
                }
                state.running = false
                return@launch
            }

            state.isError = false
            withContext(Dispatchers.IO) { rememberChannelFolder(folder.absolutePath) }
            state.status = ""
            state.resultFile = null
            state.resultExport = export
            state.resultAccounts = result.accounts
            state.selectedAccount = result.defaultAccount
            state.resultSummary = strings.bpSumSuccessTitle
            state.toast = ToastInfo(strings.bpToastDoneTitle, strings.bpToastDoneBody(export.blueprintCount), error = false)
        } catch (t: Throwable) {
            state.isError = true
            state.status = strings.bpStatusError(t.message ?: t::class.simpleName ?: strings.unknownError)
            state.toast = ToastInfo(strings.bpToastErrorTitle, t.message ?: t::class.simpleName ?: strings.unknownError, error = true)
        } finally {
            state.running = false
        }
    }
}

/** Records the last completed folder without changing the consent settings. */
private fun rememberChannelFolder(path: String) {
    AppConfigStore.shared.update { it.copy(lastChannelFolder = path) }
}
