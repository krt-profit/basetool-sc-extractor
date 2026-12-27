package com.basetool.bpextractor.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.awt.Desktop
import java.io.File
import java.io.IOException
import java.net.URI

/** Opens a public link in the default browser. */
internal fun CoroutineScope.openLink(url: String) = launchDesktopAction { browse(URI(url)) }

/** Opens the export directory in the system file manager. */
internal fun CoroutineScope.openFolder(directory: File) = launchDesktopAction { open(directory) }

private fun CoroutineScope.launchDesktopAction(action: Desktop.() -> Unit) = launch(Dispatchers.IO) {
    try {
        Desktop.getDesktop().action()
    } catch (failure: Exception) {
        if (failure !is IOException && failure !is IllegalArgumentException && failure !is UnsupportedOperationException) {
            throw failure
        }
        System.getLogger(Desktop::class.java.name).log(System.Logger.Level.WARNING, failure.javaClass.simpleName)
    }
}
