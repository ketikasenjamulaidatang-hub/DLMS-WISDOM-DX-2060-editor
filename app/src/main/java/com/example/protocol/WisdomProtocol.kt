package com.example.protocol

import kotlin.math.roundToInt

/**
 * Exact Wisdom DX-2060 / DX-2069 RS232 Extend Remote Control Protocol.
 *
 * Frame format (9 bytes):
 * [0] DLE = 0x7B
 * [1] STX = 0x7D
 * [2] Device Address (1..254, default 0x01)
 * [3] CMD (0x41..0x4A)
 * [4] Data1
 * [5] Data2
 * [6] Data3
 * [7] STX = 0x7D
 * [8] DLE = 0x7B
 *
 * Serial specs: 115200 baud, 8 data bits, None parity, 1 stop bit, >= 20ms step interval.
 */
object WisdomProtocol {
    const val DLE: Byte = 0x7B
    const val STX: Byte = 0x7D
    const val PACKET_SIZE = 9
    const val BAUD_RATE = 115200
    const val MIN_STEP_DELAY_MS = 25L

    const val CMD_GAIN_STEP: Byte = 0x41
    const val CMD_MUTE: Byte = 0x42
    const val CMD_LOAD_PRESET: Byte = 0x43
    const val CMD_INPUT_VOLUME: Byte = 0x44
    const val CMD_OUTPUT_VOLUME: Byte = 0x45
    const val CMD_GET_GAIN: Byte = 0x48
    const val CMD_GET_MUTE: Byte = 0x49
    const val CMD_GET_PRESET: Byte = 0x4A

    fun buildPacket(deviceId: Int, cmd: Byte, data1: Int, data2: Int, data3: Int): ByteArray {
        val safeId = deviceId.coerceIn(1, 254)
        return byteArrayOf(
            DLE,
            STX,
            safeId.toByte(),
            cmd,
            (data1 and 0xFF).toByte(),
            (data2 and 0xFF).toByte(),
            (data3 and 0xFF).toByte(),
            STX,
            DLE
        )
    }

    /**
     * Converts dB (-60.0 .. +12.0) to Wisdom MCU volume index (0 .. 400):
     * - 0..80   : -60.0 .. -20.0 dB (0.5 dB / step)
     * - 80..280 : -20.0 ..   0.0 dB (0.1 dB / step)
     * - 280..400:   0.0 .. +12.0 dB (0.1 dB / step)
     * Verified against protocol doc:
     *   0.0 dB  -> 280 = 0x0118
     *  -3.0 dB  -> 250 = 0x00FA
     */
    fun dbToVolumeIndex(db: Float): Int {
        val clamped = db.coerceIn(-60f, 12f)
        val raw = if (clamped < -20f) {
            ((clamped + 60f) / 0.5f).roundToInt()
        } else {
            80 + ((clamped + 20f) / 0.1f).roundToInt()
        }
        return raw.coerceIn(0, 400)
    }

    fun volumeIndexToDb(index: Int): Float {
        val clamped = index.coerceIn(0, 400)
        return if (clamped <= 80) {
            -60f + clamped * 0.5f
        } else {
            -20f + (clamped - 80) * 0.1f
        }
    }

    fun gainStepPacket(deviceId: Int, isOutput: Boolean, channel: Int, isUp: Boolean): ByteArray =
        buildPacket(
            deviceId = deviceId,
            cmd = CMD_GAIN_STEP,
            data1 = if (isOutput) 1 else 0,
            data2 = channel.coerceIn(0, 7),
            data3 = if (isUp) 0 else 1
        )

    fun mutePacket(deviceId: Int, isOutput: Boolean, channel: Int, muted: Boolean): ByteArray =
        buildPacket(
            deviceId = deviceId,
            cmd = CMD_MUTE,
            data1 = if (isOutput) 1 else 0,
            data2 = channel.coerceIn(0, 7),
            data3 = if (muted) 1 else 0
        )

