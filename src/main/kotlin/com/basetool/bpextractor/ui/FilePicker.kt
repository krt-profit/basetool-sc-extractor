package com.basetool.bpextractor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.basetool.bpextractor.ui.i18n.LocalStrings
import com.basetool.bpextractor.ui.i18n.Strings
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The quick-access sidebar targets that exist on this machine (Home/Documents/Desktop/Downloads). */
private fun quickAccess(strings: Strings): List<Pair<String, File>> {
    val home = File(System.getProperty("user.home"))
    return listOf(
        strings.pickerHome to home,
        strings.pickerDocuments to File(home, "Documents"),
        strings.pickerDesktop to File(home, "Desktop"),
        strings.pickerDownloads to File(home, "Downloads"),
    ).filter { it.second.isDirectory }
}

/** Shows the file browser with its own navigation and selection state. */
@Composable
fun FilePickerDialog(
    mode: PickerMode,
    title: String,
    confirmLabel: String,
    initialPath: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    extension: String = "json",
) {
    val scope = rememberCoroutineScope()
    val state = remember(mode, initialPath, extension) { PickerState(mode, initialPath, extension, scope) }
    state.Dialog(title, confirmLabel, onConfirm, onDismiss)
}

@Composable
private fun PickerState.Dialog(
    title: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalStrings.current
    LaunchedEffect(currentDir, reloadTick) {
        listing = null
        listing = withContext(Dispatchers.IO) { listChildren(currentDir, mode, extension) }
    }

    fun confirm() {
        val target = targetPath ?: return
        if (canConfirm) onConfirm(target)
    }

    val rootFocus = remember { FocusRequester() }
    LaunchedEffect(pathEditing) { if (!pathEditing) rootFocus.requestFocus() }
    val swallow = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Krt.Black.copy(alpha = 0.82f))
            .focusRequester(rootFocus)
            .focusable()
            .onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (e.key) {
                    Key.Escape -> {
                        onDismiss()
                        true
                    }
                    Key.Enter, Key.NumPadEnter -> {
                        if (canConfirm && !newFolderOpen) {
                            confirm()
                            true
                        } else {
                            false
                        }
                    }
                    Key.Backspace -> {
                        goUp()
                        true
                    }
                    Key.L -> {
                        if (e.isCtrlPressed) {
                            startPathEdit()
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .padding(22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 880.dp)
                .heightIn(max = 620.dp)
                .fillMaxSize()
                .bloom(Krt.Orange, 20.dp, 0.2f, BoxRadius)
                .hudBox()
                .clickable(interactionSource = swallow, indication = null, onClick = {}),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind { drawLine(Krt.Hairline, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
                    .padding(start = 16.dp, end = 12.dp, top = 13.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Krt.Gray1,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                PickerSquareButton("✕", strings.close, onClick = onDismiss)
            }

            Navigation()
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Sidebar()
                Entries(Modifier.weight(1f).fillMaxHeight(), ::confirm)
            }
            Actions(confirmLabel, ::confirm, onDismiss)
        }
    }
}

@Composable
private fun PickerState.Navigation() {
    val strings = LocalStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Krt.Bar)
            .drawBehind { drawLine(Krt.Hairline, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PickerSquareButton("↑", strings.pickerParentFolder, enabled = currentDir != null, onClick = ::goUp)
        if (pathEditing) {
            PathEditField(
                state = path,
                error = pathError,
                onCommit = ::commitTypedPath,
                onCancel = {
                    pathEditing = false
                    rejectedPath = null
                },
                modifier = Modifier.weight(1f),
            )
        } else {
            Breadcrumb(
                currentDir,
                onNavigate = ::navigateTo,
                onEdit = { startPathEdit() },
                modifier = Modifier.weight(1f),
            )
        }
        PickerSquareButton("✕", strings.pickerClearPath) { startPathEdit(initial = "") }
        FilterField(
            state = filter,
            placeholder = strings.pickerFilter,
            onCommitPath = { text ->
                resolveTypedPath(text, mode)?.let { resolved ->
                    navigateTo(resolved.dir)
                    resolved.fileName?.let(fileNameState::setTextAndPlaceCursorAtEnd)
                    true
                } ?: false
            },
        )
        if (mode == PickerMode.SAVE_FILE) {
            PickerSquareButton("+", strings.pickerNewFolder, enabled = currentDir != null) {
                newFolderOpen = true
                createError = false
            }
        }
    }

    if (pathError) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Krt.Danger.copy(alpha = 0.20f))
                .drawBehind { drawLine(Krt.Hairline, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
                .padding(horizontal = 12.dp, vertical = 4.dp),
        ) {
            Text(warned(WARN + " " + strings.pickerPathNotFound), style = MaterialTheme.typography.bodySmall, color = Krt.DangerText)
        }
    }
}

