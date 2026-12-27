package com.basetool.bpextractor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.basetool.bpextractor.ui.i18n.LocalStrings
import com.basetool.bpextractor.ui.i18n.Strings
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Human-readable size for the list column (B / KB / MB / GB). */
private fun formatSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024L * 1024 -> "${bytes / 1024} KB"
    bytes < 1024L * 1024 * 1024 -> String.format("%.1f MB", bytes / (1024.0 * 1024))
    else -> String.format("%.1f GB", bytes / (1024.0 * 1024 * 1024))
}

private val MODIFIED_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yy HH:mm")

/** Last-modified column text; blank when the filesystem reported nothing. */
private fun formatModified(epochMillis: Long): String =
    if (epochMillis <= 0) "" else MODIFIED_FORMAT.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))

/** The sortable column header: Name · Größe · Geändert; clicking toggles direction. */
@Composable
internal fun ListHeader(sortKey: PickerSortKey, ascending: Boolean, onSort: (PickerSortKey) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Krt.Bar)
            .drawBehind { drawLine(Krt.Orange, Offset(0f, size.height - 1.dp.toPx()), Offset(size.width, size.height - 1.dp.toPx()), 2.dp.toPx()) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val strings = LocalStrings.current
        HeaderCell(strings.pickerColName, PickerSortKey.NAME, sortKey, ascending, Modifier.weight(1f), onSort)
        HeaderCell(strings.pickerColSize, PickerSortKey.SIZE, sortKey, ascending, Modifier.width(86.dp), onSort, alignEnd = true)
        HeaderCell(strings.pickerColModified, PickerSortKey.MODIFIED, sortKey, ascending, Modifier.width(120.dp), onSort, alignEnd = true)
    }
}

/** One sortable header cell with the ▲/▼ direction marker on the active column. */
@Composable
private fun HeaderCell(
    label: String,
    key: PickerSortKey,
    activeKey: PickerSortKey,
    ascending: Boolean,
    modifier: Modifier,
    onSort: (PickerSortKey) -> Unit,
    alignEnd: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val active = key == activeKey
    val marker = if (!active) "" else if (ascending) " ▲" else " ▼"
    Text(
        (label + marker).uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = when {
            hovered -> Krt.OrangeHover
            active -> Krt.White
            else -> Krt.Gray1
        },
        maxLines = 1,
        textAlign = if (alignEnd) androidx.compose.ui.text.style.TextAlign.End else androidx.compose.ui.text.style.TextAlign.Start,
        modifier = modifier
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = { onSort(key) }),
    )
}

/**
 * One list row: type icon (folder orange / image / file), name, size and modified columns.
 * Single click selects (selection tint + orange left edge), double click enters a directory or confirms a
 * file (SAVE mode). [dimmed] rows (files in FOLDER mode) are faded and ignore clicks.
 */
@Composable
internal fun PickerRow(
    entry: PickerEntry,
    strings: Strings,
    selected: Boolean,
    striped: Boolean,
    dimmed: Boolean,
    onSelect: () -> Unit,
    onActivate: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val contentAlpha = if (dimmed) 0.45f else 1f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                when {
                    selected -> Krt.ControlSelected
                    hovered && !dimmed -> Krt.TileHover
                    striped -> Krt.TableStripe
                    else -> Color.Transparent
                },
            )
            .drawBehind {
                if (selected) drawRect(Krt.Orange, size = Size(3.dp.toPx(), size.height))
            }
            .hoverable(interaction, enabled = !dimmed)
            .pointerInput(entry.file.path, dimmed) {
                detectTapGestures(
                    onTap = { if (!dimmed) onSelect() },
                    onDoubleTap = { if (!dimmed) onActivate() },
                )
            }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        EntryIcon(entry, alpha = contentAlpha)
        Text(
            displayName(entry.file),
            style = MaterialTheme.typography.bodySmall,
            color = (if (selected) Krt.White else Krt.Gray1).copy(alpha = contentAlpha),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            if (entry.isDirectory) strings.pickerFolderType else formatSize(entry.size),
            style = KrtDataStyle,
            color = Krt.TextMuted.copy(alpha = contentAlpha),
            maxLines = 1,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            modifier = Modifier.width(86.dp),
        )
        Text(
            formatModified(entry.modified),
            style = KrtDataStyle,
            color = Krt.TextMuted.copy(alpha = contentAlpha),
            maxLines = 1,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            modifier = Modifier.width(120.dp),
        )
    }
}