    fun loadPresetPacket(deviceId: Int, isUser: Boolean, presetIndex: Int): ByteArray =
        buildPacket(
            deviceId = deviceId,
            cmd = CMD_LOAD_PRESET,
            data1 = if (isUser) 1 else 0,
            data2 = presetIndex.coerceIn(0, 30),
            data3 = 0
        )

    fun inputVolumePacket(deviceId: Int, channel: Int, db: Float): ByteArray {
        val vol = dbToVolumeIndex(db)
        return buildPacket(
            deviceId = deviceId,
            cmd = CMD_INPUT_VOLUME,
            data1 = channel.coerceIn(0, 7),
            data2 = (vol shr 8) and 0xFF,
            data3 = vol and 0xFF
        )
    }

    fun outputVolumePacket(deviceId: Int, channel: Int, db: Float): ByteArray {
        val vol = dbToVolumeIndex(db)
        return buildPacket(
            deviceId = deviceId,
            cmd = CMD_OUTPUT_VOLUME,
            data1 = channel.coerceIn(0, 7),
            data2 = (vol shr 8) and 0xFF,
            data3 = vol and 0xFF
        )
    }

    fun getGainPacket(deviceId: Int, isOutput: Boolean, channel: Int): ByteArray =
        buildPacket(
            deviceId = deviceId,
            cmd = CMD_GET_GAIN,
            data1 = if (isOutput) 1 else 0,
            data2 = channel.coerceIn(0, 7),
            data3 = 0
        )

    fun getMutePacket(deviceId: Int, isOutput: Boolean, channel: Int): ByteArray =
        buildPacket(
            deviceId = deviceId,
            cmd = CMD_GET_MUTE,
            data1 = if (isOutput) 1 else 0,
            data2 = channel.coerceIn(0, 7),
            data3 = 0
        )

    fun getNowPresetPacket(deviceId: Int): ByteArray =
        buildPacket(
            deviceId = deviceId,
            cmd = CMD_GET_PRESET,
            data1 = 0,
            data2 = 0,
            data3 = 0
        )