@Composable
private fun PickerState.Sidebar() {
    val strings = LocalStrings.current
    Column(
        modifier = Modifier
            .width(188.dp)
            .fillMaxHeight()
            .background(Krt.Bar)
            .drawBehind { drawLine(Krt.Hairline, Offset(size.width, 0f), Offset(size.width, size.height), 1.dp.toPx()) }
            .verticalScroll(rememberScrollState())
            .padding(vertical = 10.dp),
    ) {
        Text(
            strings.pickerQuickAccess.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = Krt.TextMuted,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
        val quick = remember(strings) { quickAccess(strings) }
        quick.forEach { (label, dir) ->
            SideItem(label, active = currentDir?.absolutePath == dir.absolutePath) { navigateTo(dir) }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            strings.pickerDrives.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = Krt.TextMuted,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
        val drives = remember { File.listRoots().orEmpty().toList() }
        drives.forEach { root ->
            SideItem(
                displayName(root),
                active = currentDir?.absolutePath == root.absolutePath,
            ) { navigateTo(root) }
        }
    }
}

@Composable
private fun PickerState.Entries(modifier: Modifier, confirm: () -> Unit) {
    val strings = LocalStrings.current
    val view = remember(entries, query, sortKey, sortAscending) {
        val filtered = if (query.isBlank()) {
            entries
        } else {
            entries.filter { it.file.name.contains(query.trim(), ignoreCase = true) }
        }
        sortEntries(filtered, sortKey, sortAscending)
    }
    Column(modifier) {
        ListHeader(
            sortKey = sortKey,
            ascending = sortAscending,
            onSort = { key ->
                if (sortKey == key) sortAscending = !sortAscending else {
                    sortKey = key
                    sortAscending = true
                }
            },
        )
        Box(Modifier.weight(1f).fillMaxWidth().background(Krt.Panel)) {
            when (val l = listing) {
                null -> CenteredNote(strings.pickerLoading)
                is Listing.Denied -> CenteredNote(strings.pickerDenied)
                is Listing.Ok -> Column(Modifier.fillMaxSize()) {
                    if (newFolderOpen) {
                        NewFolderRow(
                            onCreate = { name ->
                                val dir = currentDir
                                val ok = dir != null && isValidFileName(name) &&
                                    runCatching { File(dir, name.trim()).mkdir() }.getOrDefault(false)
                                if (ok) {
                                    newFolderOpen = false
                                    createError = false
                                    reloadTick++
                                } else {
                                    createError = true
                                }
                            },
                            onCancel = {
                                newFolderOpen = false
                                createError = false
                            },
                            error = createError,
                        )
                    }
                    if (view.isEmpty() && !newFolderOpen) {
                        CenteredNote(if (query.isBlank()) strings.pickerEmpty else strings.pickerNoMatch)
                    } else {
                        LazyColumn(Modifier.fillMaxSize()) {
                            itemsIndexed(view, key = { _, entry -> entry.file.path }) { index, entry ->
                                val dimmed = mode == PickerMode.FOLDER && !entry.isDirectory
                                PickerRow(
                                    entry = entry,
                                    strings = strings,
                                    selected = selected?.path == entry.file.path,
                                    striped = index % 2 == 1,
                                    dimmed = dimmed,
                                    onSelect = {
                                        if (!dimmed) {
                                            selected = entry.file
                                            if (mode == PickerMode.SAVE_FILE && !entry.isDirectory) {
                                                fileNameState.setTextAndPlaceCursorAtEnd(entry.file.name)
                                            }
                                        }
                                    },
                                    onActivate = {
                                        when {
                                            entry.isDirectory -> navigateTo(entry.file)
                                            mode == PickerMode.SAVE_FILE -> {
                                                fileNameState.setTextAndPlaceCursorAtEnd(entry.file.name)
                                                confirm()
                                            }
                                            else -> {}
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
        if (mode == PickerMode.SAVE_FILE) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Krt.Bar)
                    .drawBehind { drawLine(Krt.Hairline, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
                Text(
                    strings.pickerShowing("*.${extension.removePrefix(".")}"),
                    style = MaterialTheme.typography.bodySmall,
                    color = Krt.TextMuted,
                )
            }
        }
    }
}

@Composable
private fun PickerState.Actions(confirmLabel: String, confirm: () -> Unit, onDismiss: () -> Unit) {
    val strings = LocalStrings.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind { drawLine(Krt.Hairline, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        if (mode == PickerMode.SAVE_FILE) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    strings.pickerFileName,
                    style = MaterialTheme.typography.labelLarge,
                    color = Krt.TextMuted,
                )
                val borderColor = when {
                    !nameValid -> Krt.DangerText
                    fileExists -> Krt.WarningText
                    else -> Krt.ControlBorder
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .background(Krt.Bar, ControlShape)
                        .border(1.dp, borderColor, ControlShape)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicTextField(
                        state = fileNameState,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = KrtDataStyle.copy(color = Krt.Strong),
                        cursorBrush = SolidColor(Krt.Orange),
                        modifier = Modifier.weight(1f),
                    )
                    Text(".${extension.removePrefix(".")}", style = KrtDataStyle, color = Krt.TextMuted)
                }
            }
            if (fileExists && nameValid) {
                Spacer(Modifier.height(6.dp))
                Text(warned(WARN + " " + strings.pickerOverwrite), style = MaterialTheme.typography.bodySmall, color = Krt.WarningText)
            }
            if (!nameValid) {
                Spacer(Modifier.height(6.dp))
                Text(warned(WARN + " " + strings.pickerInvalidName), style = MaterialTheme.typography.bodySmall, color = Krt.DangerText)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    strings.pickerSelected.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = Krt.TextMuted,
                )
                Text(
                    targetPath ?: strings.pickerComputer,
                    style = KrtDataStyle,
                    color = Krt.Strong,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (createError) {
            Spacer(Modifier.height(6.dp))
            Text(warned(WARN + " " + strings.pickerCreateFailed), style = MaterialTheme.typography.bodySmall, color = Krt.DangerText)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                currentDir?.absolutePath ?: strings.pickerComputer,
                style = MaterialTheme.typography.bodySmall,
                color = Krt.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            GhostButton(strings.cancel, onClick = onDismiss)
            Spacer(Modifier.width(8.dp))
            CtaButton(confirmLabel, enabled = canConfirm, onClick = confirm)
        }
    }
}
