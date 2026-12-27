package com.basetool.bpextractor.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.basetool.bpextractor.ui.refinery.ChipTone
import kotlin.test.Test
import kotlin.test.assertTrue

class DesignSystemTest {
    @Test
    fun `status chips remain readable on both panels and tiles`() {
        val statuses = listOf(ChipTone.SUCCESS, ChipTone.INFO, ChipTone.WARNING, ChipTone.DANGER)
        for (tone in statuses) {
            for (surface in listOf(Krt.Panel, Krt.Tile)) {
                val contrast = contrast(tone.text, tone.fill.compositeOver(surface))
                assertTrue(contrast >= 5f, "$tone on $surface has contrast $contrast")
            }
        }
    }

    @Test
    fun `input borders and muted labels meet contrast requirements`() {
        for (surface in listOf(Krt.Bar, Krt.Panel, Krt.Tile, Krt.Control)) {
            assertTrue(contrast(Krt.ControlBorder, surface) >= 3f)
            assertTrue(contrast(Krt.TextMuted, surface) >= 4.5f)
        }
    }

    private fun contrast(light: Color, dark: Color): Float =
        (light.luminance() + 0.05f) / (dark.luminance() + 0.05f)
}