    fun toHexString(bytes: ByteArray): String =
        bytes.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }

    /**
     * Parses flexible hex strings such as:
     * - "7B 7D 01 4A 00 00 00 7D 7B"
     * - "7B7D014A0000007D7B"
     * - "0x7B, 0x7D, 0x01"
     * Returns null if empty or contains invalid hex characters / odd nibble count.
     */
    fun parseHexString(input: String): ByteArray? {
        val cleaned = input
            .replace("0x", "", ignoreCase = true)
            .replace(",", " ")
            .replace("-", " ")
            .replace(":", " ")
            .filterNot { it.isWhitespace() }
            .uppercase()
        if (cleaned.isEmpty() || cleaned.length % 2 != 0) return null
        val out = ByteArray(cleaned.length / 2)
        for (i in out.indices) {
            val hi = cleaned[i * 2].digitToIntOrNull(16) ?: return null
            val lo = cleaned[i * 2 + 1].digitToIntOrNull(16) ?: return null
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }

    fun describePacket(bytes: ByteArray): String {
        if (bytes.size != PACKET_SIZE || bytes[0] != DLE || bytes[1] != STX) {
            return "RAW (${bytes.size}B)"
        }
        val id = bytes[2].toInt() and 0xFF
        val cmd = bytes[3]
        val d1 = bytes[4].toInt() and 0xFF
        val d2 = bytes[5].toInt() and 0xFF
        val d3 = bytes[6].toInt() and 0xFF
        return when (cmd) {
            CMD_GAIN_STEP -> "ID:$id Gain ${if (d1 == 0) "In" else "Out"}${d2 + 1} ${if (d3 == 0) "+" else "-"}"
            CMD_MUTE -> "ID:$id Mute ${if (d1 == 0) "In" else "Out"}${d2 + 1} ${if (d3 == 1) "ON" else "OFF"}"
            CMD_LOAD_PRESET -> "ID:$id Load ${if (d1 == 0) "F" else "U"}%02d".format(d2)
            CMD_INPUT_VOLUME -> {
                val vol = (d2 shl 8) or d3
                "ID:$id In${d1 + 1} Vol %.1fdB ($vol)".format(volumeIndexToDb(vol))
            }
            CMD_OUTPUT_VOLUME -> {
                val vol = (d2 shl 8) or d3
                "ID:$id Out${d1 + 1} Vol %.1fdB ($vol)".format(volumeIndexToDb(vol))
            }
            CMD_GET_GAIN -> "ID:$id Query Gain ${if (d1 == 0) "In" else "Out"}${d2 + 1}"
            CMD_GET_MUTE -> "ID:$id Query Mute ${if (d1 == 0) "In" else "Out"}${d2 + 1}"
            CMD_GET_PRESET -> "ID:$id Query Now Preset"
            else -> "ID:$id CMD 0x%02X [%02X %02X %02X]".format(cmd.toInt() and 0xFF, d1, d2, d3)
        }
    }

    /**
     * Stateful streaming frame parser to extract valid 9-byte Wisdom packets
     * from arbitrary TCP or USB serial byte chunks.
     */
    class FrameParser {
        private val buffer = ArrayList<Byte>(64)

        fun feed(chunk: ByteArray, length: Int = chunk.size): List<ByteArray> {
            val frames = mutableListOf<ByteArray>()
            for (i in 0 until length) {
                buffer.add(chunk[i])
            }
            while (buffer.size >= PACKET_SIZE) {
                if (buffer[0] == DLE && buffer[1] == STX) {
                    if (buffer[7] == STX && buffer[8] == DLE) {
                        val packet = ByteArray(PACKET_SIZE) { buffer[it] }
                        frames.add(packet)
                        repeat(PACKET_SIZE) { buffer.removeAt(0) }
                    } else {
                        buffer.removeAt(0)
                    }
                } else {
                    buffer.removeAt(0)
                }
            }
            if (buffer.size > 128) {
                buffer.clear()
            }
            return frames
        }

        fun reset() {
            buffer.clear()
        }
    }

    sealed class DecodedResponse {
        data class GainValue(val deviceId: Int, val isOutput: Boolean, val channel: Int, val db: Float) : DecodedResponse()
        data class MuteValue(val deviceId: Int, val isOutput: Boolean, val channel: Int, val muted: Boolean) : DecodedResponse()
        data class PresetValue(val deviceId: Int, val presetCode: Int) : DecodedResponse()
        data class Unknown(val packet: ByteArray) : DecodedResponse()
    }

    fun decodeFrame(packet: ByteArray): DecodedResponse {
        if (packet.size != PACKET_SIZE) return DecodedResponse.Unknown(packet)
        val id = packet[2].toInt() and 0xFF
        val cmd = packet[3]
        val d1 = packet[4].toInt() and 0xFF
        val d2 = packet[5].toInt() and 0xFF
        val d3 = packet[6].toInt() and 0xFF
        return when (cmd) {
            CMD_INPUT_VOLUME -> {
                val vol = (d2 shl 8) or d3
                DecodedResponse.GainValue(id, isOutput = false, channel = d1, db = volumeIndexToDb(vol))
            }
            CMD_OUTPUT_VOLUME -> {
                val vol = (d2 shl 8) or d3
                DecodedResponse.GainValue(id, isOutput = true, channel = d1, db = volumeIndexToDb(vol))
            }
            CMD_GET_GAIN -> {
                val vol = (d2 shl 8) or d3
                if (vol in 0..400 && (d1 == 0 || d1 == 1)) {
                    DecodedResponse.GainValue(id, isOutput = d1 == 1, channel = d2.coerceIn(0, 7), db = volumeIndexToDb(vol))
                } else {
                    DecodedResponse.Unknown(packet)
                }
            }
            CMD_MUTE -> {
                DecodedResponse.MuteValue(id, isOutput = d1 == 1, channel = d2, muted = d3 == 1)
            }
            CMD_GET_MUTE -> {
                DecodedResponse.MuteValue(id, isOutput = d1 == 1, channel = d2, muted = d3 == 1)
            }
            CMD_GET_PRESET -> {
                DecodedResponse.PresetValue(id, d1)
            }
            else -> DecodedResponse.Unknown(packet)
        }
    }
}
