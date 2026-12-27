package com.basetool.bpextractor.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class ThemeContrastTest {
    @Test
    fun defaultTextIsReadableOnEveryDarkSurface() {
        var foreground = Color.Unspecified
        ImageComposeScene(32, 32, Density(1f)) {
            KrtTheme { foreground = LocalContentColor.current }
        }.use { it.render(0L) }
        assertEquals(Krt.Gray1, foreground)
        for (background in listOf(Krt.Canvas, Krt.Panel, Krt.Bar, Krt.Tile, Krt.Control)) {
            assertContrast(foreground, background)
            assertContrast(Krt.TextMuted, background)
        }
        for (background in listOf(Krt.Orange, Krt.OrangeHover, Krt.Success, Krt.SuccessHover)) {
            assertContrast(background, Krt.Black)
        }
    }

    private fun assertContrast(light: Color, dark: Color) {
        assertTrue((light.luminance() + 0.05) / (dark.luminance() + 0.05) >= 4.5)
    }
}
