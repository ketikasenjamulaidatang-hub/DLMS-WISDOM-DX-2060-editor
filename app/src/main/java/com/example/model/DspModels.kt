package com.example.model

import androidx.compose.runtime.Immutable

enum class DspTab(val label: String) {
    GAIN("Gain"),
    GATE("Gate"),
    COMP("Comp"),
    DELAY("Delay"),
    MATRIX("Matrix"),
    IN_A("InA"),
    IN_B("InB"),
    OUT_1("Out1"),
    OUT_2("Out2"),
    OUT_3("Out3"),
    OUT_4("Out4"),
    OUT_5("Out5"),
    OUT_6("Out6");

    val isInputEq: Boolean get() = this == IN_A || this == IN_B
    val isOutputEq: Boolean get() = ordinal >= OUT_1.ordinal
    val channelIndex: Int
        get() = when (this) {
            IN_A -> 0
            IN_B -> 1
            OUT_1 -> 0
            OUT_2 -> 1
            OUT_3 -> 2
            OUT_4 -> 3
            OUT_5 -> 4
            OUT_6 -> 5
            else -> 0
        }
}

enum class PeqType(val displayName: String) {
    PEAK("Peak"),
    LOW_SHELF("Low Shelf"),
    HIGH_SHELF("High Shelf")
}

enum class FilterSlope(val label: String, val order: Int, val family: FilterFamily) {
    BW_12("BW-12", 2, FilterFamily.BUTTERWORTH),
    BW_18("BW-18", 3, FilterFamily.BUTTERWORTH),
    BW_24("BW-24", 4, FilterFamily.BUTTERWORTH),
    BW_36("BW-36", 6, FilterFamily.BUTTERWORTH),
    BW_48("BW-48", 8, FilterFamily.BUTTERWORTH),
    LK_12("LK-12", 2, FilterFamily.LINKWITZ_RILEY),
    LK_24("LK-24", 4, FilterFamily.LINKWITZ_RILEY),
    LK_48("LK-48", 8, FilterFamily.LINKWITZ_RILEY),
    BS_12("BS-12", 2, FilterFamily.BESSEL),
    BS_24("BS-24", 4, FilterFamily.BESSEL)
}

enum class FilterFamily {
    BUTTERWORTH,
    LINKWITZ_RILEY,
    BESSEL
}

enum class DelayUnit(val label: String) {
    MS("ms"),
    METER("m"),
    FEET("ft")
}

enum class TestToneType(val label: String) {
    ANALOG("Analog Input"),
    PINK_NOISE("Pink Noise"),
    WHITE_NOISE("White Noise"),
    SINE_WAVE("Sine Wave")
}

enum class ConnectionMode(val label: String) {
    TCP_IP("LAN / TCP-IP"),
    USB_SERIAL("USB RS232")
}

enum class ConnectionStatus {
    OFFLINE,
    SCANNING,
    ONLINE,
    DEMO
}

enum class AppLanguage(val code: String, val label: String) {
    ENGLISH("EN", "English"),
    INDONESIAN("ID", "Bahasa Indonesia")
}

enum class ActiveDialog {
    NONE,
    CONNECT,
    LINK,
    SETTING_ID_IP,
    TEST_TONE,
    CHANNEL_NAME,
    PRESET,
    COPY,
    LOCK,
    FILE_MENU,
    PROTOCOL_HELP,
    CAPTURE_LOG,
    ABOUT
}

@Immutable
data class PeqBand(
    val index: Int,
    val frequencyHz: Float,
    val q: Float = 3.0f,
    val gainDb: Float = 0.0f,
    val type: PeqType = PeqType.PEAK,
    val bypassed: Boolean = false
)

@Immutable
data class FilterSettings(
    val hpfFreqHz: Float = 19.7f,
    val hpfSlope: FilterSlope = FilterSlope.LK_48,
    val hpfBypassed: Boolean = true,
    val lpfFreqHz: Float = 20160f,
    val lpfSlope: FilterSlope = FilterSlope.LK_48,
    val lpfBypassed: Boolean = true
)

@Immutable
data class GateSettings(
    val thresholdDb: Float = -90.0f,
    val attackMs: Float = 1.0f,
    val holdMs: Float = 100.0f,
    val releaseMs: Float = 100.0f
)

@Immutable
data class CompSettings(
    val thresholdDb: Float = 20.0f,
    val attackMs: Float = 50.0f,
    val ratio: Float = 1.0f,
    val kneeDb: Float = 0.0f,
    val releaseMs: Float = 500.0f
)