/** Image-file extensions that earn the image type icon in the list. */
private val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "bmp", "webp")

/**
 * The 16dp type icon, hand-drawn in the HUD idiom (no icon-font dependency): folders are an
 * orange folder silhouette, images a framed picture with a horizon line, other files a plain
 * document outline.
 */
@Composable
private fun EntryIcon(entry: PickerEntry, alpha: Float) {
    val isImage = !entry.isDirectory && entry.file.extension.lowercase() in IMAGE_EXTENSIONS
    Box(
        modifier = Modifier
            .size(16.dp)
            .drawBehind {
                val s = 1.3.dp.toPx()
                when {
                    entry.isDirectory -> {
                        val tabW = size.width * 0.42f
                        val tabH = size.height * 0.2f
                        val bodyTop = tabH * 0.8f
                        drawRect(
                            Krt.Orange.copy(alpha = alpha),
                            topLeft = Offset(0f, bodyTop),
                            size = Size(size.width, size.height - bodyTop - 1f),
                        )
                        drawRect(Krt.Orange.copy(alpha = alpha), topLeft = Offset(0f, 0f), size = Size(tabW, tabH))
                    }
                    isImage -> {
                        drawRect(Krt.Gray1.copy(alpha = alpha), style = Stroke(s))
                        drawLine(
                            Krt.Gray1.copy(alpha = alpha),
                            Offset(size.width * 0.15f, size.height * 0.72f),
                            Offset(size.width * 0.45f, size.height * 0.4f),
                            s,
                        )
                        drawLine(
                            Krt.Gray1.copy(alpha = alpha),
                            Offset(size.width * 0.45f, size.height * 0.4f),
                            Offset(size.width * 0.85f, size.height * 0.72f),
                            s,
                        )
                    }
                    else -> {
                        drawRect(
                            Krt.TextMuted.copy(alpha = alpha),
                            topLeft = Offset(size.width * 0.12f, 0f),
                            size = Size(size.width * 0.76f, size.height),
                            style = Stroke(s),
                        )
                        drawLine(
                            Krt.TextMuted.copy(alpha = alpha),
                            Offset(size.width * 0.28f, size.height * 0.35f),
                            Offset(size.width * 0.72f, size.height * 0.35f),
                            s,
                        )
                        drawLine(
                            Krt.TextMuted.copy(alpha = alpha),
                            Offset(size.width * 0.28f, size.height * 0.6f),
                            Offset(size.width * 0.72f, size.height * 0.6f),
                            s,
                        )
                    }
                }
            },
    )
}

/** The inline new-folder row (SAVE mode): name field + create/cancel; Enter creates, Esc cancels. */
@Composable
internal fun NewFolderRow(onCreate: (String) -> Unit, onCancel: () -> Unit, error: Boolean) {
    val strings = LocalStrings.current
    val name = rememberTextFieldState(strings.pickerNewFolder)
    fun createFolder() {
        name.text.toString().takeIf { it.isNotBlank() }?.let(onCreate)
    }

    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Krt.ControlSelected)
            .drawBehind { drawRect(Krt.Orange, size = Size(3.dp.toPx(), size.height)) }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BasicTextField(
            state = name,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = MaterialTheme.typography.bodySmall.copy(color = Krt.Strong),
            cursorBrush = SolidColor(Krt.Orange),
            modifier = Modifier
                .weight(1f)
                .background(Krt.Bar, ControlShape)
                .border(1.dp, Krt.Orange, ControlShape)
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .focusRequester(focus)
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.key) {
                        Key.Enter, Key.NumPadEnter -> {
                            createFolder()
                            true
                        }
                        Key.Escape -> {
                            onCancel()
                            true
                        }
                        else -> false
                    }
                },
        )
        if (error) {
            Text(warned(WARN + " " + strings.pickerCreateFailed), style = MaterialTheme.typography.bodySmall, color = Krt.DangerText)
        }
        GhostButton(strings.cancel, onClick = onCancel, compact = true)
        GhostButton(strings.pickerCreate, onClick = ::createFolder, tone = ButtonTone.OUTLINE, compact = true)
    }
}

@Composable
internal fun CenteredNote(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Krt.TextMuted)
    }
}
