package com.basetool.bpextractor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.basetool.bpextractor.ui.i18n.LocalStrings
import java.io.File

/** Roots report an empty name (`File("C:\\").name == ""`) — fall back to the path so they show. */
internal fun displayName(file: File): String = file.name.ifBlank { file.path.removeSuffix("\\") }

/** A 32 dp square icon button (`.btn-ghost.btn-icon`: parent folder, clear, new folder, close) with orange hover. */
@Composable
internal fun PickerSquareButton(
    glyph: String,
    description: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val focused by interaction.collectIsFocusedAsState()
    val active = hovered && enabled
    Box(
        modifier = Modifier
            .size(32.dp)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .focusRing(focused)
            .background(if (active) Krt.ControlHover else Krt.Control, ControlShape)
            .border(1.dp, Krt.ControlBorder, ControlShape)
            .hoverable(interaction, enabled = enabled)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null, role = Role.Button, onClickLabel = description, onClick = onClick)
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            glyph,
            style = MaterialTheme.typography.labelLarge,
            color = if (active) Krt.White else Krt.Gray1,
        )
    }
}

/**
 * The clickable breadcrumb: Computer › C:\ › Users › … (horizontally scrollable). Clicking its
 * free area (the crumbs consume their own clicks) switches to the editable path bar, Explorer-
 * style — Ctrl+L does the same; the hover border signals the affordance.
 */
@Composable
internal fun Breadcrumb(
    currentDir: File?,
    onNavigate: (File?) -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    val chain = remember(currentDir) { parentChain(currentDir) }
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Row(
        modifier = modifier
            .height(32.dp)
            .clip(ControlShape)
            .background(Krt.Bar)
            .border(1.dp, if (hovered) Krt.Orange else Krt.ControlBorder, ControlShape)
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onEdit)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CrumbButton(strings.pickerComputer, active = currentDir == null) { onNavigate(null) }
        chain.forEachIndexed { index, segment ->
            Text("›", style = MaterialTheme.typography.bodySmall, color = Krt.TextMuted, modifier = Modifier.padding(horizontal = 2.dp))
            CrumbButton(displayName(segment), active = index == chain.lastIndex) { onNavigate(segment) }
        }
    }
}

/**
 * Edits the breadcrumb path until Enter commits or Escape or focus loss cancels.
 * A rejected path stays editable with an error border.
 */
@Composable
internal fun PathEditField(
    state: TextFieldState,
    error: Boolean,
    onCommit: (String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    val focus = remember { FocusRequester() }
    var hadFocus by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(
        modifier = modifier
            .height(32.dp)
            .background(Krt.Bar, ControlShape)
            .border(1.dp, if (error) Krt.DangerText else Krt.Orange, ControlShape)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (state.text.isEmpty()) {
                Text(strings.pickerPathPlaceholder, style = MaterialTheme.typography.bodySmall, color = Krt.TextMuted)
            }
            BasicTextField(
                state = state,
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle = KrtDataStyle.copy(color = Krt.Strong),
                cursorBrush = SolidColor(Krt.Orange),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
                    .onFocusChanged { state ->
                        if (state.isFocused) hadFocus = true else if (hadFocus) onCancel()
                    }
                    .onPreviewKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (e.key) {
                            Key.Enter, Key.NumPadEnter -> {
                                onCommit(state.text.toString())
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
        }
    }
}

/** One breadcrumb segment: white when current, muted otherwise; orange on hover. */
@Composable
private fun CrumbButton(label: String, active: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Text(
        label,
        style = KrtDataStyle,
        color = when {
            hovered -> Krt.OrangeHover
            active -> Krt.White
            else -> Krt.Gray1
        },
        maxLines = 1,
        modifier = Modifier
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
    )
}

/** The compact type-to-filter field; Enter with a pasted path navigates there instead. */
@Composable
internal fun FilterField(
    state: TextFieldState,
    placeholder: String,
    onCommitPath: (String) -> Boolean,
) {
    var filterFocused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .width(180.dp)
            .height(32.dp)
            .onFocusChanged { filterFocused = it.hasFocus }
            .background(Krt.Bar, ControlShape)
            .border(1.dp, if (filterFocused) Krt.Orange else Krt.ControlBorder, ControlShape)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (state.text.isEmpty()) {
                Text(placeholder, style = MaterialTheme.typography.bodySmall, color = Krt.TextMuted)
            }
            BasicTextField(
                state = state,
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle = MaterialTheme.typography.bodySmall.copy(color = Krt.Strong),
                cursorBrush = SolidColor(Krt.Orange),
                modifier = Modifier
                    .fillMaxWidth()
                    .onPreviewKeyEvent { e ->
                        if (e.type == KeyEventType.KeyDown && (e.key == Key.Enter || e.key == Key.NumPadEnter)) {
                            onCommitPath(state.text.toString())
                        } else {
                            false
                        }
                    },
            )
        }
    }
}

/** One sidebar item (quick access / drive): the selection tint with a 3 dp orange left edge when active. */
@Composable
internal fun SideItem(label: String, active: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .background(
                when {
                    active -> Krt.ControlSelected
                    hovered -> Krt.Control
                    else -> Color.Transparent
                },
            )
            .drawBehind {
                if (active) drawRect(Krt.Orange, size = Size(3.dp.toPx(), size.height))
            }
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, role = Role.Tab, onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(7.dp).background(if (active) Krt.Orange else Krt.ControlBorder))
        Text(
            label,
            style = if (active) MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodySmall,
            color = if (active || hovered) Krt.White else Krt.Gray1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