@Immutable
data class InputChannel(
    val index: Int,
    val defaultLabel: String,
    val name: String,
    val gainDb: Float = 0.0f,
    val inverted: Boolean = false,
    val muted: Boolean = false,
    val delayMs: Float = 0.0f,
    val gate: GateSettings = GateSettings(),
    val peqBypassed: Boolean = false,
    val filters: FilterSettings = FilterSettings(),
    val peqBands: List<PeqBand> = defaultInputBands()
)

@Immutable
data class OutputChannel(
    val index: Int,
    val defaultLabel: String,
    val name: String,
    val gainDb: Float = 0.0f,
    val inverted: Boolean = false,
    val muted: Boolean = false,
    val delayMs: Float = 0.0f,
    val routeFromInA: Boolean = (index % 2 == 0),
    val routeFromInB: Boolean = (index % 2 == 1),
    val comp: CompSettings = CompSettings(),
    val peqBypassed: Boolean = false,
    val filters: FilterSettings = FilterSettings(),
    val peqBands: List<PeqBand> = defaultOutputBands(isOut1 = index == 0)
)

@Immutable
data class LinkConfig(
    val inAGroup: Int = 0, // 0 = InA, 1 = InB
    val inBGroup: Int = 1,
    val outputGroups: List<Int> = listOf(0, 1, 2, 3, 4, 5) // 0..5 -> Out1..Out6
) {
    fun linkedInputs(channelIndex: Int): List<Int> {
        val myGroup = if (channelIndex == 0) inAGroup else inBGroup
        val result = mutableListOf<Int>()
        if (inAGroup == myGroup) result.add(0)
        if (inBGroup == myGroup) result.add(1)
        return result
    }

    fun linkedOutputs(channelIndex: Int): List<Int> {
        val myGroup = outputGroups.getOrElse(channelIndex) { channelIndex }
        return outputGroups.indices.filter { outputGroups[it] == myGroup }
    }
}

enum class LogEntryKind {
    TX,
    RX,
    RAW_RX,
    MARKER
}

@Immutable
data class ProtocolLogEntry(
    val timestampMs: Long,
    val isTx: Boolean,
    val hex: String,
    val description: String,
    val kind: LogEntryKind = if (isTx) LogEntryKind.TX else LogEntryKind.RX
)

@Immutable
data class PresetSlot(
    val slotNumber: Int, // 0 = F00, 1..30 = U01..U30
    val isFactory: Boolean,
    val name: String
) {
    val code: String
        get() = if (isFactory) "F00" else "U%02d".format(slotNumber)
}

@Immutable
data class DspUiState(
    val activeTab: DspTab = DspTab.GAIN,
    val activeDialog: ActiveDialog = ActiveDialog.NONE,
    val connectionStatus: ConnectionStatus = ConnectionStatus.OFFLINE,
    val connectionMode: ConnectionMode = ConnectionMode.TCP_IP,
    val statusMessage: String = "No Device found.",
    val scanProgress: Float = 1f,
    val deviceId: Int = 1,
    val ipAddress: String = "192.168.1.101",
    val tcpPort: Int = 5000,
    val baudRate: Int = 115200,
    val connectedLabel: String = "",
    val availableUsbDevices: List<String> = emptyList(),
    val inputs: List<InputChannel> = defaultInputs(),
    val outputs: List<OutputChannel> = defaultOutputs(),
    val inputMeters: List<Float> = listOf(-60f, -60f),
    val outputMeters: List<Float> = List(6) { -60f },
    val selectedGateInput: Int = 0,
    val selectedCompOutput: Int = 0,
    val selectedPeqBandIndex: Int = 0,
    val delayUnit: DelayUnit = DelayUnit.MS,
    val showInputCurves: List<Boolean> = listOf(true, false),
    val showOutputCurves: List<Boolean> = listOf(true, false, false, false, false, false),
    val eqShowPhase: Boolean = false,
    val eqShowAll: Boolean = false,
    val eqOverlayInputs: List<Boolean> = listOf(false, false),
    val eqOverlayOutputs: List<Boolean> = List(6) { false },
    val linkConfig: LinkConfig = LinkConfig(),
    val testToneType: TestToneType = TestToneType.ANALOG,
    val testToneFreqHz: Float = 20f,
    val currentPresetCode: String = "F00",
    val currentPresetName: String = "Default Preset",
    val currentPresetIsFactory: Boolean = true,
    val currentPresetSlot: Int = 0,
    val savedUserPresets: List<PresetSlot> = emptyList(),
    val isLocked: Boolean = false,
    val lockPin: String = "",
    val language: AppLanguage = AppLanguage.ENGLISH,
    val protocolLogs: List<ProtocolLogEntry> = emptyList(),
    val isCapturing: Boolean = false,
    val captureLogs: List<ProtocolLogEntry> = emptyList(),
    val toastMessage: String? = null
)

