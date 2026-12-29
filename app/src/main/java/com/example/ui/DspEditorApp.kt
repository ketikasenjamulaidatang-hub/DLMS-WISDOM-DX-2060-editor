package com.example.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.ActiveDialog
import com.example.model.AppLanguage
import com.example.model.ConnectionStatus
import com.example.model.DspTab
import com.example.ui.components.ConsoleButton
import com.example.ui.components.ConsoleButtonTone
import com.example.ui.components.StatusIndicatorPill
import com.example.ui.screens.AboutDialog
import com.example.ui.screens.CaptureLogDialog
import com.example.ui.screens.ChannelNameDialog
import com.example.ui.screens.CompScreen
import com.example.ui.screens.ConnectDialog
import com.example.ui.screens.CopyChannelDialog
import com.example.ui.screens.DelayScreen
import com.example.ui.screens.EqScreen
import com.example.ui.screens.FilePresetDialog
import com.example.ui.screens.GainScreen
import com.example.ui.screens.GateScreen
import com.example.ui.screens.LinkDialog
import com.example.ui.screens.LockDialog
import com.example.ui.screens.MatrixScreen
import com.example.ui.screens.PresetDialog
import com.example.ui.screens.ProtocolHelpDialog
import com.example.ui.screens.SettingIdIpDialog
import com.example.ui.screens.TestToneDialog
import com.example.ui.theme.ActiveTabGreen
import com.example.ui.theme.ChromeTopBarEnd
import com.example.ui.theme.ChromeTopBarStart
import com.example.ui.theme.DeckBackground
import com.example.ui.theme.TabBarBottom
import com.example.ui.theme.TabBarMid
import com.example.ui.theme.TabBarTop
import com.example.ui.theme.TextDark
import com.example.ui.theme.TextLight
import com.example.viewmodel.DspViewModel

