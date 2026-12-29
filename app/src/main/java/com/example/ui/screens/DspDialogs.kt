package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.content.Intent
import com.example.model.ActiveDialog
import com.example.model.ConnectionMode
import com.example.model.ConnectionStatus
import com.example.model.DspUiState
import com.example.model.LinkConfig
import com.example.model.LogEntryKind
import com.example.model.SINE_WAVE_FREQUENCIES
import com.example.model.TestToneType
import com.example.model.formatFrequency
import com.example.ui.components.ConsoleButton
import com.example.ui.components.ConsoleButtonTone
import com.example.ui.theme.ButtonSilverBottom
import com.example.ui.theme.ButtonSilverTop
import com.example.ui.theme.DeckBorder
import com.example.ui.theme.DeckHeaderBlue
import com.example.ui.theme.DeckPanelLight
import com.example.ui.theme.GraphBackground
import com.example.ui.theme.TextDark
import com.example.ui.theme.TextLight
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun ClassicWindowDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 310.dp, max = 560.dp)
                .padding(16.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFFF3F6FA), Color(0xFFD5E0EC))))
                .border(1.5.dp, Color(0xFF5D7690), RoundedCornerShape(8.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color(0xFFEAF0F7), Color(0xFFC6D5E6))))
                    .padding(start = 12.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    color = TextDark,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close dialog",
                        tint = TextDark,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Box(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                content()
            }
        }
    }
}

