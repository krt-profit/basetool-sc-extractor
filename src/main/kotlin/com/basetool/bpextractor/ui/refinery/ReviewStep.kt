package com.basetool.bpextractor.ui.refinery

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.basetool.bpextractor.refinery.PanelValues
import com.basetool.bpextractor.refinery.model.RefineryExtractGood
import com.basetool.bpextractor.ui.ButtonTone
import com.basetool.bpextractor.ui.Caption
import com.basetool.bpextractor.ui.CheckMark
import com.basetool.bpextractor.ui.CtaButton
import com.basetool.bpextractor.ui.DISABLED_ALPHA
import com.basetool.bpextractor.ui.FootNote
import com.basetool.bpextractor.ui.GhostButton
import com.basetool.bpextractor.ui.IconGhostButton
import com.basetool.bpextractor.ui.Krt
import com.basetool.bpextractor.ui.KrtDataStyle
import com.basetool.bpextractor.ui.KrtModal
import com.basetool.bpextractor.ui.ControlShape
import com.basetool.bpextractor.ui.KrtSwitch
import com.basetool.bpextractor.ui.StatusDot
import com.basetool.bpextractor.ui.StepScaffold
import com.basetool.bpextractor.ui.WARN
import com.basetool.bpextractor.ui.cancelFocus
import com.basetool.bpextractor.ui.focusRing
import com.basetool.bpextractor.ui.hudBox
import com.basetool.bpextractor.ui.i18n.LocalStrings
import com.basetool.bpextractor.ui.warned
import java.io.File
import kotlin.math.roundToInt

/**
 * The Review & Bestätigung step: head badges, the warning banner, the four order header cards and the
 * goods table with derived confidence. Header values and rows are correctable in place; a corrected
 * row exports at confidence 1.0 and can be restored to the machine read. The export writes
 * [RefineryUiState.reviewedOrder].
 */
