package com.example.data

import android.content.Context
import com.example.model.AppLanguage
import com.example.model.CompSettings
import com.example.model.ConnectionMode
import com.example.model.FilterSettings
import com.example.model.FilterSlope
import com.example.model.GateSettings
import com.example.model.InputChannel
import com.example.model.OutputChannel
import com.example.model.PeqBand
import com.example.model.PeqType
import com.example.model.PresetSlot
import org.json.JSONArray
import org.json.JSONObject

data class SavedSettings(
    val ipAddress: String = "192.168.1.101",
    val tcpPort: Int = 5000,
    val baudRate: Int = 115200,
    val deviceId: Int = 1,
    val connectionMode: ConnectionMode = ConnectionMode.TCP_IP,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val inputNames: List<String> = listOf("InA", "InB"),
    val outputNames: List<String> = listOf("Out1", "Out2", "Out3", "Out4", "Out5", "Out6")
)

data class PresetPayload(
    val name: String,
    val inputs: List<InputChannel>,
    val outputs: List<OutputChannel>
)

class PresetStorage(context: Context) {
    private val prefs = context.getSharedPreferences("wisdom_dsp_prefs", Context.MODE_PRIVATE)

    fun saveSettings(settings: SavedSettings) {
        prefs.edit()
            .putString("ip", settings.ipAddress)
            .putInt("port", settings.tcpPort)
            .putInt("baud", settings.baudRate)
            .putInt("device_id", settings.deviceId)
            .putString("mode", settings.connectionMode.name)
            .putString("lang", settings.language.name)
            .putString("in_names", JSONArray(settings.inputNames).toString())
            .putString("out_names", JSONArray(settings.outputNames).toString())
            .apply()
    }

    fun loadSettings(): SavedSettings {
        val inNames = parseStringList(prefs.getString("in_names", null), listOf("InA", "InB"))
        val outNames = parseStringList(
            prefs.getString("out_names", null),
            listOf("Out1", "Out2", "Out3", "Out4", "Out5", "Out6")
        )
        val mode = runCatching {
            ConnectionMode.valueOf(prefs.getString("mode", ConnectionMode.TCP_IP.name) ?: ConnectionMode.TCP_IP.name)
        }.getOrDefault(ConnectionMode.TCP_IP)
        val lang = runCatching {
            AppLanguage.valueOf(prefs.getString("lang", AppLanguage.ENGLISH.name) ?: AppLanguage.ENGLISH.name)
        }.getOrDefault(AppLanguage.ENGLISH)
        return SavedSettings(
            ipAddress = prefs.getString("ip", "192.168.1.101") ?: "192.168.1.101",
            tcpPort = prefs.getInt("port", 5000),
            baudRate = prefs.getInt("baud", 115200),
            deviceId = prefs.getInt("device_id", 1).coerceIn(1, 254),
            connectionMode = mode,
            language = lang,
            inputNames = inNames,
            outputNames = outNames
        )
    }

    fun saveUserPreset(slot: Int, name: String, inputs: List<InputChannel>, outputs: List<OutputChannel>) {
        val json = JSONObject().apply {
            put("name", name)
            put("inputs", JSONArray().apply { inputs.forEach { put(inputToJson(it)) } })
            put("outputs", JSONArray().apply { outputs.forEach { put(outputToJson(it)) } })
        }
        prefs.edit().putString("preset_u_$slot", json.toString()).apply()
    }

    fun loadUserPreset(slot: Int): PresetPayload? {
        val raw = prefs.getString("preset_u_$slot", null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val name = obj.optString("name", "User %02d".format(slot))
            val inArr = obj.getJSONArray("inputs")
            val outArr = obj.getJSONArray("outputs")
            val inputs = (0 until inArr.length()).map { jsonToInput(inArr.getJSONObject(it)) }
            val outputs = (0 until outArr.length()).map { jsonToOutput(outArr.getJSONObject(it)) }
            PresetPayload(name, inputs, outputs)
        }.getOrNull()
    }

    fun listUserPresets(): List<PresetSlot> {
        return (1..30).mapNotNull { slot ->
            val raw = prefs.getString("preset_u_$slot", null) ?: return@mapNotNull null
            val name = runCatching { JSONObject(raw).optString("name", "User %02d".format(slot)) }
                .getOrDefault("User %02d".format(slot))
            PresetSlot(slotNumber = slot, isFactory = false, name = name)
        }
    }

    fun exportAllJson(inputs: List<InputChannel>, outputs: List<OutputChannel>, presetName: String): String {
        return JSONObject().apply {
            put("format", "WISDOM_DX2060_ANDROID_V1")
            put("name", presetName)
            put("inputs", JSONArray().apply { inputs.forEach { put(inputToJson(it)) } })
            put("outputs", JSONArray().apply { outputs.forEach { put(outputToJson(it)) } })
        }.toString(2)
    }

    private fun parseStringList(raw: String?, fallback: List<String>): List<String> {
        if (raw.isNullOrBlank()) return fallback
        return runCatching {
            val arr = JSONArray(raw)
            val list = (0 until arr.length()).map { arr.getString(it) }
            if (list.size == fallback.size) list else fallback
        }.getOrDefault(fallback)
    }

    private fun inputToJson(ch: InputChannel): JSONObject = JSONObject().apply {
        put("index", ch.index)
        put("defaultLabel", ch.defaultLabel)
        put("name", ch.name)
        put("gainDb", ch.gainDb.toDouble())
        put("inverted", ch.inverted)
        put("muted", ch.muted)
        put("delayMs", ch.delayMs.toDouble())
        put("peqBypassed", ch.peqBypassed)
        put("gate", JSONObject().apply {
            put("thresholdDb", ch.gate.thresholdDb.toDouble())
            put("attackMs", ch.gate.attackMs.toDouble())
            put("holdMs", ch.gate.holdMs.toDouble())
            put("releaseMs", ch.gate.releaseMs.toDouble())
        })
        put("filters", filterToJson(ch.filters))
        put("peq", JSONArray().apply { ch.peqBands.forEach { put(peqToJson(it)) } })
    }

