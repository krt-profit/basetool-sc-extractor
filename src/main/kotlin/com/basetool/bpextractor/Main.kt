package com.basetool.bpextractor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.basetool.bpextractor.config.AppConfigStore
import com.basetool.bpextractor.refinery.OrtNative
import com.basetool.bpextractor.resources.Res
import com.basetool.bpextractor.resources.basetool_extractor_icon
import com.basetool.bpextractor.resources.basetool_extractor_logo
import com.basetool.bpextractor.resources.made_by_the_community_black
import com.basetool.bpextractor.ui.CommandStrip
import com.basetool.bpextractor.ui.CommunityDisclaimerFooter
import com.basetool.bpextractor.ui.FilePickerDialog
import com.basetool.bpextractor.ui.Krt
import com.basetool.bpextractor.ui.KrtTheme
import com.basetool.bpextractor.ui.KrtTitleBar
import com.basetool.bpextractor.ui.LanguageToggle
import com.basetool.bpextractor.ui.MainTab
import com.basetool.bpextractor.ui.RefineryScreen
import com.basetool.bpextractor.ui.ResizeCorner
import com.basetool.bpextractor.ui.SettingsNotices
import com.basetool.bpextractor.ui.StartScreen
import com.basetool.bpextractor.ui.UpdateUiState
import com.basetool.bpextractor.ui.i18n.Lang
import com.basetool.bpextractor.ui.i18n.LocalStrings
import com.basetool.bpextractor.ui.i18n.stringsFor
import com.basetool.bpextractor.ui.refinery.ModelUpdateBanner
import com.basetool.bpextractor.ui.refinery.RefineryUiState
import com.basetool.bpextractor.update.UpdateChecker
import com.basetool.bpextractor.update.UpdateInfo
import java.awt.Desktop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource

/** Entry point — Basetool SC Extractor is a GUI-only Compose Desktop app. */
fun main() {
    OrtNative.useBundledLibraries()
    guiMain()
}