@Composable
fun ReviewStep(state: RefineryUiState) {
    val strings = LocalStrings.current
    val result = state.result ?: return
    val order = state.reviewedOrder ?: return
    val machineGoods = result.extract.orders.first().goods
    val validated = result.validated
    var editingRow by remember { mutableStateOf<Int?>(null) }
    val openHeaderEdits = remember { mutableStateListOf<String>() }
    var confirmLeave by remember { mutableStateOf(false) }
    val hasOpenEdit = editingRow != null || openHeaderEdits.isNotEmpty()

    Box(Modifier.fillMaxSize()) {
        StepScaffold(
            overline = strings.rfStepOverline(4),
            title = strings.rfReviewTitle,
            subtitle = strings.rfReviewSubtitle,
            scrollBody = false,
            headRight = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KrtChip(order.panelType, ChipTone.PRIMARY)
                    KrtChip(strings.rfBadgeLayout((order.layoutConfidence * 100).roundToInt()))
                }
            },
            footer = {
                GhostButton(strings.back, onClick = { state.goTo(2) })
                Spacer(Modifier.weight(1f))
                FootNote(strings.rfManualNote)
                CtaButton(
                    strings.rfCtaToExport,
                    onClick = { if (hasOpenEdit) confirmLeave = true else state.goTo(4) },
                )
            },
        ) {
            val resolved = state.resolvedWarnings
            val open = validated.warnings.size - resolved.size
            if (validated.warnings.isEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusDot(Krt.Success)
                    Text(strings.rfNoFlags, style = MaterialTheme.typography.bodyMedium, color = Krt.Gray1)
                }
            } else {
                AlertBox(if (open == 0) Krt.SuccessText else Krt.WarningText) {
                    Text(
                        if (open == 0) strings.rfAllWarningsResolved else strings.rfFlaggedWarnings(open),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Krt.Gray1,
                    )
                    validated.warnings.forEach { warning ->
                        val isResolved = warning in resolved
                        Text(
                            "• " + strings.rfWarningLabel(warning.name) +
                                if (isResolved) " — ${strings.rfWarningResolved}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isResolved) Krt.SuccessText else Krt.TextMuted,
                        )
                    }
                }
            }
            if (open > 0) {
                Spacer(Modifier.height(8.dp))
                FootNote(strings.rfRecaptureHint)
            }
            Spacer(Modifier.height(12.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HeaderCard(
                    title = strings.rfHdrLocation,
                    value = order.rawLocationName,
                    editPrefill = order.rawLocationName ?: "",
                    onCommit = { text ->
                        state.editHeader { it.copy(rawLocationName = text.trim().ifBlank { null }) }
                        true
                    },
                    onEditingChange = { editing -> openHeaderEdits.track(strings.rfHdrLocation, editing) },
                    modifier = Modifier.weight(1f),
                )
                HeaderCard(
                    title = strings.rfHdrMethod,
                    value = order.rawMethodName,
                    editPrefill = order.rawMethodName ?: "",
                    onCommit = { text ->
                        state.editHeader { it.copy(rawMethodName = text.trim().ifBlank { null }) }
                        true
                    },
                    onEditingChange = { editing -> openHeaderEdits.track(strings.rfHdrMethod, editing) },
                    modifier = Modifier.weight(1f),
                )
                HeaderCard(
                    title = strings.rfHdrCost,
                    value = order.expenses?.let { "%,.0f aUEC".format(it) },
                    editPrefill = order.expenses?.let { plainNumber(it) } ?: "",
                    onCommit = { text ->
                        val trimmed = text.trim()
                        when {
                            trimmed.isBlank() -> {
                                state.editHeader { it.copy(expenses = null) }
                                true
                            }
                            else -> PanelValues.toCost(trimmed.replace(",", ""))?.let { cost ->
                                state.editHeader { it.copy(expenses = cost) }
                                true
                            } ?: false
                        }
                    },
                    onEditingChange = { editing -> openHeaderEdits.track(strings.rfHdrCost, editing) },
                    modifier = Modifier.weight(1f),
                )
                HeaderCard(
                    title = strings.rfHdrDuration,
                    value = order.durationMinutes?.let { "${it / 60}h ${it % 60}m" },
                    editPrefill = order.durationMinutes?.let { "${it / 60}h ${it % 60}m" } ?: "",
                    onCommit = { text ->
                        val trimmed = text.trim()
                        when {
                            trimmed.isBlank() -> {
                                state.editHeader { it.copy(durationMinutes = null) }
                                true
                            }
                            else -> PanelValues.toDurationMinutes(trimmed)?.let { minutes ->
                                state.editHeader { it.copy(durationMinutes = minutes) }
                                true
                            } ?: false
                        }
                    },
                    onEditingChange = { editing -> openHeaderEdits.track(strings.rfHdrDuration, editing) },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(12.dp))

            Column(modifier = Modifier.weight(1f).fillMaxWidth().hudBox()) {
                GoodsHeaderRow()
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    order.goods.forEachIndexed { index, good ->
                        if (editingRow == good.rowIndex) {
                            GoodsEditRow(
                                displayed = good,
                                onCommit = { edited ->
                                    val machine = machineGoods.first { it.rowIndex == good.rowIndex }
                                    state.editGood(machine, edited)
                                    editingRow = null
                                },
                                onCancel = { editingRow = null },
                            )
                        } else {
                            GoodsRow(
                                good = good,
                                edited = state.editedGoods.containsKey(good.rowIndex),
                                striped = index % 2 == 1,
                                onEdit = { editingRow = good.rowIndex },
                                onRevert = { state.revertGood(good.rowIndex) },
                            )
                        }
                    }
                }
            }
        }

        if (confirmLeave) {
            UnsavedChangesOverlay(
                onBack = { confirmLeave = false },
                onDiscard = {
                    confirmLeave = false
                    state.goTo(4)
                },
            )
        }
    }
}

/** Track one header card's open/closed inline-edit state in the set-like list (dedup on open). */
private fun SnapshotStateList<String>.track(key: String, editing: Boolean) {
    if (editing) {
        if (key !in this) add(key)
    } else {
        remove(key)
    }
}

