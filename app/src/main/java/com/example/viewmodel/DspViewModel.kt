package com.example.viewmodel

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PresetStorage
import com.example.data.SavedSettings
import com.example.model.ActiveDialog
import com.example.model.AppLanguage
import com.example.model.CompSettings
import com.example.model.ConnectionMode
import com.example.model.ConnectionStatus
import com.example.model.DelayUnit
import com.example.model.DspTab
import com.example.model.DspUiState
import com.example.model.FilterSettings
import com.example.model.FilterSlope
import com.example.model.GAIN_MAX_DB
import com.example.model.GAIN_MIN_DB
import com.example.model.GateSettings
import com.example.model.LinkConfig
import com.example.model.LogEntryKind
import com.example.model.MAX_DELAY_MS
import com.example.model.PeqBand
import com.example.model.PeqType
import com.example.model.ProtocolLogEntry
import com.example.model.TestToneType
import com.example.model.defaultInputs
import com.example.model.defaultOutputs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.protocol.ACTION_USB_PERMISSION
import com.example.protocol.DspTransport
import com.example.protocol.TcpDspTransport
import com.example.protocol.UsbSerialDspTransport
import com.example.protocol.WisdomProtocol
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

class DspViewModel(application: Application) : AndroidViewModel(application) {
    private val storage = PresetStorage(application)
    private val usbTransport = UsbSerialDspTransport(application)
    private var activeTransport: DspTransport? = null
    private var readerJob: Job? = null
    private var meterJob: Job? = null
    private var pendingUsbDevice: UsbDevice? = null

    private val txQueue = Channel<ByteArray>(capacity = Channel.UNLIMITED)

    private val _uiState = MutableStateFlow(buildInitialState())
    val uiState: StateFlow<DspUiState> = _uiState.asStateFlow()