private fun guiMain() = application {
    val state = remember { AppState() }
    val refinery = remember { RefineryUiState() }
    var lang by remember { mutableStateOf(Lang.DE) }
    var tab by remember { mutableStateOf(MainTab.START) }
    val windowState = rememberWindowState(width = 1180.dp, height = 820.dp)
    val appIcon = painterResource(Res.drawable.basetool_extractor_icon)
    val appMark = painterResource(Res.drawable.basetool_extractor_logo)
    val communityLogo = painterResource(Res.drawable.made_by_the_community_black)
    val appScope = rememberCoroutineScope()

    var update by remember { mutableStateOf<UpdateUiState>(UpdateUiState.Hidden) }
    LaunchedEffect(Unit) {
        val found = withContext(Dispatchers.IO) {
            UpdateChecker.cleanupLeftovers()
            OrtNative.sweepStaleExtractions()
            UpdateChecker.checkForUpdate(BlueprintExtractor.TOOL_VERSION)
        }
        if (found != null) {
            update = UpdateUiState.Available(found)
        }
    }
    var modelUpdateDismissed by remember { mutableStateOf(false) }

    fun installUpdate(info: UpdateInfo) {
        update = UpdateUiState.Downloading(info, 0L, info.msiSizeBytes)
        appScope.launch {
            try {
                val msi = withContext(Dispatchers.IO) {
                    UpdateChecker.downloadMsi(info) { done, total ->
                        appScope.launch { update = UpdateUiState.Downloading(info, done, total) }
                    }
                }
                update = UpdateUiState.Installing(info)
                withContext(Dispatchers.IO) {
                    UpdateChecker.launchInstaller(msi, info.msiSha256, if (lang == Lang.EN) "en" else "de")
                }
                exitApplication()
            } catch (t: Throwable) {
                update = UpdateUiState.Failed(info, t.message ?: t::class.simpleName ?: "I/O")
            }
        }
    }

    Window(
        onCloseRequest = ::exitApplication,
        title = "Basetool SC Extractor",
        icon = appIcon,
        undecorated = true,
        resizable = true,
        state = windowState,
        onPreviewKeyEvent = { event ->
            val isPaste = event.type == KeyEventType.KeyDown && event.isCtrlPressed && event.key == Key.V
            if (isPaste && tab == MainTab.REFINERY && refinery.step == 1 && state.picker == null) {
                refinery.pasteFromClipboard(appScope)
            } else {
                false
            }
        },
    ) {
        val frame = this
        val strings = remember(lang) { stringsFor(lang) }
        KrtTheme {
            CompositionLocalProvider(LocalStrings provides strings) {
                Box(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize().background(Krt.Canvas).border(1.dp, Krt.Hairline)) {
                        frame.KrtTitleBar(
                            windowState,
                            appMark,
                            "Basetool SC Extractor",
                            ::exitApplication,
                            actions = { LanguageToggle(lang) { lang = it } },
                        )
                        StepNavigation(tab, state, refinery) { tab = it }
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            when (tab) {
                                MainTab.START -> StartScreen(
                                    update = update,
                                    onUpdateInstall = {
                                        when (val u = update) {
                                            is UpdateUiState.Available -> installUpdate(u.info)
                                            is UpdateUiState.Failed -> installUpdate(u.info)
                                            else -> {}
                                        }
                                    },
                                    onUpdateDismiss = { update = UpdateUiState.Hidden },
                                    onOpen = { tab = it },
                                    modelUpdate = {
                                        if (!modelUpdateDismissed) {
                                            ModelUpdateBanner(
                                                state = refinery,
                                                appScope = appScope,
                                                onDismiss = { modelUpdateDismissed = true },
                                                modifier = Modifier.padding(bottom = 14.dp),
                                            )
                                        }
                                    },
                                )
                                MainTab.BLUEPRINTS -> ExtractorScreen(state, appScope)
                                MainTab.REFINERY -> RefineryScreen(refinery, appScope, onPicker = { state.picker = it })
                            }
                        }
                        SettingsNotices(AppConfigStore.shared)
                        CommunityDisclaimerFooter(communityLogo)
                    }
                    ResizeCorner(windowState)
                    state.picker?.let { req ->
                        FilePickerDialog(
                            mode = req.mode,
                            title = req.title,
                            confirmLabel = req.confirmLabel,
                            initialPath = req.initialPath,
                            extension = req.extension,
                            onConfirm = { path -> req.onConfirm(path); state.picker = null },
                            onDismiss = { state.picker = null },
                        )
                    }
                }
            }
        }
    }
}


@Composable
private fun StepNavigation(tab: MainTab, state: AppState, refinery: RefineryUiState, openTab: (MainTab) -> Unit) {
    val strings = LocalStrings.current
    val bpStep = blueprintStep(state)
    CommandStrip(
        tab = tab,
        onTab = openTab,
        stepLabels = when (tab) {
            MainTab.BLUEPRINTS -> strings.bpSteps
            MainTab.REFINERY -> strings.rfSteps
            MainTab.START -> null
        },
        stepIndex = when (tab) {
            MainTab.BLUEPRINTS -> bpStep
            MainTab.REFINERY -> refinery.step
            MainTab.START -> 0
        },
        maxReached = when (tab) {
            MainTab.BLUEPRINTS -> if (state.running) -1 else 0
            MainTab.REFINERY -> if (refinery.running) -1 else refinery.maxReached
            MainTab.START -> 0
        },
        onStep = { target ->
            when (tab) {
                MainTab.BLUEPRINTS -> if (target == 0 && !state.running) {
                    state.resultSummary = ""
                    state.status = ""
                    state.isError = false
                }
                MainTab.REFINERY -> if (!refinery.running) refinery.step = target
                MainTab.START -> {}
            }
        },
    )
}
