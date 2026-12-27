package com.basetool.bpextractor.ui.refinery

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.basetool.bpextractor.ui.Krt
import com.basetool.bpextractor.ui.BoxTitle
import com.basetool.bpextractor.ui.ControlShape
import com.basetool.bpextractor.ui.InnerShape
import com.basetool.bpextractor.ui.RadioMark
import com.basetool.bpextractor.ui.StatusDot
import com.basetool.bpextractor.ui.focusRing
import com.basetool.bpextractor.ui.hudBox
import com.basetool.bpextractor.ui.notice

/** Groups related data under a title and status dot. */
@Composable
fun PanelCard(
    title: String,
    dot: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier.hudBox()) {
        BoxTitle(title, Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp)) {
            StatusDot(dot)
        }
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    }
}

/** A key/value row (`.kv-list`): muted uppercase key, the value as bright data. */
@Composable
fun KeyValueRow(key: String, value: String, valueColor: Color = Krt.Strong) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            key.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = Krt.TextMuted,
            modifier = Modifier.width(110.dp),
        )
        Text(value, style = MaterialTheme.typography.bodyMedium, color = valueColor)
    }
}

/** Groups status details beside a leading stripe. */
@Composable
fun AlertBox(color: Color, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth().notice(color).padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 12.dp)) {
        content()
    }
}

// Round the 14% tint down to an 8-bit alpha to preserve 5:1 contrast on tiles.
private const val CHIP_FILL_ALPHA = 35f / 255f

/** Chip colors over the surrounding panel. */
enum class ChipTone(
    val text: Color,
    val border: Color = text.copy(alpha = 0.38f),
    val fill: Color = text.copy(alpha = CHIP_FILL_ALPHA),
) {
    NEUTRAL(Krt.Strong, Krt.Hairline, Krt.Bar),
    PRIMARY(Krt.OrangeHover),
    SUCCESS(Krt.SuccessText),
    DANGER(Krt.DangerText),
    WARNING(Krt.WarningText),
    INFO(Krt.InfoText),
    MUTED(Krt.TextMuted, Krt.Hairline, Color.Transparent),
}

/** A small inline data label (`.chip`): auto-selected model, resolution tags, crop tags, header badges. */
@Composable
fun KrtChip(text: String, tone: ChipTone = ChipTone.NEUTRAL) {
    Box(
        modifier = Modifier
            .background(tone.fill, InnerShape)
            .border(1.dp, tone.border, InnerShape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = tone.text)
    }
}

/**
 * The §5.1 min/recommended tier bar: three segments (CPU · MIN · EMPF) in the segmented look — the
 * active tier tinted orange with frame and underline, passed tiers green-tinted, upcoming neutral.
 */
@Composable
fun TierBar(labels: List<String>, activeIndex: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .background(Krt.Control, ControlShape)
            .border(1.dp, Krt.ControlBorder, ControlShape)
            .clip(ControlShape),
    ) {
        labels.forEachIndexed { index, label ->
            if (index > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(Krt.ControlBorder))
            val active = index == activeIndex
            val (bg, fg) = when {
                active -> Krt.ControlSelected to Krt.Strong
                index < activeIndex -> Krt.Success.copy(alpha = 0.18f) to Krt.Gray1
                else -> Color.Transparent to Krt.TextMuted
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(bg)
                    .drawWithContent {
                        drawContent()
                        if (active) {
                            val w = 1.dp.toPx()
                            drawRect(Krt.Orange, topLeft = Offset(w / 2f, w / 2f), size = Size(size.width - w, size.height - w), style = Stroke(w))
                            val u = 3.dp.toPx()
                            drawRect(Krt.Orange, topLeft = Offset(0f, size.height - u), size = Size(size.width, u))
                        }
                    }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label.uppercase(), style = MaterialTheme.typography.labelMedium, color = fg)
            }
        }
    }
}

/** A radio option (`input[type=radio]` with its label). */
@Composable
fun KrtRadio(selected: Boolean, label: String, onSelect: () -> Unit, enabled: Boolean = true) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .focusRing(focused)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                interactionSource = interaction,
                indication = null,
                onClick = onSelect,
            )
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default),
    ) {
        RadioMark(selected, enabled)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = if (enabled) Krt.Gray1 else Krt.TextMuted)
    }
}

/** Confidence presentation (§5.4): dot keeps the canonical hue, the text uses accessible tints. */
data class ConfidenceColors(val dot: Color, val text: Color)

/** Map a 0..1 confidence to the §5.4 thresholds: ≥0.90 success / 0.75–0.90 warning / <0.75 danger. */
fun confidenceColors(confidence: Double): ConfidenceColors = when {
    confidence >= 0.90 -> ConfidenceColors(Krt.Success, Krt.SuccessText)
    confidence >= 0.75 -> ConfidenceColors(Krt.Warning, Krt.WarningText)
    else -> ConfidenceColors(Krt.Danger, Krt.DangerText)
}
