package com.basetool.bpextractor.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.basetool.bpextractor.config.AppConfigStore
import com.basetool.bpextractor.config.SettingsProblem
import com.basetool.bpextractor.ui.i18n.LocalStrings

@Composable
internal fun SettingsNotices(store: AppConfigStore) {
    val strings = LocalStrings.current
    val gateway by store.localGateway.collectAsState()
    gateway?.let { Text(strings.localGateway(it), style = MaterialTheme.typography.bodyMedium, color = Krt.WarningText) }
    val failure by store.problem.collectAsState()
    val issue = failure ?: return
    val message = when (issue) {
        SettingsProblem.READ -> strings.settingsRead
        SettingsProblem.CORRUPT -> strings.settingsCorrupt
        SettingsProblem.WRITE -> strings.settingsWrite
    }
    val dismiss = { store.acknowledge(issue) }
    KrtModal(
        title = strings.settingsError,
        onDismiss = dismiss,
        danger = true,
        body = { Text(message, color = Krt.Gray1) },
        footer = { CtaButton(strings.close, onClick = dismiss) },
    )
}
