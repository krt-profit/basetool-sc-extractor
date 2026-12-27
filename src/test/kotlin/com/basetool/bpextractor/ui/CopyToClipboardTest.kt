package com.basetool.bpextractor.ui

import java.awt.datatransfer.Clipboard
import java.awt.datatransfer.DataFlavor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Checks device code transfer without changing the user's clipboard. */
class CopyToClipboardTest {

    @Test
    fun `the code lands on the clipboard verbatim`() {
        val clipboard = Clipboard("device-code")
        assertTrue(copyToClipboard("WXYZ-1234") { clipboard })
        assertEquals("WXYZ-1234", clipboard.getData(DataFlavor.stringFlavor))
    }

    @Test
    fun `an unavailable clipboard does not report a successful copy`() {
        assertFalse(copyToClipboard("WXYZ-1234") { throw IllegalStateException("Clipboard busy") })
    }
}
