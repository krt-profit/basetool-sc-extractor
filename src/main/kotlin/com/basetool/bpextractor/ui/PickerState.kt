package com.basetool.bpextractor.ui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class PickerState(
    val mode: PickerMode,
    initialPath: String,
    val extension: String,
    private val scope: CoroutineScope,
) {
    var currentDir by mutableStateOf(initialDirectory(initialPath, mode))
    val fileNameState = TextFieldState(
        if (mode == PickerMode.SAVE_FILE) initialFileName(initialPath, "blueprints.$extension") else "",
    )
    private val fileName get() = fileNameState.text.toString()
    var listing by mutableStateOf<Listing?>(null)
    var selected by mutableStateOf<File?>(null)
    var sortKey by mutableStateOf(PickerSortKey.NAME)
    var sortAscending by mutableStateOf(true)
    val filter = TextFieldState()
    val query get() = filter.text.toString()
    var newFolderOpen by mutableStateOf(false)
    var createError by mutableStateOf(false)
    var reloadTick by mutableStateOf(0)
    var pathEditing by mutableStateOf(false)
    val path = TextFieldState()
    var rejectedPath by mutableStateOf<String?>(null)
    val pathError get() = rejectedPath == path.text.toString()
    private var pathResolving by mutableStateOf(false)
    val entries get() = (listing as? Listing.Ok)?.entries.orEmpty()
    val nameValid get() = mode != PickerMode.SAVE_FILE || isValidFileName(fileName)
    private val finalName get() = if (mode == PickerMode.SAVE_FILE) ensureExtension(fileName.trim(), extension) else ""
    val fileExists get() = mode == PickerMode.SAVE_FILE &&
        entries.any { !it.isDirectory && it.file.name.equals(finalName, ignoreCase = true) }
    private val selectedDir get() = selected?.takeIf { it.isDirectory }
    val targetPath get() = when (mode) {
        PickerMode.FOLDER -> (selectedDir ?: currentDir)?.absolutePath
        PickerMode.SAVE_FILE -> currentDir?.let { File(it, finalName).absolutePath }
    }
    val canConfirm get() = currentDir != null && targetPath != null && (mode == PickerMode.FOLDER || nameValid)

    fun navigateTo(dir: File?) {
        currentDir = dir
        selected = null
        filter.setTextAndPlaceCursorAtEnd("")
        createError = false
        newFolderOpen = false
        rejectedPath = null
    }

    fun startPathEdit(initial: String = currentDir?.absolutePath ?: "") {
        path.edit {
            replace(0, length, initial)
            selection = TextRange(0, initial.length)
        }
        rejectedPath = null
        pathEditing = true
    }

    fun commitTypedPath(text: String) {
        if (pathResolving) return
        pathResolving = true
        val base = currentDir
        scope.launch {
            val resolved = try {
                withContext(Dispatchers.IO) { resolveTypedPath(text, mode, base) }
            } finally {
                pathResolving = false
            }
            if (!pathEditing || currentDir != base || path.text.toString() != text) return@launch
            if (resolved == null) {
                rejectedPath = text
            } else {
                navigateTo(resolved.dir)
                resolved.fileName?.let(fileNameState::setTextAndPlaceCursorAtEnd)
                pathEditing = false
            }
        }
    }

    fun goUp() {
        if (currentDir != null) navigateTo(currentDir?.parentFile)
    }
}
