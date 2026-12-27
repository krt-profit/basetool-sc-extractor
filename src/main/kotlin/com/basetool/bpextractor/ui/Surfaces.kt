package com.basetool.bpextractor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** Frames a panel and clips flush rows to its rounded corners. */
fun Modifier.hudBox(
    fill: Color = Krt.Panel,
    hairline: Color = Krt.Hairline,
    bracket: Color = Krt.Orange,
): Modifier = this
    .clip(BoxShape)
    .background(fill)
    .drawWithContent {
        drawContent()
        val length = 18.dp.toPx()
        val stroke = 2.dp.toPx()
        val radius = BoxRadius.toPx() - stroke / 2f
        fun frame() {
            drawRoundRect(
                color = bracket,
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = Size(size.width - stroke, size.height - stroke),
                cornerRadius = CornerRadius(radius),
                style = Stroke(stroke),
            )
        }
        clipRect(right = length, bottom = length) { frame() }
        clipRect(left = size.width - length, top = size.height - length) { frame() }
    }
    .border(1.dp, hairline, BoxShape)

/** Titles a box with a short orange mark at the start of the divider. */
@Composable
fun BoxTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(
        modifier = modifier.fillMaxWidth().drawBehind {
            val rule = 1.dp.toPx()
            val mark = 2.dp.toPx()
            drawRect(Krt.Hairline, Offset(0f, size.height - rule), Size(size.width, rule))
            drawRect(Krt.Orange, Offset(0f, size.height - mark), Size(36.dp.toPx(), mark))
        }.padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text.uppercase(), style = MaterialTheme.typography.titleSmall, color = Krt.Title, modifier = Modifier.weight(1f))
        trailing()
    }
}

/** Frames a notice with a status stripe on its leading edge. */
fun Modifier.notice(stripe: Color): Modifier = this
    .clip(TileShape)
    .background(Krt.Tile)
    .border(1.dp, Krt.Hairline, TileShape)
    .drawWithContent {
        drawContent()
        drawRect(stripe, size = Size(4.dp.toPx(), size.height))
    }
