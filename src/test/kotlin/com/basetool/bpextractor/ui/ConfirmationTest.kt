package com.basetool.bpextractor.ui

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import com.basetool.bpextractor.ui.refinery.UnsavedChangesOverlay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail

@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class ConfirmationTest {
    @Test
    fun `Enter returns to editing without discarding changes`() = verifyReturn(Key.Enter)

    @Test
    fun `Escape returns to editing without discarding changes`() = verifyReturn(Key.Escape)

    private fun verifyReturn(key: Key) {
        var returns = 0
        ImageComposeScene(640, 520, Density(1f)) {
            KrtTheme {
                UnsavedChangesOverlay(onBack = { returns++ }, onDiscard = { fail("Unexpected discard") })
            }
        }.use { scene ->
            scene.render(0L).close()
            scene.render(16_000_000L).close()
            scene.sendKeyEvent(KeyEvent(key, KeyEventType.KeyDown))
            scene.sendKeyEvent(KeyEvent(key, KeyEventType.KeyUp))
            assertEquals(1, returns)
        }
    }
}