    private fun outputToJson(ch: OutputChannel): JSONObject = JSONObject().apply {
        put("index", ch.index)
        put("defaultLabel", ch.defaultLabel)
        put("name", ch.name)
        put("gainDb", ch.gainDb.toDouble())
        put("inverted", ch.inverted)
        put("muted", ch.muted)
        put("delayMs", ch.delayMs.toDouble())
        put("routeFromInA", ch.routeFromInA)
        put("routeFromInB", ch.routeFromInB)
        put("peqBypassed", ch.peqBypassed)
        put("comp", JSONObject().apply {
            put("thresholdDb", ch.comp.thresholdDb.toDouble())
            put("attackMs", ch.comp.attackMs.toDouble())
            put("ratio", ch.comp.ratio.toDouble())
            put("kneeDb", ch.comp.kneeDb.toDouble())
            put("releaseMs", ch.comp.releaseMs.toDouble())
        })
        put("filters", filterToJson(ch.filters))
        put("peq", JSONArray().apply { ch.peqBands.forEach { put(peqToJson(it)) } })
    }

    private fun filterToJson(f: FilterSettings): JSONObject = JSONObject().apply {
        put("hpfFreqHz", f.hpfFreqHz.toDouble())
        put("hpfSlope", f.hpfSlope.name)
        put("hpfBypassed", f.hpfBypassed)
        put("lpfFreqHz", f.lpfFreqHz.toDouble())
        put("lpfSlope", f.lpfSlope.name)
        put("lpfBypassed", f.lpfBypassed)
    }

    private fun peqToJson(p: PeqBand): JSONObject = JSONObject().apply {
        put("index", p.index)
        put("freq", p.frequencyHz.toDouble())
        put("q", p.q.toDouble())
        put("gain", p.gainDb.toDouble())
        put("type", p.type.name)
        put("bypassed", p.bypassed)
    }

    private fun jsonToInput(obj: JSONObject): InputChannel {
        val g = obj.getJSONObject("gate")
        val peqArr = obj.getJSONArray("peq")
        return InputChannel(
            index = obj.getInt("index"),
            defaultLabel = obj.getString("defaultLabel"),
            name = obj.getString("name"),
            gainDb = obj.getDouble("gainDb").toFloat(),
            inverted = obj.getBoolean("inverted"),
            muted = obj.getBoolean("muted"),
            delayMs = obj.getDouble("delayMs").toFloat(),
            peqBypassed = obj.getBoolean("peqBypassed"),
            gate = GateSettings(
                thresholdDb = g.getDouble("thresholdDb").toFloat(),
                attackMs = g.getDouble("attackMs").toFloat(),
                holdMs = g.getDouble("holdMs").toFloat(),
                releaseMs = g.getDouble("releaseMs").toFloat()
            ),
            filters = jsonToFilter(obj.getJSONObject("filters")),
            peqBands = (0 until peqArr.length()).map { jsonToPeq(peqArr.getJSONObject(it)) }
        )
    }

    private fun jsonToOutput(obj: JSONObject): OutputChannel {
        val c = obj.getJSONObject("comp")
        val peqArr = obj.getJSONArray("peq")
        return OutputChannel(
            index = obj.getInt("index"),
            defaultLabel = obj.getString("defaultLabel"),
            name = obj.getString("name"),
            gainDb = obj.getDouble("gainDb").toFloat(),
            inverted = obj.getBoolean("inverted"),
            muted = obj.getBoolean("muted"),
            delayMs = obj.getDouble("delayMs").toFloat(),
            routeFromInA = obj.getBoolean("routeFromInA"),
            routeFromInB = obj.getBoolean("routeFromInB"),
            peqBypassed = obj.getBoolean("peqBypassed"),
            comp = CompSettings(
                thresholdDb = c.getDouble("thresholdDb").toFloat(),
                attackMs = c.getDouble("attackMs").toFloat(),
                ratio = c.getDouble("ratio").toFloat(),
                kneeDb = c.getDouble("kneeDb").toFloat(),
                releaseMs = c.getDouble("releaseMs").toFloat()
            ),
            filters = jsonToFilter(obj.getJSONObject("filters")),
            peqBands = (0 until peqArr.length()).map { jsonToPeq(peqArr.getJSONObject(it)) }
        )
    }

    private fun jsonToFilter(obj: JSONObject): FilterSettings = FilterSettings(
        hpfFreqHz = obj.getDouble("hpfFreqHz").toFloat(),
        hpfSlope = runCatching { FilterSlope.valueOf(obj.getString("hpfSlope")) }.getOrDefault(FilterSlope.LK_48),
        hpfBypassed = obj.getBoolean("hpfBypassed"),
        lpfFreqHz = obj.getDouble("lpfFreqHz").toFloat(),
        lpfSlope = runCatching { FilterSlope.valueOf(obj.getString("lpfSlope")) }.getOrDefault(FilterSlope.LK_48),
        lpfBypassed = obj.getBoolean("lpfBypassed")
    )

    private fun jsonToPeq(obj: JSONObject): PeqBand = PeqBand(
        index = obj.getInt("index"),
        frequencyHz = obj.getDouble("freq").toFloat(),
        q = obj.getDouble("q").toFloat(),
        gainDb = obj.getDouble("gain").toFloat(),
        type = runCatching { PeqType.valueOf(obj.getString("type")) }.getOrDefault(PeqType.PEAK),
        bypassed = obj.getBoolean("bypassed")
    )
}