    private val usbPermissionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_USB_PERMISSION) {
                val device: UsbDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                }
                val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                if (granted && (device != null || pendingUsbDevice != null)) {
                    connectUsbDevice(device ?: pendingUsbDevice!!)
                } else {
                    _uiState.update {
                        it.copy(
                            connectionStatus = ConnectionStatus.OFFLINE,
                            statusMessage = "USB permission denied."
                        )
                    }
                }
            }
        }
    }

    init {
        val filter = IntentFilter(ACTION_USB_PERMISSION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            application.registerReceiver(usbPermissionReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            application.registerReceiver(usbPermissionReceiver, filter)
        }

        // Start >=25ms paced TX worker matching Wisdom RS232 spec (>=20ms step)
        viewModelScope.launch {
            for (packet in txQueue) {
                val transport = activeTransport
                val desc = WisdomProtocol.describePacket(packet)
                val hex = WisdomProtocol.toHexString(packet)
                if (transport != null && transport.isConnected) {
                    val ok = transport.send(packet)
                    appendLog(isTx = true, hex = hex, description = if (ok) desc else "$desc [SEND FAILED]")
                } else if (_uiState.value.connectionStatus == ConnectionStatus.DEMO) {
                    appendLog(isTx = true, hex = hex, description = "$desc (Demo)")
                }
                delay(WisdomProtocol.MIN_STEP_DELAY_MS)
            }
        }

        refreshUsbDevices()
        // Match desktop startup: show Connect dialog on initial launch
        _uiState.update { it.copy(activeDialog = ActiveDialog.CONNECT) }
    }

    private fun buildInitialState(): DspUiState {
        val saved = storage.loadSettings()
        val inputs = defaultInputs().mapIndexed { idx, ch ->
            ch.copy(name = saved.inputNames.getOrElse(idx) { ch.defaultLabel })
        }
        val outputs = defaultOutputs().mapIndexed { idx, ch ->
            ch.copy(name = saved.outputNames.getOrElse(idx) { ch.defaultLabel })
        }
        return DspUiState(
            deviceId = saved.deviceId,
            ipAddress = saved.ipAddress,
            tcpPort = saved.tcpPort,
            baudRate = saved.baudRate,
            connectionMode = saved.connectionMode,
            language = saved.language,
            inputs = inputs,
            outputs = outputs,
            savedUserPresets = storage.listUserPresets()
        )
    }

    private fun persistSettings() {
        val s = _uiState.value
        storage.saveSettings(
            SavedSettings(
                ipAddress = s.ipAddress,
                tcpPort = s.tcpPort,
                baudRate = s.baudRate,
                deviceId = s.deviceId,
                connectionMode = s.connectionMode,
                language = s.language,
                inputNames = s.inputs.map { it.name },
                outputNames = s.outputs.map { it.name }
            )
        )
    }

    fun selectTab(tab: DspTab) {
        _uiState.update {
            val maxBand = if (tab.isInputEq) 7 else 8
            it.copy(
                activeTab = tab,
                selectedPeqBandIndex = it.selectedPeqBandIndex.coerceIn(0, maxBand)
            )
        }
    }

    fun openDialog(dialog: ActiveDialog) {
        if (dialog == ActiveDialog.CONNECT) {
            refreshUsbDevices()
        }
        _uiState.update { it.copy(activeDialog = dialog) }
    }

    fun dismissDialog() {
        _uiState.update { it.copy(activeDialog = ActiveDialog.NONE) }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun refreshUsbDevices() {
        val devices = usbTransport.listCompatibleDevices()
        _uiState.update { state ->
            state.copy(availableUsbDevices = devices.map { usbTransport.formatDeviceLabel(it) })
        }
    }

    fun setConnectionMode(mode: ConnectionMode) {
        _uiState.update { it.copy(connectionMode = mode) }
        persistSettings()
    }

    fun updateConnectionSettings(deviceId: Int, ipAddress: String, tcpPort: Int, baudRate: Int, mode: ConnectionMode) {
        _uiState.update {
            it.copy(
                deviceId = deviceId.coerceIn(1, 254),
                ipAddress = ipAddress.trim().ifEmpty { "192.168.1.101" },
                tcpPort = tcpPort.coerceIn(1, 65535),
                baudRate = baudRate,
                connectionMode = mode
            )
        }
        persistSettings()
        showToast("Settings saved (ID:$deviceId • $baudRate baud)")
    }

    fun startScanAndConnect() {
        val state = _uiState.value
        disconnectHardware(keepStatusMessage = true)
        if (state.connectionMode == ConnectionMode.USB_SERIAL) {
            scanAndConnectUsb()
        } else {
            scanAndConnectTcp(state.ipAddress, state.tcpPort)
        }
    }

    private fun scanAndConnectUsb() {
        val devices = usbTransport.listCompatibleDevices()
        _uiState.update {
            it.copy(
                connectionStatus = ConnectionStatus.SCANNING,
                scanProgress = 0.45f,
                availableUsbDevices = devices.map { d -> usbTransport.formatDeviceLabel(d) },
                statusMessage = if (devices.isEmpty()) "No USB RS232 device found." else "Requesting USB access..."
            )
        }
        if (devices.isEmpty()) {
            viewModelScope.launch {
                delay(400)
                _uiState.update {
                    it.copy(
                        connectionStatus = ConnectionStatus.OFFLINE,
                        scanProgress = 1f,
                        statusMessage = "No Device found. Connect USB-OTG RS232 cable (CH340/CP210x/FTDI)."
                    )
                }
            }
            return
        }
        val target = devices.first()
        pendingUsbDevice = target
        if (usbTransport.hasPermission(target)) {
            connectUsbDevice(target)
        } else {
            usbTransport.requestPermission(target)
        }
    }

    private fun connectUsbDevice(device: UsbDevice) {
        val baud = _uiState.value.baudRate
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    connectionStatus = ConnectionStatus.SCANNING,
                    scanProgress = 0.7f,
                    statusMessage = "Opening ${usbTransport.formatDeviceLabel(device)} @ $baud 8N1..."
                )
            }
            val res = usbTransport.connect(device, baud)
            if (res.isSuccess) {
                activeTransport = usbTransport
                startReader(usbTransport)
                _uiState.update {
                    it.copy(
                        connectionStatus = ConnectionStatus.ONLINE,
                        scanProgress = 1f,
                        connectedLabel = usbTransport.endpointLabel,
                        statusMessage = "Connected: ${usbTransport.endpointLabel} @ $baud",
                        activeDialog = ActiveDialog.NONE
                    )
                }
                startMeterLoop(simulated = false)
                pollHardwareState()
                showToast("USB RS232 Connected ($baud 8N1)")
            } else {
                _uiState.update {
                    it.copy(
                        connectionStatus = ConnectionStatus.OFFLINE,
                        scanProgress = 1f,
                        statusMessage = res.exceptionOrNull()?.message ?: "USB connect failed."
                    )
                }
            }
        }
    }

    private fun scanAndConnectTcp(host: String, preferredPort: Int) {
        viewModelScope.launch {
            val portsToTry = listOf(preferredPort, 5000, 4001, 8899, 8080, 23).distinct()
            _uiState.update {
                it.copy(
                    connectionStatus = ConnectionStatus.SCANNING,
                    scanProgress = 0.1f,
                    statusMessage = "Scanning $host ..."
                )
            }
            for ((idx, port) in portsToTry.withIndex()) {
                _uiState.update {
                    it.copy(
                        scanProgress = (idx + 1).toFloat() / (portsToTry.size + 1),
                        statusMessage = "Trying $host:$port ..."
                    )
                }
                val transport = TcpDspTransport(host, port, connectTimeoutMs = 1200)
                val result = transport.connect()
                if (result.isSuccess) {
                    activeTransport = transport
                    startReader(transport)
                    _uiState.update {
                        it.copy(
                            tcpPort = port,
                            connectionStatus = ConnectionStatus.ONLINE,
                            scanProgress = 1f,
                            connectedLabel = "$host:$port",
                            statusMessage = "Connected to $host:$port",
                            activeDialog = ActiveDialog.NONE
                        )
                    }
                    persistSettings()
                    startMeterLoop(simulated = false)
                    pollHardwareState()
                    showToast("Connected to $host:$port")
                    return@launch
                }
            }
            _uiState.update {
                it.copy(
                    connectionStatus = ConnectionStatus.OFFLINE,
                    scanProgress = 1f,
                    statusMessage = "No Device found."
                )
            }
        }
    }

    fun enterDemoMode() {
        disconnectHardware(keepStatusMessage = true)
        _uiState.update {
            it.copy(
                connectionStatus = ConnectionStatus.DEMO,
                scanProgress = 1f,
                connectedLabel = "Demo",
                statusMessage = "Demo mode active.",
                activeDialog = ActiveDialog.NONE
            )
        }
        startMeterLoop(simulated = true)
        showToast("Demo Mode Active")
    }

    fun disconnectHardware(keepStatusMessage: Boolean = false) {
        readerJob?.cancel()
        readerJob = null
        meterJob?.cancel()
        meterJob = null
        activeTransport?.disconnect()
        activeTransport = null
        if (!keepStatusMessage) {
            _uiState.update {
                it.copy(
                    connectionStatus = ConnectionStatus.OFFLINE,
                    connectedLabel = "",
                    statusMessage = "No Device found.",
                    inputMeters = listOf(-60f, -60f),
                    outputMeters = List(6) { -60f }
                )
            }
        }
    }

    private fun startReader(transport: DspTransport) {
        readerJob?.cancel()
        readerJob = viewModelScope.launch {
            launch {
                transport.rawIncomingChunks.collect { chunk ->
                    val hex = WisdomProtocol.toHexString(chunk)
                    appendLog(
                        isTx = false,
                        hex = hex,
                        description = "RAW ${chunk.size}B",
                        kind = LogEntryKind.RAW_RX
                    )
                }
            }
            launch {
                transport.incomingFrames.collect { frame ->
                    handleIncomingFrame(frame)
                }
            }
            when (transport) {
                is TcpDspTransport -> transport.readLoop()
                is UsbSerialDspTransport -> transport.readLoop()
            }
            if (activeTransport === transport) {
                _uiState.update {
                    it.copy(
                        connectionStatus = ConnectionStatus.OFFLINE,
                        connectedLabel = "",
                        statusMessage = "Device disconnected."
                    )
                }
                activeTransport = null
            }
        }
    }

    private fun handleIncomingFrame(frame: ByteArray) {
        val hex = WisdomProtocol.toHexString(frame)
        val desc = WisdomProtocol.describePacket(frame)
        appendLog(isTx = false, hex = hex, description = desc)

        when (val decoded = WisdomProtocol.decodeFrame(frame)) {
            is WisdomProtocol.DecodedResponse.GainValue -> {
                if (!decoded.isOutput && decoded.channel in 0..1) {
                    _uiState.update { s ->
                        s.copy(inputs = s.inputs.mapIndexed { idx, ch ->
                            if (idx == decoded.channel) ch.copy(gainDb = decoded.db) else ch
                        })
                    }
                } else if (decoded.isOutput && decoded.channel in 0..5) {
                    _uiState.update { s ->
                        s.copy(outputs = s.outputs.mapIndexed { idx, ch ->
                            if (idx == decoded.channel) ch.copy(gainDb = decoded.db) else ch
                        })
                    }
                }
            }
            is WisdomProtocol.DecodedResponse.MuteValue -> {
                if (!decoded.isOutput && decoded.channel in 0..1) {
                    _uiState.update { s ->
                        s.copy(inputs = s.inputs.mapIndexed { idx, ch ->
                            if (idx == decoded.channel) ch.copy(muted = decoded.muted) else ch
                        })
                    }
                } else if (decoded.isOutput && decoded.channel in 0..5) {
                    _uiState.update { s ->
                        s.copy(outputs = s.outputs.mapIndexed { idx, ch ->
                            if (idx == decoded.channel) ch.copy(muted = decoded.muted) else ch
                        })
                    }
                }
            }
            is WisdomProtocol.DecodedResponse.PresetValue -> {
                val code = if (decoded.presetCode == 0) "F00" else "U%02d".format(decoded.presetCode)
                val name = if (decoded.presetCode == 0) "Default Preset" else "User %02d".format(decoded.presetCode)
                _uiState.update {
                    it.copy(
                        currentPresetCode = code,
                        currentPresetName = name,
                        currentPresetIsFactory = decoded.presetCode == 0,
                        currentPresetSlot = decoded.presetCode
                    )
                }
            }
            is WisdomProtocol.DecodedResponse.Unknown -> Unit
        }
    }

    fun pollHardwareState() {
        val id = _uiState.value.deviceId
        txQueue.trySend(WisdomProtocol.getNowPresetPacket(id))
        for (ch in 0..1) {
            txQueue.trySend(WisdomProtocol.getGainPacket(id, isOutput = false, channel = ch))
            txQueue.trySend(WisdomProtocol.getMutePacket(id, isOutput = false, channel = ch))
        }
        for (ch in 0..5) {
            txQueue.trySend(WisdomProtocol.getGainPacket(id, isOutput = true, channel = ch))
            txQueue.trySend(WisdomProtocol.getMutePacket(id, isOutput = true, channel = ch))
        }
    }

    private fun startMeterLoop(simulated: Boolean) {
        meterJob?.cancel()
        meterJob = viewModelScope.launch {
            var tick = 0f
            while (true) {
                delay(90)
                tick += 0.18f
                val s = _uiState.value
                if (simulated) {
                    val inLevels = s.inputs.mapIndexed { idx, ch ->
                        if (ch.muted) -60f
                        else {
                            val wave = sin(tick * (1.2f + idx * 0.45f)) * 5.5f + Random.nextFloat() * 4f
                            (-18f + wave + ch.gainDb).coerceIn(-60f, 15f)
                        }
                    }
                    val outLevels = s.outputs.mapIndexed { idx, ch ->
                        if (ch.muted || (!ch.routeFromInA && !ch.routeFromInB)) -60f
                        else {
                            val src = buildList {
                                if (ch.routeFromInA) add(inLevels[0])
                                if (ch.routeFromInB) add(inLevels[1])
                            }.maxOrNull() ?: -60f
                            val wave = sin(tick * (0.9f + idx * 0.3f)) * 2.5f
                            (src + ch.gainDb * 0.7f + wave).coerceIn(-60f, 15f)
                        }
                    }
                    _uiState.update { it.copy(inputMeters = inLevels, outputMeters = outLevels) }
                } else {
                    // Decay meters quietly when hardware doesn't stream metering packets
                    val inDecay = s.inputMeters.map { (it - 2f).coerceAtLeast(-60f) }
                    val outDecay = s.outputMeters.map { (it - 2f).coerceAtLeast(-60f) }
                    _uiState.update { it.copy(inputMeters = inDecay, outputMeters = outDecay) }
                }
            }
        }
    }

    private fun appendLog(
        isTx: Boolean,
        hex: String,
        description: String,
        kind: LogEntryKind = if (isTx) LogEntryKind.TX else LogEntryKind.RX
    ) {
        val entry = ProtocolLogEntry(System.currentTimeMillis(), isTx, hex, description, kind)
        _uiState.update { s ->
            val updatedLive = if (kind == LogEntryKind.RAW_RX && !s.isCapturing) {
                s.protocolLogs
            } else {
                (listOf(entry) + s.protocolLogs).take(80)
            }
            val updatedCapture = if (s.isCapturing) {
                (s.captureLogs + entry).takeLast(2000)
            } else {
                s.captureLogs
            }
            s.copy(protocolLogs = updatedLive, captureLogs = updatedCapture)
        }
    }

    fun clearProtocolLogs() {
        _uiState.update { it.copy(protocolLogs = emptyList()) }
    }

    fun toggleCapture() {
        _uiState.update { s ->
            val nextCapturing = !s.isCapturing
            val now = System.currentTimeMillis()
            val markerText = if (nextCapturing) {
                "=== CAPTURE START (${s.connectionMode.label}, ${s.connectedLabel.ifBlank { s.connectionStatus.name }}, ID:${s.deviceId}) ==="
            } else {
                "=== CAPTURE STOP ==="
            }
            val markerEntry = ProtocolLogEntry(now, isTx = false, hex = "--", description = markerText, kind = LogEntryKind.MARKER)
            s.copy(
                isCapturing = nextCapturing,
                captureLogs = (s.captureLogs + markerEntry).takeLast(2000),
                toastMessage = if (nextCapturing) "Packet Capture STARTED" else "Packet Capture STOPPED (${s.captureLogs.size + 1} lines)"
            )
        }
    }

    fun addCaptureMarker(note: String) {
        val clean = note.trim()
        if (clean.isEmpty()) return
        val entry = ProtocolLogEntry(
            timestampMs = System.currentTimeMillis(),
            isTx = false,
            hex = "--",
            description = clean,
            kind = LogEntryKind.MARKER
        )
        _uiState.update { s ->
            s.copy(
                captureLogs = (s.captureLogs + entry).takeLast(2000),
                toastMessage = "Marker added: $clean"
            )
        }
    }

    fun clearCaptureLogs() {
        _uiState.update { it.copy(captureLogs = emptyList(), toastMessage = "Capture log cleared") }
    }

    /**
     * Sends arbitrary raw hex bytes directly over the active USB RS232 or TCP/IP connection
     * (or logs them in Demo mode) for hardware probing & protocol testing.
     */
    fun sendRawHex(rawInput: String): String? {
        val bytes = WisdomProtocol.parseHexString(rawInput)
            ?: return "Invalid hex (example: 7B 7D 01 4A 00 00 00 7D 7B)"
        val hexStr = WisdomProtocol.toHexString(bytes)
        val desc = WisdomProtocol.describePacket(bytes)
        val transport = activeTransport
        if (transport != null && transport.isConnected) {
            txQueue.trySend(bytes)
            showToast("Sent ${bytes.size} bytes")
        } else if (_uiState.value.connectionStatus == ConnectionStatus.DEMO) {
            txQueue.trySend(bytes)
            showToast("Demo TX (${bytes.size}B)")
        } else {
            appendLog(
                isTx = true,
                hex = hexStr,
                description = "$desc [NOT CONNECTED]",
                kind = LogEntryKind.TX
            )
            return "Offline: connect USB RS232, TCP/IP, or Demo first"
        }
        return null
    }

    fun buildCaptureExportText(): String {
        val s = _uiState.value
        val fmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
        return buildString {
            appendLine("WISDOM DX-2060/2069 Packet Capture Log")
            appendLine("Mode: ${s.connectionMode.label} | Endpoint: ${s.connectedLabel.ifBlank { s.ipAddress + ":" + s.tcpPort }} | ID: ${s.deviceId}")
            appendLine("Entries: ${s.captureLogs.size}")
            appendLine("--------------------------------------------------")
            s.captureLogs.forEach { e ->
                val ts = fmt.format(Date(e.timestampMs))
                when (e.kind) {
                    LogEntryKind.MARKER -> appendLine("$ts [MARK] ${e.description}")
                    LogEntryKind.RAW_RX -> appendLine("$ts [RAW ] ${e.hex}  (${e.description})")
                    LogEntryKind.TX -> appendLine("$ts [TX  ] ${e.hex}  ${e.description}")
                    LogEntryKind.RX -> appendLine("$ts [RX  ] ${e.hex}  ${e.description}")
                }
            }
        }
    }

    private fun checkLocked(): Boolean {
        if (_uiState.value.isLocked) {
            showToast(if (_uiState.value.language == AppLanguage.INDONESIAN) "Kontrol terkunci (Lock aktif)" else "Controls are locked")
            return true
        }
        return false
    }

    // ---- GAIN, MUTE, PHASE ----

    fun setInputGain(index: Int, db: Float) {
        if (checkLocked()) return
        val clamped = db.coerceIn(GAIN_MIN_DB, GAIN_MAX_DB)
        val targets = _uiState.value.linkConfig.linkedInputs(index)
        val id = _uiState.value.deviceId
        _uiState.update { s ->
            s.copy(inputs = s.inputs.mapIndexed { idx, ch ->
                if (idx in targets) ch.copy(gainDb = clamped) else ch
            })
        }
        targets.forEach { ch -> txQueue.trySend(WisdomProtocol.inputVolumePacket(id, ch, clamped)) }
    }

    fun setOutputGain(index: Int, db: Float) {
        if (checkLocked()) return
        val clamped = db.coerceIn(GAIN_MIN_DB, GAIN_MAX_DB)
        val targets = _uiState.value.linkConfig.linkedOutputs(index)
        val id = _uiState.value.deviceId
        _uiState.update { s ->
            s.copy(outputs = s.outputs.mapIndexed { idx, ch ->
                if (idx in targets) ch.copy(gainDb = clamped) else ch
            })
        }
        targets.forEach { ch -> txQueue.trySend(WisdomProtocol.outputVolumePacket(id, ch, clamped)) }
    }

    fun stepGain(isOutput: Boolean, index: Int, isUp: Boolean) {
        if (checkLocked()) return
        val id = _uiState.value.deviceId
        if (!isOutput) {
            val cur = _uiState.value.inputs[index].gainDb
            setInputGain(index, cur + if (isUp) 0.5f else -0.5f)
        } else {
            val cur = _uiState.value.outputs[index].gainDb
            setOutputGain(index, cur + if (isUp) 0.5f else -0.5f)
        }
        txQueue.trySend(WisdomProtocol.gainStepPacket(id, isOutput, index, isUp))
    }

    fun toggleInputMute(index: Int) {
        if (checkLocked()) return
        val targets = _uiState.value.linkConfig.linkedInputs(index)
        val newMuted = !_uiState.value.inputs[index].muted
        val id = _uiState.value.deviceId
        _uiState.update { s ->
            s.copy(inputs = s.inputs.mapIndexed { idx, ch ->
                if (idx in targets) ch.copy(muted = newMuted) else ch
            })
        }
        targets.forEach { ch -> txQueue.trySend(WisdomProtocol.mutePacket(id, false, ch, newMuted)) }
    }

    fun toggleOutputMute(index: Int) {
        if (checkLocked()) return
        val targets = _uiState.value.linkConfig.linkedOutputs(index)
        val newMuted = !_uiState.value.outputs[index].muted
        val id = _uiState.value.deviceId
        _uiState.update { s ->
            s.copy(outputs = s.outputs.mapIndexed { idx, ch ->
                if (idx in targets) ch.copy(muted = newMuted) else ch
            })
        }
        targets.forEach { ch -> txQueue.trySend(WisdomProtocol.mutePacket(id, true, ch, newMuted)) }
    }

    fun toggleInputPhase(index: Int) {
        if (checkLocked()) return
        val targets = _uiState.value.linkConfig.linkedInputs(index)
        val newInv = !_uiState.value.inputs[index].inverted
        _uiState.update { s ->
            s.copy(inputs = s.inputs.mapIndexed { idx, ch ->
                if (idx in targets) ch.copy(inverted = newInv) else ch
            })
        }
    }

    fun toggleOutputPhase(index: Int) {
        if (checkLocked()) return
        val targets = _uiState.value.linkConfig.linkedOutputs(index)
        val newInv = !_uiState.value.outputs[index].inverted
        _uiState.update { s ->
            s.copy(outputs = s.outputs.mapIndexed { idx, ch ->
                if (idx in targets) ch.copy(inverted = newInv) else ch
            })
        }
    }

    fun toggleShowInputCurve(index: Int) {
        _uiState.update { s ->
            s.copy(showInputCurves = s.showInputCurves.mapIndexed { i, v -> if (i == index) !v else v })
        }
    }

    fun toggleShowOutputCurve(index: Int) {
        _uiState.update { s ->
            s.copy(showOutputCurves = s.showOutputCurves.mapIndexed { i, v -> if (i == index) !v else v })
        }
    }

    // ---- GATE ----

    fun selectGateInput(index: Int) {
        _uiState.update { it.copy(selectedGateInput = index.coerceIn(0, 1)) }
    }

    fun updateGate(index: Int, transform: (GateSettings) -> GateSettings) {
        if (checkLocked()) return
        val targets = _uiState.value.linkConfig.linkedInputs(index)
        _uiState.update { s ->
            s.copy(
                selectedGateInput = index,
                inputs = s.inputs.mapIndexed { idx, ch ->
                    if (idx in targets) ch.copy(gate = transform(ch.gate)) else ch
                }
            )
        }
    }

    // ---- COMP ----

    fun selectCompOutput(index: Int) {
        _uiState.update { it.copy(selectedCompOutput = index.coerceIn(0, 5)) }
    }

    fun updateComp(index: Int, transform: (CompSettings) -> CompSettings) {
        if (checkLocked()) return
        val targets = _uiState.value.linkConfig.linkedOutputs(index)
        _uiState.update { s ->
            s.copy(
                selectedCompOutput = index,
                outputs = s.outputs.mapIndexed { idx, ch ->
                    if (idx in targets) ch.copy(comp = transform(ch.comp)) else ch
                }
            )
        }
    }

    // ---- DELAY ----

    fun setDelayUnit(unit: DelayUnit) {
        _uiState.update { it.copy(delayUnit = unit) }
    }

    fun setInputDelay(index: Int, ms: Float) {
        if (checkLocked()) return
        val clamped = ms.coerceIn(0f, MAX_DELAY_MS)
        val targets = _uiState.value.linkConfig.linkedInputs(index)
        _uiState.update { s ->
            s.copy(inputs = s.inputs.mapIndexed { idx, ch ->
                if (idx in targets) ch.copy(delayMs = clamped) else ch
            })
        }
    }

    fun setOutputDelay(index: Int, ms: Float) {
        if (checkLocked()) return
        val clamped = ms.coerceIn(0f, MAX_DELAY_MS)
        val targets = _uiState.value.linkConfig.linkedOutputs(index)
        _uiState.update { s ->
            s.copy(outputs = s.outputs.mapIndexed { idx, ch ->
                if (idx in targets) ch.copy(delayMs = clamped) else ch
            })
        }
    }

    // ---- MATRIX ----

    fun toggleMatrixRoute(outputIndex: Int, fromInA: Boolean) {
        if (checkLocked()) return
        _uiState.update { s ->
            s.copy(outputs = s.outputs.mapIndexed { idx, ch ->
                if (idx == outputIndex) {
                    if (fromInA) ch.copy(routeFromInA = !ch.routeFromInA)
                    else ch.copy(routeFromInB = !ch.routeFromInB)
                } else ch
            })
        }
    }

    // ---- PEQ / CROSSOVER ----

    fun selectPeqBand(bandIndex: Int) {
        _uiState.update { it.copy(selectedPeqBandIndex = bandIndex) }
    }

    fun setEqShowPhase(showPhase: Boolean) {
        _uiState.update { it.copy(eqShowPhase = showPhase) }
    }

    fun toggleEqShowAll() {
        _uiState.update { it.copy(eqShowAll = !it.eqShowAll) }
    }

    fun toggleEqOverlayInput(index: Int) {
        _uiState.update { s ->
            s.copy(eqOverlayInputs = s.eqOverlayInputs.mapIndexed { i, v -> if (i == index) !v else v })
        }
    }

    fun toggleEqOverlayOutput(index: Int) {
        _uiState.update { s ->
            s.copy(eqOverlayOutputs = s.eqOverlayOutputs.mapIndexed { i, v -> if (i == index) !v else v })
        }
    }

    fun updatePeqBand(isOutput: Boolean, channelIndex: Int, bandIndex: Int, transform: (PeqBand) -> PeqBand) {
        if (checkLocked()) return
        _uiState.update { s ->
            if (!isOutput) {
                val targets = s.linkConfig.linkedInputs(channelIndex)
                s.copy(inputs = s.inputs.mapIndexed { idx, ch ->
                    if (idx in targets) {
                        ch.copy(peqBands = ch.peqBands.mapIndexed { bi, b ->
                            if (bi == bandIndex) transform(b) else b
                        })
                    } else ch
                })
            } else {
                val targets = s.linkConfig.linkedOutputs(channelIndex)
                s.copy(outputs = s.outputs.mapIndexed { idx, ch ->
                    if (idx in targets) {
                        ch.copy(peqBands = ch.peqBands.mapIndexed { bi, b ->
                            if (bi == bandIndex) transform(b) else b
                        })
                    } else ch
                })
            }
        }
    }

    fun toggleChannelPeqBypass(isOutput: Boolean, channelIndex: Int) {
        if (checkLocked()) return
        _uiState.update { s ->
            if (!isOutput) {
                val targets = s.linkConfig.linkedInputs(channelIndex)
                val next = !s.inputs[channelIndex].peqBypassed
                s.copy(inputs = s.inputs.mapIndexed { i, ch -> if (i in targets) ch.copy(peqBypassed = next) else ch })
            } else {
                val targets = s.linkConfig.linkedOutputs(channelIndex)
                val next = !s.outputs[channelIndex].peqBypassed
                s.copy(outputs = s.outputs.mapIndexed { i, ch -> if (i in targets) ch.copy(peqBypassed = next) else ch })
            }
        }
    }

    fun resetChannelEq(isOutput: Boolean, channelIndex: Int) {
        if (checkLocked()) return
        _uiState.update { s ->
            if (!isOutput) {
                val fresh = defaultInputs()[channelIndex]
                s.copy(inputs = s.inputs.mapIndexed { i, ch ->
                    if (i == channelIndex) ch.copy(peqBands = fresh.peqBands, peqBypassed = false) else ch
                })
            } else {
                val fresh = defaultOutputs()[channelIndex]
                s.copy(outputs = s.outputs.mapIndexed { i, ch ->
                    if (i == channelIndex) ch.copy(peqBands = fresh.peqBands, peqBypassed = false) else ch
                })
            }
        }
        showToast("EQ Reset")
    }

    fun updateFilters(isOutput: Boolean, channelIndex: Int, transform: (FilterSettings) -> FilterSettings) {
        if (checkLocked()) return
        _uiState.update { s ->
            if (!isOutput) {
                val targets = s.linkConfig.linkedInputs(channelIndex)
                s.copy(inputs = s.inputs.mapIndexed { i, ch ->
                    if (i in targets) ch.copy(filters = transform(ch.filters)) else ch
                })
            } else {
                val targets = s.linkConfig.linkedOutputs(channelIndex)
                s.copy(outputs = s.outputs.mapIndexed { i, ch ->
                    if (i in targets) ch.copy(filters = transform(ch.filters)) else ch
                })
            }
        }
    }

    // ---- LINK, COPY, NAMES, TEST TONE, LOCK, LANG ----

    fun updateLinkConfig(config: LinkConfig) {
        _uiState.update { it.copy(linkConfig = config, activeDialog = ActiveDialog.NONE) }
        showToast("Link settings applied")
    }

    fun updateChannelNames(inNames: List<String>, outNames: List<String>) {
        _uiState.update { s ->
            s.copy(
                inputs = s.inputs.mapIndexed { i, ch ->
                    ch.copy(name = inNames.getOrElse(i) { ch.defaultLabel }.ifBlank { ch.defaultLabel })
                },
                outputs = s.outputs.mapIndexed { i, ch ->
                    ch.copy(name = outNames.getOrElse(i) { ch.defaultLabel }.ifBlank { ch.defaultLabel })
                },
                activeDialog = ActiveDialog.NONE
            )
        }
        persistSettings()
        showToast("Channel names updated")
    }

    fun copyChannel(isOutput: Boolean, fromIndex: Int, toIndices: Set<Int>) {
        if (checkLocked()) return
        if (toIndices.isEmpty()) return
        _uiState.update { s ->
            if (!isOutput) {
                val src = s.inputs[fromIndex]
                s.copy(
                    inputs = s.inputs.mapIndexed { i, ch ->
                        if (i in toIndices && i != fromIndex) {
                            src.copy(index = i, defaultLabel = ch.defaultLabel, name = ch.name)
                        } else ch
                    },
                    activeDialog = ActiveDialog.NONE
                )
            } else {
                val src = s.outputs[fromIndex]
                s.copy(
                    outputs = s.outputs.mapIndexed { i, ch ->
                        if (i in toIndices && i != fromIndex) {
                            src.copy(index = i, defaultLabel = ch.defaultLabel, name = ch.name)
                        } else ch
                    },
                    activeDialog = ActiveDialog.NONE
                )
            }
        }
        showToast("Channel parameters copied")
    }

    fun setTestTone(type: TestToneType, freqHz: Float) {
        _uiState.update { it.copy(testToneType = type, testToneFreqHz = freqHz) }
    }

    fun toggleLock(pin: String) {
        _uiState.update { s ->
            if (s.isLocked) {
                if (s.lockPin.isEmpty() || s.lockPin == pin) {
                    s.copy(isLocked = false, activeDialog = ActiveDialog.NONE, toastMessage = "Unlocked")
                } else {
                    s.copy(toastMessage = "Incorrect PIN")
                }
            } else {
                s.copy(isLocked = true, lockPin = pin, activeDialog = ActiveDialog.NONE, toastMessage = "Panel Locked")
            }
        }
    }

    fun toggleLanguage() {
        _uiState.update { s ->
            val next = if (s.language == AppLanguage.ENGLISH) AppLanguage.INDONESIAN else AppLanguage.ENGLISH
            s.copy(language = next)
        }
        persistSettings()
    }

    // ---- PRESETS ----

    fun storeUserPreset(slot: Int, name: String) {
        val safeSlot = slot.coerceIn(1, 30)
        val safeName = name.trim().ifEmpty { "User %02d".format(safeSlot) }
        val s = _uiState.value
        storage.saveUserPreset(safeSlot, safeName, s.inputs, s.outputs)
        _uiState.update {
            it.copy(
                currentPresetCode = "U%02d".format(safeSlot),
                currentPresetName = safeName,
                currentPresetIsFactory = false,
                currentPresetSlot = safeSlot,
                savedUserPresets = storage.listUserPresets(),
                activeDialog = ActiveDialog.NONE
            )
        }
        showToast("Stored U%02d: $safeName".format(safeSlot))
    }

    fun recallPreset(isFactory: Boolean, slot: Int) {
        val id = _uiState.value.deviceId
        if (isFactory) {
            val savedNamesIn = _uiState.value.inputs.map { it.name }
            val savedNamesOut = _uiState.value.outputs.map { it.name }
            _uiState.update {
                it.copy(
                    inputs = defaultInputs().mapIndexed { i, ch -> ch.copy(name = savedNamesIn.getOrElse(i) { ch.defaultLabel }) },
                    outputs = defaultOutputs().mapIndexed { i, ch -> ch.copy(name = savedNamesOut.getOrElse(i) { ch.defaultLabel }) },
                    currentPresetCode = "F00",
                    currentPresetName = "Default Preset",
                    currentPresetIsFactory = true,
                    currentPresetSlot = 0,
                    activeDialog = ActiveDialog.NONE
                )
            }
            txQueue.trySend(WisdomProtocol.loadPresetPacket(id, isUser = false, presetIndex = 0))
            showToast("Recalled F00 Default Preset")
        } else {
            val safeSlot = slot.coerceIn(1, 30)
            val payload = storage.loadUserPreset(safeSlot)
            if (payload != null) {
                _uiState.update {
                    it.copy(
                        inputs = payload.inputs,
                        outputs = payload.outputs,
                        currentPresetCode = "U%02d".format(safeSlot),
                        currentPresetName = payload.name,
                        currentPresetIsFactory = false,
                        currentPresetSlot = safeSlot,
                        activeDialog = ActiveDialog.NONE
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        currentPresetCode = "U%02d".format(safeSlot),
                        currentPresetName = "User %02d (Hardware)".format(safeSlot),
                        currentPresetIsFactory = false,
                        currentPresetSlot = safeSlot,
                        activeDialog = ActiveDialog.NONE
                    )
                }
            }
            txQueue.trySend(WisdomProtocol.loadPresetPacket(id, isUser = true, presetIndex = safeSlot - 1))
            showToast("Recalled U%02d".format(safeSlot))
        }
    }

    fun exportPresetJson(): String {
        val s = _uiState.value
        return storage.exportAllJson(s.inputs, s.outputs, s.currentPresetName)
    }

    fun sendRawTestPacket() {
        val id = _uiState.value.deviceId
        txQueue.trySend(WisdomProtocol.getNowPresetPacket(id))
        showToast("Sent Query Preset (0x4A)")
    }

    private fun showToast(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
    }

    override fun onCleared() {
        super.onCleared()
        runCatching { getApplication<Application>().unregisterReceiver(usbPermissionReceiver) }
        disconnectHardware()
        txQueue.close()
    }
}