/** Default export target: `RefineryExtract.json` next to the screenshots (or Documents). */
internal fun defaultExportPath(state: RefineryUiState): String {
    val base = state.folder.takeIf { it.isNotBlank() && File(it).isDirectory }
        ?: File(System.getProperty("user.home"), "Documents").absolutePath
    return File(base, "RefineryExtract.json").absolutePath
}

/** A double rendered the way a user would type it back ("48928", not "48928.0"). */
private fun plainNumber(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()

/** Width of the trailing per-row actions area (✎ / ↺ resp. ✓ / ✕). */
private val ActionsWidth = 76.dp

/**
 * One order-header card: green ✔ when read, amber ⚠ + "fehlt" when the read came up empty.
 * The ✎ switches the value into an inline edit field; [onCommit] returns false when the typed
 * text does not parse (the field then shows the error state and stays open).
 */
@Composable
private fun HeaderCard(
    title: String,
    value: String?,
    editPrefill: String,
    onCommit: (String) -> Boolean,
    onEditingChange: (Boolean) -> Unit,
    modifier: Modifier,
) {
    val strings = LocalStrings.current
    var editing by remember { mutableStateOf(false) }
    LaunchedEffect(editing) { onEditingChange(editing) }
    val field = rememberTextFieldState()
    var rejectedText by remember { mutableStateOf<String?>(null) }
    val ok = value != null
    val accent = if (ok) Krt.Success else Krt.Warning
    Row(modifier = modifier.hudBox().height(IntrinsicSize.Min)) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(accent))
        Column(Modifier.padding(10.dp).fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Caption(title, modifier = Modifier.weight(1f))
                if (!editing) {
                    IconGhostButton("✎", strings.rfEditRow, onClick = {
                        field.setTextAndPlaceCursorAtEnd(editPrefill)
                        rejectedText = null
                        editing = true
                    })
                }
            }
            Spacer(Modifier.padding(top = 4.dp))
            if (editing) {
                val submit = {
                    val text = field.text.toString()
                    if (onCommit(text)) editing = false else rejectedText = text
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    InlineEditField(
                        state = field,
                        isError = rejectedText == field.text.toString(),
                        modifier = Modifier.weight(1f),
                        onSubmit = submit,
                        onCancel = { editing = false },
                    )
                    ApplyButton(label = null, enabled = true, description = strings.rfEditApply, onClick = submit)
                    IconGhostButton("✕", strings.rfEditCancel, onClick = { editing = false })
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (ok) CheckMark(Krt.SuccessText) else Text(warned(WARN), style = MaterialTheme.typography.bodyMedium, color = Krt.WarningText)
                    Text(
                        value ?: strings.rfMissingValue,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (ok) Krt.Gray1 else Krt.TextMuted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun GoodsHeaderRow() {
    val strings = LocalStrings.current
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(Krt.Bar)
            .drawBehind { drawLine(Krt.Orange, Offset(0f, size.height), Offset(size.width, size.height), 2.dp.toPx()) }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HeaderCell(strings.rfColMaterial, 2.4f)
        HeaderCell(strings.rfColQuality, 1f)
        HeaderCell(strings.rfColInput, 1f)
        HeaderCell(strings.rfColYield, 1f)
        HeaderCell(strings.rfColRefine, 0.8f)
        HeaderCell(strings.rfColConfidence, 1.2f)
        Spacer(Modifier.width(ActionsWidth))
    }
}

@Composable
private fun RowScope.HeaderCell(text: String, weight: Float) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = Krt.Gray1,
        modifier = Modifier.weight(weight),
    )
}

/** One goods row; rows below the 0.90 threshold get the coloured 3px left border (§5.4), [striped] rows the zebra fill. */
@Composable
private fun GoodsRow(
    good: RefineryExtractGood,
    edited: Boolean,
    striped: Boolean,
    onEdit: () -> Unit,
    onRevert: () -> Unit,
) {
    val strings = LocalStrings.current
    val colors = confidenceColors(good.confidence)
    val flagged = good.confidence < 0.90
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .hoverable(interaction)
            .background(
                when {
                    hovered -> Krt.TileHover
                    striped -> Krt.TableStripe
                    else -> Color.Transparent
                },
            )
            .drawBehind { drawLine(Krt.Hairline, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.width(3.dp).fillMaxHeight().background(if (flagged) colors.dot else Color.Transparent),
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(start = 9.dp, end = 12.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DataCell(good.rawMaterialName, 2.4f, Krt.Strong)
            DataCell(good.quality?.toString() ?: "—", 1f, Krt.Strong)
            DataCell(good.inputQuantity?.toString() ?: "—", 1f, Krt.Strong)
            DataCell(good.outputQuantity?.let { "+$it" } ?: "—", 1f, if (good.outputQuantity != null) Krt.SuccessText else Krt.TextMuted)
            DataCell(if (good.refine) "ON" else "OFF", 0.8f, if (good.refine) Krt.Strong else Krt.TextMuted)
            Row(modifier = Modifier.weight(1.2f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusDot(colors.dot)
                Text(
                    "${(good.confidence * 100).roundToInt()} %",
                    style = KrtDataStyle,
                    color = colors.text,
                )
                if (edited) {
                    Text(
                        "✎ " + strings.rfEditedTag.uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = Krt.TextMuted,
                        maxLines = 1,
                    )
                }
            }
            Row(
                modifier = Modifier.width(ActionsWidth),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
            ) {
                if (edited) {
                    IconGhostButton("↺", strings.rfEditRevert, onClick = onRevert)
                }
                IconGhostButton("✎", strings.rfEditRow, onClick = onEdit)
            }
        }
    }
}

/**
 * The in-place editor of one goods row: orange left edge, free text for the material, numeric
 * fields for quality/input/yield (blank = unreadable/absent → null), a clickable ON/OFF toggle,
 * ✓ commits (Enter) and ✕ discards (Escape). ✓ stays disabled while a number does not parse —
 * the offending field shows the danger border.
 */
@Composable
private fun GoodsEditRow(
    displayed: RefineryExtractGood,
    onCommit: (RefineryExtractGood) -> Unit,
    onCancel: () -> Unit,
) {
    val strings = LocalStrings.current
    val nameField = rememberTextFieldState(displayed.rawMaterialName)
    val name = nameField.text.toString()
    val qualityField = rememberTextFieldState(displayed.quality?.toString() ?: "")
    val quality = qualityField.text.toString()
    val inputField = rememberTextFieldState(displayed.inputQuantity?.toString() ?: "")
    val input = inputField.text.toString()
    val outputField = rememberTextFieldState(displayed.outputQuantity?.toString() ?: "")
    val output = outputField.text.toString()
    var refine by remember { mutableStateOf(displayed.refine) }

    val nameOk = name.isNotBlank()
    val qualityOk = quality.isBlank() || quality.trim().toIntOrNull()?.takeIf { it >= 0 } != null
    val inputOk = input.isBlank() || input.trim().toLongOrNull()?.takeIf { it >= 0 } != null
    val outputOk = output.isBlank() || output.trim().toLongOrNull()?.takeIf { it >= 0 } != null
    val valid = nameOk && qualityOk && inputOk && outputOk
    val submit = {
        if (valid) {
            onCommit(
                displayed.copy(
                    rawMaterialName = name.trim(),
                    quality = quality.trim().toIntOrNull(),
                    inputQuantity = input.trim().toLongOrNull(),
                    outputQuantity = output.trim().toLongOrNull(),
                    refine = refine,
                ),
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).background(Krt.Orange.copy(alpha = 0.06f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(Krt.Orange))
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(start = 9.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EditCell(nameField, 2.4f, !nameOk, submit, onCancel)
            EditCell(qualityField, 1f, !qualityOk, submit, onCancel)
            EditCell(inputField, 1f, !inputOk, submit, onCancel)
            EditCell(outputField, 1f, !outputOk, submit, onCancel)
            Box(Modifier.weight(0.8f)) {
                KrtSwitch(checked = refine, onCheckedChange = { refine = it }, label = if (refine) "ON" else "OFF")
            }
            Box(Modifier.weight(1.2f), contentAlignment = Alignment.CenterStart) {
                ApplyButton(label = strings.rfEditApply, enabled = valid, description = strings.rfEditApply, onClick = submit)
            }
            Row(
                modifier = Modifier.width(ActionsWidth),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
            ) {
                IconGhostButton("✕", strings.rfEditCancel, onClick = onCancel)
            }
        }
    }
}

/** A compact inline table edit field in the data style; Enter commits, Escape cancels. */
@Composable
private fun RowScope.EditCell(
    state: TextFieldState,
    weight: Float,
    isError: Boolean,
    onSubmit: () -> Unit,
    onCancel: () -> Unit,
) {
    Box(Modifier.weight(weight).padding(end = 8.dp)) {
        InlineEditField(
            state = state,
            isError = isError,
            modifier = Modifier.fillMaxWidth(),
            onSubmit = onSubmit,
            onCancel = onCancel,
        )
    }
}

/** Edits a single value with focus and validation feedback. */
@Composable
private fun InlineEditField(
    state: TextFieldState,
    isError: Boolean,
    modifier: Modifier,
    onSubmit: () -> Unit,
    onCancel: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    BasicTextField(
        state = state,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = KrtDataStyle.copy(color = if (isError) Krt.DangerText else Krt.Strong),
        cursorBrush = SolidColor(Krt.Orange),
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .background(Krt.Bar, ControlShape)
            .border(
                1.dp,
                when {
                    isError -> Krt.DangerText
                    focused -> Krt.Orange
                    else -> Krt.ControlBorder
                },
                ControlShape,
            )
            .padding(horizontal = 7.dp, vertical = 5.dp)
            .onPreviewKeyEvent { event ->
                when {
                    event.type == KeyEventType.KeyDown && event.key == Key.Enter -> {
                        onSubmit()
                        true
                    }
                    event.type == KeyEventType.KeyDown && event.key == Key.Escape -> {
                        onCancel()
                        true
                    }
                    else -> false
                }
            },
    )
}

/**
 * The filled green "apply this correction" button (`.btn-success`, a state change) that commits a ✎ edit to the export,
 * optionally labelled.
 */
@Composable
private fun ApplyButton(
    label: String?,
    enabled: Boolean,
    description: String,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val focused by interaction.collectIsFocusedAsState()
    val fg = Krt.Black
    Row(
        modifier = Modifier
            .semantics { contentDescription = description }
            .heightIn(min = 32.dp)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .focusRing(focused)
            .background(if (hovered && enabled) Krt.SuccessHover else Krt.Success, ControlShape)
            .hoverable(interaction, enabled = enabled)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        CheckMark(fg)
        if (label != null) {
            Text(
                label.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * §5.4 guard before leaving for the export step with an inline editor still open: a KRT modal (never a
 * native dialog). Either go back and apply (the safe primary CTA), or discard the open editor's
 * not-yet-committed typing and continue. Already-committed corrections are untouched — only the one
 * open editor's uncommitted text is at stake.
 */
@Composable
internal fun UnsavedChangesOverlay(onBack: () -> Unit, onDiscard: () -> Unit) {
    val strings = LocalStrings.current
    KrtModal(
        title = strings.rfUnsavedTitle,
        onDismiss = onBack,
        body = { Text(strings.rfUnsavedBody, style = MaterialTheme.typography.bodyMedium, color = Krt.Gray1) },
        footer = {
            GhostButton(strings.rfUnsavedDiscard, onClick = onDiscard, tone = ButtonTone.QUIET_DANGER)
            CtaButton(strings.rfUnsavedBack, modifier = cancelFocus(), onClick = onBack)
        },
    )
}

@Composable
private fun RowScope.DataCell(text: String, weight: Float, color: Color) {
    Text(text, style = KrtDataStyle, color = color, modifier = Modifier.weight(weight), maxLines = 1)
}