@Composable
fun ConnectDialog(
    state: DspUiState,
    onModeChange: (ConnectionMode) -> Unit,
    onScan: () -> Unit,
    onOpenSet: () -> Unit,
    onDemo: () -> Unit,
    onDisconnect: () -> Unit,
    onDismiss: () -> Unit
) {
    ClassicWindowDialog(title = "Connect", onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Mode selector (LAN / TCP-IP or USB RS232)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ConnectionMode.entries.forEach { mode ->
                    ConsoleButton(
                        text = mode.label,
                        onClick = { onModeChange(mode) },
                        tone = if (state.connectionMode == mode) ConsoleButtonTone.TEAL else ConsoleButtonTone.SILVER,
                        visualHeight = 28.dp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { state.scanProgress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(3.dp)),
                color = Color(0xFF0A66C2),
                trackColor = Color(0xFFC0D0E0)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White, RoundedCornerShape(4.dp))
                    .border(1.dp, DeckBorder, RoundedCornerShape(4.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = state.statusMessage,
                    color = if (state.connectionStatus == ConnectionStatus.ONLINE) Color(0xFF147A26) else TextDark,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (state.connectionMode == ConnectionMode.TCP_IP) {
                    Text(
                        text = "Target: ${state.ipAddress}:${state.tcpPort}  •  ID: ${state.deviceId}",
                        color = Color(0xFF42586E),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                } else {
                    Text(
                        text = "Serial: 115200 8N1  •  USB found: ${state.availableUsbDevices.size}",
                        color = Color(0xFF42586E),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    state.availableUsbDevices.forEach { dev ->
                        Text("• $dev", color = TextDark, fontSize = 10.sp)
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ConsoleButton(
                    text = "Scanning",
                    onClick = onScan,
                    tone = ConsoleButtonTone.TEAL,
                    testTag = "connect_scan_btn",
                    modifier = Modifier.weight(1f)
                )
                ConsoleButton(
                    text = "Set",
                    onClick = onOpenSet,
                    tone = ConsoleButtonTone.SILVER,
                    testTag = "connect_set_btn",
                    modifier = Modifier.weight(1f)
                )
                ConsoleButton(
                    text = "Demo",
                    onClick = onDemo,
                    tone = ConsoleButtonTone.AMBER,
                    testTag = "connect_demo_btn",
                    modifier = Modifier.weight(1f)
                )
            }
            if (state.connectionStatus == ConnectionStatus.ONLINE || state.connectionStatus == ConnectionStatus.DEMO) {
                ConsoleButton(
                    text = "Disconnect (${state.connectedLabel})",
                    onClick = onDisconnect,
                    tone = ConsoleButtonTone.RED,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun LinkDialog(
    state: DspUiState,
    onApply: (LinkConfig) -> Unit,
    onDismiss: () -> Unit
) {
    var inAGroup by remember { mutableIntStateOf(state.linkConfig.inAGroup) }
    var inBGroup by remember { mutableIntStateOf(state.linkConfig.inBGroup) }
    val outGroups = remember { mutableStateListOf<Int>().apply { addAll(state.linkConfig.outputGroups) } }

    ClassicWindowDialog(title = "Link Selection", onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Input Link columns
                Row(
                    modifier = Modifier
                        .background(Color(0xFFEBF2F9), RoundedCornerShape(4.dp))
                        .border(1.dp, DeckBorder, RoundedCornerShape(4.dp))
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(state.inputs[0].name, color = DeckHeaderBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        ConsoleButton("InA", { inAGroup = 0 }, tone = if (inAGroup == 0) ConsoleButtonTone.GREEN else ConsoleButtonTone.SILVER, visualHeight = 22.dp, fontSizeSp = 10f, modifier = Modifier.width(56.dp))
                        ConsoleButton("InB", { inAGroup = 1 }, tone = if (inAGroup == 1) ConsoleButtonTone.GREEN else ConsoleButtonTone.SILVER, visualHeight = 22.dp, fontSizeSp = 10f, modifier = Modifier.width(56.dp))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(state.inputs[1].name, color = DeckHeaderBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        ConsoleButton("InA", { inBGroup = 0 }, tone = if (inBGroup == 0) ConsoleButtonTone.GREEN else ConsoleButtonTone.SILVER, visualHeight = 22.dp, fontSizeSp = 10f, modifier = Modifier.width(56.dp))
                        ConsoleButton("InB", { inBGroup = 1 }, tone = if (inBGroup == 1) ConsoleButtonTone.GREEN else ConsoleButtonTone.SILVER, visualHeight = 22.dp, fontSizeSp = 10f, modifier = Modifier.width(56.dp))
                    }
                }

                // Output Link columns (Out1..Out6)
                Row(
                    modifier = Modifier
                        .background(Color(0xFFEBF2F9), RoundedCornerShape(4.dp))
                        .border(1.dp, DeckBorder, RoundedCornerShape(4.dp))
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (col in 0..5) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(state.outputs[col].name, color = DeckHeaderBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            for (grp in 0..5) {
                                val selected = outGroups[col] == grp
                                ConsoleButton(
                                    text = "Out${grp + 1}",
                                    onClick = { outGroups[col] = grp },
                                    tone = if (selected) ConsoleButtonTone.GREEN else ConsoleButtonTone.SILVER,
                                    visualHeight = 20.dp,
                                    fontSizeSp = 9.5f,
                                    modifier = Modifier.width(54.dp)
                                )
                            }
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ConsoleButton(
                    text = "Set",
                    onClick = { onApply(LinkConfig(inAGroup, inBGroup, outGroups.toList())) },
                    tone = ConsoleButtonTone.TEAL,
                    modifier = Modifier.weight(1f)
                )
                ConsoleButton(
                    text = "Exit",
                    onClick = onDismiss,
                    tone = ConsoleButtonTone.SILVER,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun SettingIdIpDialog(
    state: DspUiState,
    onSave: (deviceId: Int, ip: String, port: Int, baudRate: Int, mode: ConnectionMode) -> Unit,
    onDismiss: () -> Unit
) {
    var idText by remember { mutableStateOf(state.deviceId.toString()) }
    var ipText by remember { mutableStateOf(state.ipAddress) }
    var portText by remember { mutableStateOf(state.tcpPort.toString()) }
    var selectedBaud by remember { mutableIntStateOf(state.baudRate) }
    var mode by remember { mutableStateOf(state.connectionMode) }

    ClassicWindowDialog(title = "Setting ID/IP", onDismiss = onDismiss) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ConnectionMode.entries.forEach { m ->
                    ConsoleButton(
                        text = m.label,
                        onClick = { mode = m },
                        tone = if (mode == m) ConsoleButtonTone.TEAL else ConsoleButtonTone.SILVER,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            OutlinedTextField(
                value = idText,
                onValueChange = { idText = it.filter(Char::isDigit).take(3) },
                label = { Text("Input ID Number (1~254)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = ipText,
                onValueChange = { ipText = it },
                label = { Text("Input IP Address") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = portText,
                onValueChange = { portText = it.filter(Char::isDigit).take(5) },
                label = { Text("TCP Port (default 5000 / 4001 / 8899)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "USB RS232 Baud Rate (8N1, default 115200):",
                fontSize = 10.sp,
                color = TextDark,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(115200, 57600, 38400, 19200, 9600).forEach { b ->
                    ConsoleButton(
                        text = b.toString(),
                        onClick = { selectedBaud = b },
                        tone = if (selectedBaud == b) ConsoleButtonTone.GREEN else ConsoleButtonTone.SILVER,
                        visualHeight = 24.dp,
                        fontSizeSp = 10f,
                        modifier = Modifier.width(68.dp)
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ConsoleButton(
                    text = "Set",
                    onClick = {
                        onSave(
                            idText.toIntOrNull()?.coerceIn(1, 254) ?: 1,
                            ipText.ifBlank { "192.168.1.101" },
                            portText.toIntOrNull()?.coerceIn(1, 65535) ?: 5000,
                            selectedBaud,
                            mode
                        )
                        onDismiss()
                    },
                    tone = ConsoleButtonTone.TEAL,
                    modifier = Modifier.weight(1f)
                )
                ConsoleButton(text = "Exit", onClick = onDismiss, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun TestToneDialog(
    state: DspUiState,
    onSelect: (TestToneType, Float) -> Unit,
    onDismiss: () -> Unit
) {
    var freqMenuOpen by remember { mutableStateOf(false) }

    ClassicWindowDialog(title = "Input Signal Select", onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { onSelect(TestToneType.ANALOG, state.testToneFreqHz) }) {
                RadioButton(selected = state.testToneType == TestToneType.ANALOG, onClick = { onSelect(TestToneType.ANALOG, state.testToneFreqHz) })
                Text("Analog Input", color = TextDark, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { onSelect(TestToneType.PINK_NOISE, state.testToneFreqHz) }) {
                    RadioButton(selected = state.testToneType == TestToneType.PINK_NOISE, onClick = { onSelect(TestToneType.PINK_NOISE, state.testToneFreqHz) })
                    Text("Pink Noise", color = TextDark, fontSize = 12.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { onSelect(TestToneType.WHITE_NOISE, state.testToneFreqHz) }) {
                    RadioButton(selected = state.testToneType == TestToneType.WHITE_NOISE, onClick = { onSelect(TestToneType.WHITE_NOISE, state.testToneFreqHz) })
                    Text("White Noise", color = TextDark, fontSize = 12.sp)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RadioButton(selected = state.testToneType == TestToneType.SINE_WAVE, onClick = { onSelect(TestToneType.SINE_WAVE, state.testToneFreqHz) })
                Text("Sine Wave", color = TextDark, fontSize = 12.sp)
                Box {
                    Box(
                        modifier = Modifier
                            .width(96.dp)
                            .background(Color.White, RoundedCornerShape(4.dp))
                            .border(1.dp, DeckBorder, RoundedCornerShape(4.dp))
                            .clickable { freqMenuOpen = true }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(formatFrequency(state.testToneFreqHz), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                    DropdownMenu(expanded = freqMenuOpen, onDismissRequest = { freqMenuOpen = false }) {
                        SINE_WAVE_FREQUENCIES.forEach { f ->
                            DropdownMenuItem(
                                text = { Text(formatFrequency(f)) },
                                onClick = {
                                    onSelect(TestToneType.SINE_WAVE, f)
                                    freqMenuOpen = false
                                }
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            ConsoleButton(text = "Exit", onClick = onDismiss, tone = ConsoleButtonTone.TEAL, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun ChannelNameDialog(
    state: DspUiState,
    onSave: (List<String>, List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val inNames = remember { mutableStateListOf<String>().apply { addAll(state.inputs.map { it.name }) } }
    val outNames = remember { mutableStateListOf<String>().apply { addAll(state.outputs.map { it.name }) } }

    ClassicWindowDialog(title = "Channel Name", onDismiss = onDismiss) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(modifier = Modifier.weight(0.45f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (i in 0..1) {
                        OutlinedTextField(
                            value = inNames[i],
                            onValueChange = { inNames[i] = it.take(10) },
                            label = { Text(state.inputs[i].defaultLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Column(modifier = Modifier.weight(0.55f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (i in 0..5) {
                        OutlinedTextField(
                            value = outNames[i],
                            onValueChange = { outNames[i] = it.take(10) },
                            label = { Text(state.outputs[i].defaultLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ConsoleButton(text = "Set", onClick = { onSave(inNames.toList(), outNames.toList()) }, tone = ConsoleButtonTone.TEAL, modifier = Modifier.weight(1f))
                ConsoleButton(text = "Exit", onClick = onDismiss, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun PresetDialog(
    state: DspUiState,
    onRecall: (isFactory: Boolean, slot: Int) -> Unit,
    onStore: (slot: Int, name: String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedSlot by remember { mutableIntStateOf(if (state.currentPresetSlot == 0) 1 else state.currentPresetSlot) }
    var presetName by remember {
        mutableStateOf(
            state.savedUserPresets.firstOrNull { it.slotNumber == selectedSlot }?.name ?: "User %02d".format(selectedSlot)
        )
    }

    ClassicWindowDialog(title = "Preset Store / Recall", onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ConsoleButton(
                text = "Recall F00 — Default Preset",
                onClick = { onRecall(true, 0) },
                tone = ConsoleButtonTone.AMBER,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = presetName,
                onValueChange = { presetName = it.take(24) },
                label = { Text("Preset Name (U%02d)".format(selectedSlot)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 180.dp)
                    .background(Color.White, RoundedCornerShape(4.dp))
                    .border(1.dp, DeckBorder, RoundedCornerShape(4.dp))
                    .verticalScroll(rememberScrollState())
            ) {
                for (slot in 1..30) {
                    val saved = state.savedUserPresets.firstOrNull { it.slotNumber == slot }
                    val isSel = slot == selectedSlot
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isSel) Color(0xFFD5E9FF) else Color.Transparent)
                            .clickable {
                                selectedSlot = slot
                                presetName = saved?.name ?: "User %02d".format(slot)
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("U%02d".format(slot), fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = TextDark)
                        Text(saved?.name ?: "— Empty —", fontSize = 11.sp, color = if (saved != null) TextDark else Color.Gray)
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ConsoleButton(text = "Store U%02d".format(selectedSlot), onClick = { onStore(selectedSlot, presetName) }, tone = ConsoleButtonTone.GREEN, modifier = Modifier.weight(1f))
                ConsoleButton(text = "Recall U%02d".format(selectedSlot), onClick = { onRecall(false, selectedSlot) }, tone = ConsoleButtonTone.TEAL, modifier = Modifier.weight(1f))
                ConsoleButton(text = "Exit", onClick = onDismiss, modifier = Modifier.weight(0.8f))
            }
        }
    }
}

@Composable
fun CopyChannelDialog(
    state: DspUiState,
    onCopy: (isOutput: Boolean, fromIndex: Int, toIndices: Set<Int>) -> Unit,
    onDismiss: () -> Unit
) {
    var isOutput by remember { mutableStateOf(true) }
    var fromIndex by remember { mutableIntStateOf(0) }
    val targets = remember { mutableStateListOf<Int>() }

    ClassicWindowDialog(title = "Copy Channel Parameters", onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ConsoleButton("Input (InA/B)", { isOutput = false; fromIndex = 0; targets.clear() }, tone = if (!isOutput) ConsoleButtonTone.TEAL else ConsoleButtonTone.SILVER, modifier = Modifier.weight(1f))
                ConsoleButton("Output (Out1–6)", { isOutput = true; fromIndex = 0; targets.clear() }, tone = if (isOutput) ConsoleButtonTone.TEAL else ConsoleButtonTone.SILVER, modifier = Modifier.weight(1f))
            }
            val names = if (isOutput) state.outputs.map { it.name } else state.inputs.map { it.name }
            Text("Source:", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = TextDark)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                names.forEachIndexed { idx, n ->
                    ConsoleButton(n, { fromIndex = idx; targets.remove(idx) }, tone = if (fromIndex == idx) ConsoleButtonTone.AMBER else ConsoleButtonTone.SILVER, modifier = Modifier.width(64.dp))
                }
            }
            Text("Copy To:", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = TextDark)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                names.forEachIndexed { idx, n ->
                    if (idx != fromIndex) {
                        val sel = idx in targets
                        ConsoleButton(n, { if (sel) targets.remove(idx) else targets.add(idx) }, tone = if (sel) ConsoleButtonTone.GREEN else ConsoleButtonTone.SILVER, modifier = Modifier.width(64.dp))
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ConsoleButton("Copy", { onCopy(isOutput, fromIndex, targets.toSet()) }, tone = ConsoleButtonTone.TEAL, enabled = targets.isNotEmpty(), modifier = Modifier.weight(1f))
                ConsoleButton("Exit", onDismiss, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun LockDialog(
    isLocked: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    ClassicWindowDialog(title = if (isLocked) "Unlock Panel" else "Lock Panel", onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = if (isLocked) "Enter PIN to unlock DSP controls:" else "Set optional 4-digit PIN (or leave empty) to prevent accidental edits:",
                color = TextDark,
                fontSize = 12.sp
            )
            OutlinedTextField(
                value = pin,
                onValueChange = { pin = it.filter(Char::isDigit).take(6) },
                label = { Text("PIN") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ConsoleButton(if (isLocked) "Unlock" else "Lock", { onConfirm(pin) }, tone = if (isLocked) ConsoleButtonTone.GREEN else ConsoleButtonTone.RED, modifier = Modifier.weight(1f))
                ConsoleButton("Exit", onDismiss, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun FilePresetDialog(
    onOpenPresets: () -> Unit,
    onResetDefault: () -> Unit,
    onExportJson: () -> String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var exported by remember { mutableStateOf(false) }
    ClassicWindowDialog(title = "File", onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ConsoleButton("Store / Recall Preset (U01–U30)", onOpenPresets, tone = ConsoleButtonTone.TEAL, modifier = Modifier.fillMaxWidth())
            ConsoleButton(
                text = if (exported) "JSON Copied to Clipboard" else "Copy Current Preset JSON",
                onClick = {
                    val json = onExportJson()
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("WisdomDSP Preset", json))
                    exported = true
                },
                tone = if (exported) ConsoleButtonTone.GREEN else ConsoleButtonTone.SILVER,
                modifier = Modifier.fillMaxWidth()
            )
            ConsoleButton("Restore Factory Default (F00)", onResetDefault, tone = ConsoleButtonTone.AMBER, modifier = Modifier.fillMaxWidth())
            ConsoleButton("Exit", onDismiss, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun ProtocolHelpDialog(
    state: DspUiState,
    onSendTestQuery: () -> Unit,
    onOpenCapture: () -> Unit,
    onClearLogs: () -> Unit,
    onDismiss: () -> Unit
) {
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    ClassicWindowDialog(title = "RS232 Protocol & Live TX/RX Monitor", onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFEAF2F8), RoundedCornerShape(4.dp))
                    .border(1.dp, DeckBorder, RoundedCornerShape(4.dp))
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text("Frame: 7B 7D [ID] [CMD] [D1] [D2] [D3] 7D 7B", fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TextDark)
                Text("Serial: 115200 8N1 • Step ≥20ms • Default ID: 1", fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, color = Color(0xFF42586E))
                Text("Live CMD: 0x41 Gain± | 0x42 Mute | 0x43 Load Preset | 0x44 InVol | 0x45 OutVol | 0x48–4A Query", fontFamily = FontFamily.Monospace, fontSize = 9.sp, color = Color(0xFF144B6E))
                Text("Note: Gate/Comp/Delay/Matrix/PEQ/XOVER are local editor & preset params (not in the 0x41–0x4A spec).", fontSize = 9.sp, color = Color(0xFF8C3B00))
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ConsoleButton("Test Query (0x4A)", onSendTestQuery, tone = ConsoleButtonTone.TEAL, modifier = Modifier.weight(1f))
                ConsoleButton(
                    text = if (state.isCapturing) "REC (${state.captureLogs.size})" else "Capture Log",
                    onClick = onOpenCapture,
                    tone = if (state.isCapturing) ConsoleButtonTone.RED else ConsoleButtonTone.AMBER,
                    modifier = Modifier.weight(0.95f)
                )
                ConsoleButton("Clear", onClearLogs, modifier = Modifier.weight(0.55f))
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .background(GraphBackground, RoundedCornerShape(4.dp))
                    .border(1.dp, Color(0xFF3E6580), RoundedCornerShape(4.dp))
                    .padding(6.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (state.protocolLogs.isEmpty()) {
                    Text("No packets logged yet. Connect via TCP/IP, USB RS232, or Demo mode.", color = Color(0xFF8AA8BF), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                } else {
                    state.protocolLogs.forEach { entry ->
                        val (tag, tagColor) = when (entry.kind) {
                            LogEntryKind.TX -> "TX" to Color(0xFF55FF70)
                            LogEntryKind.RX -> "RX" to Color(0xFF54DAFF)
                            LogEntryKind.RAW_RX -> "RAW" to Color(0xFFFFD84D)
                            LogEntryKind.MARKER -> "MARK" to Color(0xFFFF80E5)
                        }
                        Text(
                            text = "${timeFmt.format(Date(entry.timestampMs))} [$tag] ${entry.hex}  ${entry.description}",
                            color = tagColor,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
            ConsoleButton("Exit", onDismiss, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun CaptureLogDialog(
    state: DspUiState,
    onToggleCapture: () -> Unit,
    onAddMarker: (String) -> Unit,
    onSendRawHex: (String) -> String?,
    onSendTestQuery: () -> Unit,
    onClearCapture: () -> Unit,
    onExportText: () -> String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()) }
    var markerInput by remember { mutableStateOf("") }
    var rawHexInput by remember {
        mutableStateOf("7B 7D %02X 4A 00 00 00 7D 7B".format(state.deviceId))
    }
    var hexError by remember { mutableStateOf<String?>(null) }
    var copied by remember { mutableStateOf(false) }

    val idHex = "%02X".format(state.deviceId)
    val quickProbes = listOf(
        "Qry Preset" to "7B 7D $idHex 4A 00 00 00 7D 7B",
        "Qry Gain" to "7B 7D $idHex 48 00 00 00 7D 7B",
        "Qry Mute" to "7B 7D $idHex 49 00 00 00 7D 7B",
        "Out1 Mute" to "7B 7D $idHex 42 01 00 01 7D 7B",
        "Out1 UnMute" to "7B 7D $idHex 42 01 00 00 7D 7B",
        "InA 0dB" to "7B 7D $idHex 44 00 01 18 7D 7B"
    )

    ClassicWindowDialog(
        title = if (state.isCapturing) "● REC — Capture & Send Raw Hex" else "Capture & Send Raw Hex",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Top Start/Stop + Query + Clear controls
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ConsoleButton(
                    text = if (state.isCapturing) "Stop Capture" else "Start Capture",
                    onClick = onToggleCapture,
                    tone = if (state.isCapturing) ConsoleButtonTone.RED else ConsoleButtonTone.GREEN,
                    testTag = "capture_toggle_btn",
                    modifier = Modifier.weight(1.2f)
                )
                ConsoleButton(
                    text = "Query 0x4A",
                    onClick = onSendTestQuery,
                    tone = ConsoleButtonTone.TEAL,
                    modifier = Modifier.weight(0.9f)
                )
                ConsoleButton(
                    text = "Clear",
                    onClick = onClearCapture,
                    modifier = Modifier.weight(0.6f)
                )
            }

            // Status / Connection summary
            Text(
                text = "${if (state.isCapturing) "● RECORDING" else "STOPPED"} • ${state.connectionStatus.name} (${state.baudRate} 8N1, ID:${state.deviceId}) • ${state.captureLogs.size} lines",
                fontSize = 9.5.sp,
                color = if (state.isCapturing) Color(0xFFB31B1B) else Color(0xFF42586E),
                fontWeight = if (state.isCapturing) FontWeight.Bold else FontWeight.SemiBold
            )

            // Send Raw Hex Section
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = rawHexInput,
                    onValueChange = {
                        rawHexInput = it.uppercase()
                        hexError = null
                    },
                    label = { Text("Send Raw Hex (mis: 7B 7D 01 4A 00 00 00 7D 7B)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                ConsoleButton(
                    text = "Send",
                    onClick = {
                        hexError = onSendRawHex(rawHexInput)
                    },
                    tone = ConsoleButtonTone.TEAL,
                    testTag = "send_raw_hex_btn",
                    modifier = Modifier.width(66.dp)
                )
            }
            if (hexError != null) {
                Text(
                    text = hexError!!,
                    color = Color(0xFFB32020),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Quick 1-tap hex probe buttons
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                quickProbes.forEach { (label, hex) ->
                    ConsoleButton(
                        text = label,
                        onClick = {
                            rawHexInput = hex
                            hexError = onSendRawHex(hex)
                        },
                        tone = ConsoleButtonTone.SILVER,
                        visualHeight = 22.dp,
                        fontSizeSp = 9.5f,
                        modifier = Modifier.width(84.dp)
                    )
                }
            }

            // Marker note input + quick chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = markerInput,
                    onValueChange = { markerInput = it.take(40) },
                    label = { Text("Event marker (mis: Out1 PEQ1)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                ConsoleButton(
                    text = "Mark",
                    onClick = {
                        if (markerInput.isNotBlank()) {
                            onAddMarker(markerInput)
                            markerInput = ""
                        }
                    },
                    tone = ConsoleButtonTone.AMBER,
                    modifier = Modifier.width(66.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("Gain", "Mute", "PEQ", "XOVER", "Gate", "Comp", "Delay", "Matrix", "Phase", "Tone", "Store").forEach { tag ->
                    ConsoleButton(
                        text = "+$tag",
                        onClick = { onAddMarker(tag) },
                        visualHeight = 22.dp,
                        fontSizeSp = 9.5f,
                        modifier = Modifier.width(64.dp)
                    )
                }
            }

            // Captured Hex Log Viewer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(155.dp)
                    .background(GraphBackground, RoundedCornerShape(4.dp))
                    .border(1.dp, if (state.isCapturing) Color(0xFFD64545) else Color(0xFF3E6580), RoundedCornerShape(4.dp))
                    .padding(6.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (state.captureLogs.isEmpty()) {
                    Text(
                        text = "Connect USB RS232 / TCP-IP, tap 'Start Capture', then press 'Send' or a probe button above. All raw RX bytes & TX packets appear here.",
                        color = Color(0xFF8AA8BF),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                } else {
                    state.captureLogs.forEach { entry ->
                        val (label, color) = when (entry.kind) {
                            LogEntryKind.TX -> "TX  " to Color(0xFF55FF70)
                            LogEntryKind.RX -> "RX  " to Color(0xFF54DAFF)
                            LogEntryKind.RAW_RX -> "RAW " to Color(0xFFFFD84D)
                            LogEntryKind.MARKER -> "MARK" to Color(0xFFFF80E5)
                        }
                        val lineText = if (entry.kind == LogEntryKind.MARKER) {
                            "${timeFmt.format(Date(entry.timestampMs))} [$label] ${entry.description}"
                        } else {
                            "${timeFmt.format(Date(entry.timestampMs))} [$label] ${entry.hex}  ${entry.description}"
                        }
                        Text(
                            text = lineText,
                            color = color,
                            fontSize = 8.8.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            // Export buttons (Copy & Share)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ConsoleButton(
                    text = if (copied) "Copied!" else "Copy Log",
                    onClick = {
                        val txt = onExportText()
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("WisdomDSP Capture Log", txt))
                        copied = true
                    },
                    tone = if (copied) ConsoleButtonTone.GREEN else ConsoleButtonTone.SILVER,
                    testTag = "capture_copy_btn",
                    modifier = Modifier.weight(1f)
                )
                ConsoleButton(
                    text = "Share / Save .txt",
                    onClick = {
                        val txt = onExportText()
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Wisdom DSP Packet Capture Log")
                            putExtra(Intent.EXTRA_TEXT, txt)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Export Capture Log"))
                    },
                    tone = ConsoleButtonTone.TEAL,
                    testTag = "capture_share_btn",
                    modifier = Modifier.weight(1.2f)
                )
                ConsoleButton("Exit", onDismiss, modifier = Modifier.weight(0.7f))
            }
        }
    }
}

@Composable
fun AboutDialog(
    state: DspUiState,
    onDismiss: () -> Unit
) {
    ClassicWindowDialog(title = "About", onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("WISDOM DX-2060 DSP Processor Editor", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextDark, textAlign = TextAlign.Center)
            Text("Android Edition v1.03 • 2-In / 6-Out (Out1–Out6)", fontSize = 11.sp, color = Color(0xFF3B556E), textAlign = TextAlign.Center)
            Text("Compatible with Wisdom DX-2060 / DX-2069 RS232 Extend Remote Control Protocol (115200 8N1, ID 1–254) via USB-OTG Serial or LAN/TCP-IP Bridge.", fontSize = 10.sp, color = TextDark, textAlign = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            Text("Status: ${state.connectionStatus.name}  •  ID: ${state.deviceId}", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = DeckHeaderBlue)
            ConsoleButton("OK", onDismiss, tone = ConsoleButtonTone.TEAL, modifier = Modifier.fillMaxWidth())
        }
    }
}