@Composable
fun DspEditorApp(
    viewModel: DspViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(state.toastMessage) {
        state.toastMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearToast()
        }
    }

    val isId = state.language == AppLanguage.INDONESIAN

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeckBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // 1. Classic Top Menu Bar (File | Link | Copy | Lock | Setting ID/IP | Test Tone | Channel Name | Lang | Help | About)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(ChromeTopBarStart, ChromeTopBarEnd)))
                .border(0.5.dp, Color(0xFFB5C4D4))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MenuTextButton(if (isId) "Berkas" else "File") { viewModel.openDialog(ActiveDialog.FILE_MENU) }
            MenuTextButton("Link") { viewModel.openDialog(ActiveDialog.LINK) }
            MenuTextButton(if (isId) "Salin" else "Copy") { viewModel.openDialog(ActiveDialog.COPY) }
            MenuTextButton(if (state.isLocked) "Unlock" else "Lock", highlight = state.isLocked) {
                viewModel.openDialog(ActiveDialog.LOCK)
            }
            MenuTextButton("Setting ID/IP") { viewModel.openDialog(ActiveDialog.SETTING_ID_IP) }
            MenuTextButton("Test Tone") { viewModel.openDialog(ActiveDialog.TEST_TONE) }
            MenuTextButton(if (isId) "Nama Kanal" else "Channel Name") { viewModel.openDialog(ActiveDialog.CHANNEL_NAME) }
            MenuTextButton(if (isId) "Bahasa (ID)" else "Lang (EN)") { viewModel.toggleLanguage() }
            MenuTextButton(if (isId) "Protokol" else "Help") { viewModel.openDialog(ActiveDialog.PROTOCOL_HELP) }
            MenuTextButton(
                text = if (state.isCapturing) "● REC (${state.captureLogs.size})" else "Capture",
                highlight = state.isCapturing
            ) { viewModel.openDialog(ActiveDialog.CAPTURE_LOG) }
            MenuTextButton("About") { viewModel.openDialog(ActiveDialog.ABOUT) }
        }

        // 2. Primary Glossy Teal Navigation Tab Bar (Gain Gate Comp Delay Matrix InA InB Out1..Out6 | OffLine)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(TabBarTop, TabBarMid, TabBarBottom)))
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                DspTab.entries.forEach { tab ->
                    val isSelected = state.activeTab == tab
                    val displayLabel = when (tab) {
                        DspTab.IN_A -> state.inputs[0].defaultLabel
                        DspTab.IN_B -> state.inputs[1].defaultLabel
                        else -> tab.label
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("tab_${tab.name.lowercase()}")
                            .clickable { viewModel.selectTab(tab) }
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                            } else {
                                Spacer(Modifier.height(12.dp))
                            }
                            Text(
                                text = displayLabel,
                                color = if (isSelected) ActiveTabGreen else TextLight,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (state.isLocked) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Panel Locked",
                    tint = Color(0xFFFFD84D),
                    modifier = Modifier.size(15.dp).padding(end = 2.dp)
                )
            }

            StatusIndicatorPill(
                status = state.connectionStatus,
                label = when (state.connectionStatus) {
                    ConnectionStatus.ONLINE -> "Online"
                    ConnectionStatus.DEMO -> "Demo"
                    ConnectionStatus.SCANNING -> "Scanning"
                    ConnectionStatus.OFFLINE -> "OffLine"
                },
                onClick = { viewModel.openDialog(ActiveDialog.CONNECT) }
            )
        }

        // 3. Main DSP Editor Workspace
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            when (val tab = state.activeTab) {
                DspTab.GAIN -> GainScreen(
                    state = state,
                    onInputGainChange = viewModel::setInputGain,
                    onOutputGainChange = viewModel::setOutputGain,
                    onToggleInputMute = viewModel::toggleInputMute,
                    onToggleOutputMute = viewModel::toggleOutputMute,
                    onToggleInputPhase = viewModel::toggleInputPhase,
                    onToggleOutputPhase = viewModel::toggleOutputPhase,
                    onToggleInputCurve = viewModel::toggleShowInputCurve,
                    onToggleOutputCurve = viewModel::toggleShowOutputCurve
                )
                DspTab.GATE -> GateScreen(
                    state = state,
                    onSelectInput = viewModel::selectGateInput,
                    onUpdateGate = viewModel::updateGate
                )
                DspTab.COMP -> CompScreen(
                    state = state,
                    onSelectOutput = viewModel::selectCompOutput,
                    onUpdateComp = viewModel::updateComp
                )
                DspTab.DELAY -> DelayScreen(
                    state = state,
                    onInputDelayChange = viewModel::setInputDelay,
                    onOutputDelayChange = viewModel::setOutputDelay,
                    onUnitChange = viewModel::setDelayUnit
                )
                DspTab.MATRIX -> MatrixScreen(
                    state = state,
                    onToggleRoute = viewModel::toggleMatrixRoute,
                    onNavigateTab = viewModel::selectTab
                )
                DspTab.IN_A, DspTab.IN_B -> EqScreen(
                    state = state,
                    isOutput = false,
                    channelIndex = tab.channelIndex,
                    onSelectBand = viewModel::selectPeqBand,
                    onSetShowPhase = viewModel::setEqShowPhase,
                    onToggleShowAll = viewModel::toggleEqShowAll,
                    onToggleOverlay = viewModel::toggleEqOverlayInput,
                    onUpdateBand = { bIdx, fn -> viewModel.updatePeqBand(false, tab.channelIndex, bIdx, fn) },
                    onTogglePeqBypass = { viewModel.toggleChannelPeqBypass(false, tab.channelIndex) },
                    onResetEq = { viewModel.resetChannelEq(false, tab.channelIndex) },
                    onUpdateFilters = { fn -> viewModel.updateFilters(false, tab.channelIndex, fn) },
                    onGainChange = { viewModel.setInputGain(tab.channelIndex, it) },
                    onPhaseToggle = { viewModel.toggleInputPhase(tab.channelIndex) },
                    onMuteToggle = { viewModel.toggleInputMute(tab.channelIndex) }
                )
                else -> EqScreen(
                    state = state,
                    isOutput = true,
                    channelIndex = tab.channelIndex,
                    onSelectBand = viewModel::selectPeqBand,
                    onSetShowPhase = viewModel::setEqShowPhase,
                    onToggleShowAll = viewModel::toggleEqShowAll,
                    onToggleOverlay = viewModel::toggleEqOverlayOutput,
                    onUpdateBand = { bIdx, fn -> viewModel.updatePeqBand(true, tab.channelIndex, bIdx, fn) },
                    onTogglePeqBypass = { viewModel.toggleChannelPeqBypass(true, tab.channelIndex) },
                    onResetEq = { viewModel.resetChannelEq(true, tab.channelIndex) },
                    onUpdateFilters = { fn -> viewModel.updateFilters(true, tab.channelIndex, fn) },
                    onGainChange = { viewModel.setOutputGain(tab.channelIndex, it) },
                    onPhaseToggle = { viewModel.toggleOutputPhase(tab.channelIndex) },
                    onMuteToggle = { viewModel.toggleOutputMute(tab.channelIndex) }
                )
            }
        }

        // 4. Bottom Address / Preset / Store / Recall Status Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(TabBarTop, TabBarMid, TabBarBottom)))
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Address | ID : 1
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF174E70))
                    .border(1.dp, Color(0xFF4D89AB), RoundedCornerShape(10.dp))
                    .clickable { viewModel.openDialog(ActiveDialog.SETTING_ID_IP) }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Address", color = TextLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "ID : ${state.deviceId}",
                    color = Color(0xFF9EE8FF),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }

            // Center: Preset | F00 | Default Preset
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF174E70))
                    .border(1.dp, Color(0xFF4D89AB), RoundedCornerShape(10.dp))
                    .clickable { viewModel.openDialog(ActiveDialog.PRESET) }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Preset", color = TextLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = state.currentPresetCode,
                    color = ActiveTabGreen,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = state.currentPresetName,
                    color = TextLight,
                    fontSize = 10.sp,
                    maxLines = 1
                )
            }

            // Right: Store & Recall buttons
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                ConsoleButton(
                    text = "Store",
                    onClick = { viewModel.openDialog(ActiveDialog.PRESET) },
                    tone = ConsoleButtonTone.SILVER,
                    visualHeight = 24.dp,
                    fontSizeSp = 10f,
                    testTag = "bottom_store_btn",
                    modifier = Modifier.width(64.dp)
                )
                ConsoleButton(
                    text = "Recall",
                    onClick = { viewModel.openDialog(ActiveDialog.PRESET) },
                    tone = ConsoleButtonTone.SILVER,
                    visualHeight = 24.dp,
                    fontSizeSp = 10f,
                    testTag = "bottom_recall_btn",
                    modifier = Modifier.width(64.dp)
                )
            }
        }
    }

    // Active Dialog Host
    when (state.activeDialog) {
        ActiveDialog.CONNECT -> ConnectDialog(
            state = state,
            onModeChange = viewModel::setConnectionMode,
            onScan = viewModel::startScanAndConnect,
            onOpenSet = { viewModel.openDialog(ActiveDialog.SETTING_ID_IP) },
            onDemo = viewModel::enterDemoMode,
            onDisconnect = { viewModel.disconnectHardware() },
            onDismiss = viewModel::dismissDialog
        )
        ActiveDialog.LINK -> LinkDialog(
            state = state,
            onApply = viewModel::updateLinkConfig,
            onDismiss = viewModel::dismissDialog
        )
        ActiveDialog.SETTING_ID_IP -> SettingIdIpDialog(
            state = state,
            onSave = viewModel::updateConnectionSettings,
            onDismiss = viewModel::dismissDialog
        )
        ActiveDialog.TEST_TONE -> TestToneDialog(
            state = state,
            onSelect = viewModel::setTestTone,
            onDismiss = viewModel::dismissDialog
        )
        ActiveDialog.CHANNEL_NAME -> ChannelNameDialog(
            state = state,
            onSave = viewModel::updateChannelNames,
            onDismiss = viewModel::dismissDialog
        )
        ActiveDialog.PRESET -> PresetDialog(
            state = state,
            onRecall = viewModel::recallPreset,
            onStore = viewModel::storeUserPreset,
            onDismiss = viewModel::dismissDialog
        )
        ActiveDialog.COPY -> CopyChannelDialog(
            state = state,
            onCopy = viewModel::copyChannel,
            onDismiss = viewModel::dismissDialog
        )
        ActiveDialog.LOCK -> LockDialog(
            isLocked = state.isLocked,
            onConfirm = viewModel::toggleLock,
            onDismiss = viewModel::dismissDialog
        )
        ActiveDialog.FILE_MENU -> FilePresetDialog(
            onOpenPresets = { viewModel.openDialog(ActiveDialog.PRESET) },
            onResetDefault = { viewModel.recallPreset(isFactory = true, slot = 0) },
            onExportJson = viewModel::exportPresetJson,
            onDismiss = viewModel::dismissDialog
        )
        ActiveDialog.PROTOCOL_HELP -> ProtocolHelpDialog(
            state = state,
            onSendTestQuery = viewModel::sendRawTestPacket,
            onOpenCapture = { viewModel.openDialog(ActiveDialog.CAPTURE_LOG) },
            onClearLogs = viewModel::clearProtocolLogs,
            onDismiss = viewModel::dismissDialog
        )
        ActiveDialog.CAPTURE_LOG -> CaptureLogDialog(
            state = state,
            onToggleCapture = viewModel::toggleCapture,
            onAddMarker = viewModel::addCaptureMarker,
            onSendRawHex = viewModel::sendRawHex,
            onSendTestQuery = viewModel::sendRawTestPacket,
            onClearCapture = viewModel::clearCaptureLogs,
            onExportText = viewModel::buildCaptureExportText,
            onDismiss = viewModel::dismissDialog
        )
        ActiveDialog.ABOUT -> AboutDialog(
            state = state,
            onDismiss = viewModel::dismissDialog
        )
        ActiveDialog.NONE -> Unit
    }
}

@Composable
private fun MenuTextButton(
    text: String,
    highlight: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (highlight) Color(0xFFB32020) else TextDark,
            fontSize = 11.sp,
            fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}