fun defaultInputBands(): List<PeqBand> = listOf(
    PeqBand(0, 50.8f, 3.0f, 0.0f, PeqType.PEAK),
    PeqBand(1, 101.5f, 3.0f, 0.0f, PeqType.PEAK),
    PeqBand(2, 203.1f, 3.0f, 0.0f, PeqType.PEAK),
    PeqBand(3, 500.0f, 3.0f, 0.0f, PeqType.PEAK),
    PeqBand(4, 1000f, 3.0f, 0.0f, PeqType.PEAK),
    PeqBand(5, 2000f, 3.0f, 0.0f, PeqType.PEAK),
    PeqBand(6, 5040f, 3.0f, 0.0f, PeqType.PEAK),
    PeqBand(7, 10080f, 3.0f, 0.0f, PeqType.PEAK)
)

fun defaultOutputBands(isOut1: Boolean): List<PeqBand> = listOf(
    PeqBand(0, 40.3f, if (isOut1) 0.71f else 3.0f, 0.0f, if (isOut1) PeqType.LOW_SHELF else PeqType.PEAK),
    PeqBand(1, 84.4f, 3.0f, 0.0f, PeqType.PEAK),
    PeqBand(2, 176.8f, 3.0f, 0.0f, PeqType.PEAK),
    PeqBand(3, 370.3f, 3.0f, 0.0f, PeqType.PEAK),
    PeqBand(4, 757.9f, 3.0f, 0.0f, PeqType.PEAK),
    PeqBand(5, 1590f, 3.0f, 0.0f, PeqType.PEAK),
    PeqBand(6, 3320f, 3.0f, 0.0f, PeqType.PEAK),
    PeqBand(7, 6810f, 3.0f, 0.0f, PeqType.PEAK),
    PeqBand(8, 14250f, 3.0f, 0.0f, PeqType.PEAK)
)

fun defaultInputs(): List<InputChannel> = listOf(
    InputChannel(0, "InA", "InA"),
    InputChannel(1, "InB", "InB")
)

fun defaultOutputs(): List<OutputChannel> = listOf(
    OutputChannel(0, "Out1", "Out1", routeFromInA = true, routeFromInB = false),
    OutputChannel(1, "Out2", "Out2", routeFromInA = false, routeFromInB = true),
    OutputChannel(2, "Out3", "Out3", routeFromInA = true, routeFromInB = false),
    OutputChannel(3, "Out4", "Out4", routeFromInA = false, routeFromInB = true),
    OutputChannel(4, "Out5", "Out5", routeFromInA = true, routeFromInB = false),
    OutputChannel(5, "Out6", "Out6", routeFromInA = false, routeFromInB = true)
)

fun formatFrequency(hz: Float): String {
    return when {
        hz >= 10000f -> "%.2fKHz".format(hz / 1000f)
        hz >= 1000f -> "%.2fKHz".format(hz / 1000f)
        hz >= 100f -> "%.1fHz".format(hz)
        else -> "%.1fHz".format(hz)
    }
}

fun formatDb(db: Float, showPlus: Boolean = true): String {
    val clean = if (kotlin.math.abs(db) < 0.05f) 0f else db
    return if (showPlus && clean >= 0f) "+%.1fdB".format(clean) else "%.1fdB".format(clean)
}

fun formatDelay(ms: Float, unit: DelayUnit): String {
    return when (unit) {
        DelayUnit.MS -> "%.3fms".format(ms)
        DelayUnit.METER -> "%.3fm".format(ms * 0.343f)
        DelayUnit.FEET -> "%.2fft".format(ms * 1.1253f)
    }
}

fun formatRatio(ratio: Float): String {
    return if (ratio >= 19.9f) "1:∞" else "1:%.1f".format(ratio)
}

val SINE_WAVE_FREQUENCIES = listOf(
    20f, 25f, 31.5f, 40f, 50f, 63f, 80f, 100f, 125f, 160f, 200f, 250f,
    315f, 400f, 500f, 630f, 800f, 1000f, 1250f, 1600f, 2000f, 2500f,
    3150f, 4000f, 5000f, 6300f, 8000f, 10000f, 12500f, 16000f, 20000f
)

const val MAX_DELAY_MS = 1000f
const val GAIN_MIN_DB = -60f
const val GAIN_MAX_DB = 12f
