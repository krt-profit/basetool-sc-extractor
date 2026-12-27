package com.basetool.bpextractor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.basetool.bpextractor.BlueprintExtractor
import com.basetool.bpextractor.ui.i18n.LocalStrings
import com.basetool.bpextractor.ui.refinery.KrtChip

/** Shows the workflows side by side or stacked on narrow screens. */
@Composable
fun StartScreen(
    update: UpdateUiState,
    onUpdateInstall: () -> Unit,
    onUpdateDismiss: () -> Unit,
    onOpen: (MainTab) -> Unit,
    account: AccountController = remember { AccountController() },
    modelUpdate: @Composable () -> Unit = {},
) {
    val strings = LocalStrings.current
    val accountScope = rememberCoroutineScope()
    LaunchedEffect(account) { account.refresh() }
    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(Krt.Canvas)) {
        val compact = maxWidth < 820.dp
        val scroll = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(horizontal = 22.dp, vertical = 16.dp),
        ) {
            GreetingHeader(title = strings.startTitle, subtitle = strings.startSubtitle)
            Spacer(Modifier.height(14.dp))
            if (update !is UpdateUiState.Hidden) {
                UpdateBanner(state = update, onInstall = onUpdateInstall, onDismiss = onUpdateDismiss)
                Spacer(Modifier.height(14.dp))
            }
            modelUpdate()
            Caption(strings.startChooseWorkflow)
            Spacer(Modifier.height(10.dp))

            val cards: @Composable (Modifier, Boolean) -> Unit = { cardModifier, fill ->
                WorkflowCard(
                    title = strings.bpCardTitle,
                    description = strings.bpCardDesc,
                    bullets = strings.bpCardBullets,
                    inputChip = strings.bpCardInputHint,
                    openLabel = strings.startOpen,
                    fill = fill,
                    modifier = cardModifier,
                ) { onOpen(MainTab.BLUEPRINTS) }
                WorkflowCard(
                    title = strings.rfCardTitle,
                    description = strings.rfCardDesc,
                    bullets = strings.rfCardBullets,
                    inputChip = strings.rfCardInputHint,
                    openLabel = strings.startOpen,
                    fill = fill,
                    modifier = cardModifier,
                ) { onOpen(MainTab.REFINERY) }
            }
            if (compact) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) { cards(Modifier.fillMaxWidth(), false) }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) { cards(Modifier.weight(1f).fillMaxHeight(), true) }
            }

            Spacer(Modifier.height(14.dp))
            val details: @Composable (Modifier) -> Unit = { modifier ->
                Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KrtChip(strings.unofficialChip)
                        KrtChip("v${BlueprintExtractor.TOOL_VERSION}")
                    }
                    Text(strings.startLocalNote, style = MaterialTheme.typography.bodySmall, color = Krt.TextMuted)
                }
            }
            if (compact) {
                details(Modifier)
                Spacer(Modifier.height(10.dp))
                AccountStatusRow(account)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    details(Modifier.weight(1f))
                    AccountStatusRow(account)
                }
            }
        }
        KrtVerticalScrollbar(scroll, Modifier.align(Alignment.CenterEnd).fillMaxHeight())
        AccountDisconnectOverlay(account, accountScope)
    }
}

/** Keeps the workflow action at the foot of the card when space permits. */
@Composable
private fun WorkflowCard(
    title: String,
    description: String,
    bullets: List<String>,
    inputChip: String,
    openLabel: String,
    fill: Boolean,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val focused by interaction.collectIsFocusedAsState()
    Column(
        modifier = modifier
            .focusRing(focused, cornerRadius = BoxRadius)
            .hudBox(
                fill = if (hovered) Krt.TileHover else Krt.Panel,
                hairline = if (hovered) Krt.Orange else Krt.Hairline,
            )
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onOpen)
            .padding(18.dp),
    ) {
        BoxTitle(title)
        Spacer(Modifier.height(8.dp))
        Text(
            description,
            style = MaterialTheme.typography.bodyLarge,
            color = Krt.Gray1,
            modifier = if (fill) Modifier.weight(1f) else Modifier,
        )
        Spacer(Modifier.height(16.dp))
        Column(
            Modifier.fillMaxWidth()
                .background(Krt.Tile, TileShape)
                .border(1.dp, Krt.Hairline, TileShape)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            bullets.forEach { bullet ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Box(Modifier.size(6.dp).background(Krt.Orange))
                    Text(bullet, style = MaterialTheme.typography.bodyMedium, color = Krt.Gray1)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            KrtChip(inputChip)
            Spacer(Modifier.weight(1f))
            GhostButton(openLabel, onClick = onOpen)
        }
    }
}
