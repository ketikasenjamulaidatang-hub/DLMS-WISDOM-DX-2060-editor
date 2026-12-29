package com.example

import com.example.protocol.WisdomProtocol
import org.junit.Assert.assertEquals
import org.junit.Test

class WisdomProtocolTest {

    @Test
    fun verifyDocumentedCommandPackets() {
        assertEquals(
            "7B 7D 01 41 00 00 00 7D 7B",
            WisdomProtocol.toHexString(WisdomProtocol.gainStepPacket(deviceId = 1, isOutput = false, channel = 0, isUp = true))
        )
        assertEquals(
            "7B 7D 01 42 01 00 01 7D 7B",
            WisdomProtocol.toHexString(WisdomProtocol.mutePacket(deviceId = 1, isOutput = true, channel = 0, muted = true))
        )
        assertEquals(
            "7B 7D 01 44 00 01 18 7D 7B",
            WisdomProtocol.toHexString(WisdomProtocol.inputVolumePacket(deviceId = 1, channel = 0, db = 0.0f))
        )
        assertEquals(
            "7B 7D 01 45 01 00 FA 7D 7B",
            WisdomProtocol.toHexString(WisdomProtocol.outputVolumePacket(deviceId = 1, channel = 1, db = -3.0f))
        )
        assertEquals(
            "7B 7D 01 48 00 00 00 7D 7B",
            WisdomProtocol.toHexString(WisdomProtocol.getGainPacket(deviceId = 1, isOutput = false, channel = 0))
        )
        assertEquals(
            "7B 7D 01 49 00 00 00 7D 7B",
            WisdomProtocol.toHexString(WisdomProtocol.getMutePacket(deviceId = 1, isOutput = false, channel = 0))
        )
        assertEquals(
            "7B 7D 01 4A 00 00 00 7D 7B",
            WisdomProtocol.toHexString(WisdomProtocol.getNowPresetPacket(deviceId = 1))
        )
    }

    @Test
    fun verifyVolumeScalePiecewiseMapping() {
        assertEquals(0, WisdomProtocol.dbToVolumeIndex(-60.0f))
        assertEquals(80, WisdomProtocol.dbToVolumeIndex(-20.0f))
        assertEquals(280, WisdomProtocol.dbToVolumeIndex(0.0f))
        assertEquals(250, WisdomProtocol.dbToVolumeIndex(-3.0f))
        assertEquals(400, WisdomProtocol.dbToVolumeIndex(12.0f))
        assertEquals(-60.0f, WisdomProtocol.volumeIndexToDb(0), 0.01f)
        assertEquals(-20.0f, WisdomProtocol.volumeIndexToDb(80), 0.01f)
        assertEquals(0.0f, WisdomProtocol.volumeIndexToDb(280), 0.01f)
        assertEquals(12.0f, WisdomProtocol.volumeIndexToDb(400), 0.01f)
    }

    @Test
    fun verifyFrameParserHandlesNoiseAndSplits() {
        val parser = WisdomProtocol.FrameParser()
        val full = WisdomProtocol.outputVolumePacket(deviceId = 1, channel = 5, db = -3.0f)
        val noise = byteArrayOf(0x00, 0xFF.toByte(), 0x7B)
        assertEquals(0, parser.feed(noise + full.copyOfRange(0, 4)).size)
        val frames = parser.feed(full.copyOfRange(4, full.size))
        assertEquals(1, frames.size)
        assertEquals("7B 7D 01 45 05 00 FA 7D 7B", WisdomProtocol.toHexString(frames[0]))
    }

    @Test
    fun verifyParseHexString() {
        assertEquals(
            "7B 7D 01 4A 00 00 00 7D 7B",
            WisdomProtocol.toHexString(WisdomProtocol.parseHexString("7B 7D 01 4A 00 00 00 7D 7B")!!)
        )
        assertEquals(
            "7B 7D 01 4A 00 00 00 7D 7B",
            WisdomProtocol.toHexString(WisdomProtocol.parseHexString("7b7d014a0000007d7b")!!)
        )
        assertEquals(
            "7B 7D 01",
            WisdomProtocol.toHexString(WisdomProtocol.parseHexString("0x7B, 0x7D, 0x01")!!)
        )
        assertEquals(null, WisdomProtocol.parseHexString("7B 7"))
        assertEquals(null, WisdomProtocol.parseHexString("ZZ 11"))
        assertEquals(null, WisdomProtocol.parseHexString("   "))
    }
}
