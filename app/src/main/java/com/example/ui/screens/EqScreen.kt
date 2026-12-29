package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.BiquadMath
import com.example.model.DspUiState
import com.example.model.FilterSettings
import com.example.model.FilterSlope
import com.example.model.GAIN_MAX_DB
import com.example.model.GAIN_MIN_DB
import com.example.model.PeqBand
import com.example.model.PeqType
import com.example.model.formatDb
import com.example.model.formatFrequency
import com.example.ui.components.ConsoleButton
import com.example.ui.components.ConsoleButtonTone
import com.example.ui.components.ConsolePanel
import com.example.ui.components.LedMeter
import com.example.ui.components.MeterScaleLabels
import com.example.ui.components.ReadoutBox
import com.example.ui.components.VerticalFader
import com.example.ui.theme.DeckBorder
import com.example.ui.theme.DeckPanelLight
import com.example.ui.theme.GraphAxisText
import com.example.ui.theme.GraphBackground
import com.example.ui.theme.GraphBackgroundDeep
import com.example.ui.theme.GraphGridGreen
import com.example.ui.theme.InputCurveColors
import com.example.ui.theme.OutputCurveColors
import com.example.ui.theme.PeqBandColors
import com.example.ui.theme.TextDark
import com.example.ui.theme.TextLight
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.pow

@Composable
fun EqScreen(
    state: DspUiState,
    isOutput: Boolean,
    channelIndex: Int,
    onSelectBand: (Int) -> Unit,
    onSetShowPhase: (Boolean) -> Unit,
    onToggleShowAll: () -> Unit,
    onToggleOverlay: (Int) -> Unit,
    onUpdateBand: (Int, (PeqBand) -> PeqBand) -> Unit,
    onTogglePeqBypass: () -> Unit,
    onResetEq: () -> Unit,
    onUpdateFilters: ((FilterSettings) -> FilterSettings) -> Unit,
    onGainChange: (Float) -> Unit,
    onPhaseToggle: () -> Unit,
    onMuteToggle: () -> Unit
) {
    val chName = if (isOutput) state.outputs[channelIndex].name else state.inputs[channelIndex].name
    val bands = if (isOutput) state.outputs[channelIndex].peqBands else state.inputs[channelIndex].peqBands
    val filters = if (isOutput) state.outputs[channelIndex].filters else state.inputs[channelIndex].filters
    val peqBypassed = if (isOutput) state.outputs[channelIndex].peqBypassed else state.inputs[channelIndex].peqBypassed
    val gainDb = if (isOutput) state.outputs[channelIndex].gainDb else state.inputs[channelIndex].gainDb
    val inverted = if (isOutput) state.outputs[channelIndex].inverted else state.inputs[channelIndex].inverted
    val muted = if (isOutput) state.outputs[channelIndex].muted else state.inputs[channelIndex].muted
    val meterDb = if (isOutput) state.outputMeters.getOrElse(channelIndex) { -60f } else state.inputMeters.getOrElse(channelIndex) { -60f }
    val curveColor = if (isOutput) OutputCurveColors[channelIndex] else InputCurveColors[channelIndex]

    val selectedBandIdx = state.selectedPeqBandIndex.coerceIn(0, bands.lastIndex)
    val selectedBand = bands[selectedBandIdx]

    val mainResponse = remember(bands, filters, peqBypassed) {
        BiquadMath.computeChannelResponse(bands, filters, peqBypassed = peqBypassed, points = 130)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(6.dp)) {
        val isWide = maxWidth >= 700.dp
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Top Interactive PEQ Graph Panel
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.44f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(GraphBackground)
                    .border(1.dp, Color(0xFF476985), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                // Graph Toolbar
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(chName, color = curveColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    // Mag / Phase radio toggles
                    RadioPill("Mag", !state.eqShowPhase) { onSetShowPhase(false) }
                    RadioPill("Phase", state.eqShowPhase) { onSetShowPhase(true) }

                    // Overlay checkboxes for other channels
                    if (!isOutput) {
                        state.inputs.forEachIndexed { idx, other ->
                            if (idx != channelIndex) {
                                OverlayCheckbox(other.name, InputCurveColors[idx], state.eqOverlayInputs[idx]) { onToggleOverlay(idx) }
                            }
                        }
                    } else {
                        state.outputs.forEachIndexed { idx, other ->
                            if (idx != channelIndex) {
                                OverlayCheckbox(other.name, OutputCurveColors[idx], state.eqOverlayOutputs[idx]) { onToggleOverlay(idx) }
                            }
                        }
                    }

                    Spacer(Modifier.width(4.dp))
                    ConsoleButton(
                        text = if (peqBypassed) "EQ ON" else "EQ Bypass",
                        onClick = onTogglePeqBypass,
                        tone = if (peqBypassed) ConsoleButtonTone.RED else ConsoleButtonTone.SILVER,
                        visualHeight = 20.dp,
                        fontSizeSp = 9.5f
                    )
                    ConsoleButton(
                        text = "EQ Reset",
                        onClick = onResetEq,
                        tone = ConsoleButtonTone.SILVER,
                        visualHeight = 20.dp,
                        fontSizeSp = 9.5f
                    )
                    OverlayCheckbox("SHOW ALL EQ", Color(0xFFD5E4F0), state.eqShowAll) { onToggleShowAll() }
                }

                Spacer(Modifier.height(2.dp))

                // Graph Canvas + dB / Phase labels
                Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    Column(
                        modifier = Modifier.fillMaxHeight().width(32.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End
                    ) {
                        val labels = if (state.eqShowPhase) {
                            listOf("+180°", "+120°", "+60°", "0°", "-60°", "-120°", "-180°")
                        } else {
                            listOf("+18dB", "+12dB", "+6dB", "0dB", "-6dB", "-12dB", "-18dB")
                        }
                        labels.forEach {
                            Text(it, color = GraphAxisText, fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                    Spacer(Modifier.width(4.dp))

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        var draggingNode by remember { mutableStateOf<Int?>(null) } // -1=HPF, -2=LPF, 0..N=band
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(GraphBackgroundDeep)
                                .border(0.5.dp, GraphGridGreen)
                                .pointerInput(isOutput, channelIndex, bands, filters, state.eqShowPhase) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            val w = size.width.toFloat()
                                            val h = size.height.toFloat()
                                            var bestId: Int? = null
                                            var bestDist = 42f
                                            bands.forEachIndexed { idx, b ->
                                                val bx = BiquadMath.freqToX(b.frequencyHz, w)
                                                val by = h * (1f - (b.gainDb.coerceIn(-18f, 18f) + 18f) / 36f)
                                                val d = hypot(start.x - bx, start.y - by)
                                                if (d < bestDist) {
                                                    bestDist = d
                                                    bestId = idx
                                                }
                                            }
                                            val hpfX = BiquadMath.freqToX(filters.hpfFreqHz, w)
                                            if (hypot(start.x - hpfX, start.y - h / 2f) < bestDist) {
                                                bestDist = hypot(start.x - hpfX, start.y - h / 2f)
                                                bestId = -1
                                            }
                                            val lpfX = BiquadMath.freqToX(filters.lpfFreqHz, w)
                                            if (hypot(start.x - lpfX, start.y - h / 2f) < bestDist) {
                                                bestId = -2
                                            }
                                            draggingNode = bestId
                                            if (bestId != null && bestId >= 0) onSelectBand(bestId)
                                        },
                                        onDragEnd = { draggingNode = null },
                                        onDragCancel = { draggingNode = null },
                                        onDrag = { change, _ ->
                                            val target = draggingNode ?: return@detectDragGestures
                                            change.consume()
                                            val w = size.width.toFloat()
                                            val h = size.height.toFloat()
                                            val newFreq = BiquadMath.xToFreq(change.position.x, w)
                                            when (target) {
                                                -1 -> onUpdateFilters { it.copy(hpfFreqHz = newFreq.coerceIn(19.7f, 20000f), hpfBypassed = false) }
                                                -2 -> onUpdateFilters { it.copy(lpfFreqHz = newFreq.coerceIn(20f, 20160f), lpfBypassed = false) }
                                                else -> {
                                                    val newGain = (18f - (change.position.y / h) * 36f).coerceIn(-18f, 18f)
                                                    onUpdateBand(target) {
                                                        it.copy(frequencyHz = newFreq, gainDb = newGain)
                                                    }
                                                }
                                            }
                                        }
                                    )
                                }
                        ) {
                            val w = size.width
                            val h = size.height
                            // Horizontal lines
                            for (i in 1..5) {
                                val y = h * i / 6f
                                drawLine(
                                    color = if (i == 3) GraphGridGreen else GraphGridGreen.copy(alpha = 0.55f),
                                    start = Offset(0f, y),
                                    end = Offset(w, y),
                                    strokeWidth = if (i == 3) 1.5f else 1f
                                )
                            }
                            // Vertical log frequency grid
                            listOf(20f, 50f, 100f, 200f, 500f, 1000f, 2000f, 5000f, 10000f, 20000f).forEach { freq ->
                                val x = BiquadMath.freqToX(freq, w)
                                drawLine(
                                    color = GraphGridGreen.copy(alpha = if (freq in listOf(100f, 1000f, 10000f)) 0.7f else 0.35f),
                                    start = Offset(x, 0f),
                                    end = Offset(x, h),
                                    strokeWidth = 1f
                                )
                            }

                            // Draw overlay curves from other channels
                            if (!isOutput) {
                                state.inputs.forEachIndexed { idx, other ->
                                    if (idx != channelIndex && (state.eqShowAll || state.eqOverlayInputs[idx])) {
                                        val pts = BiquadMath.computeChannelResponse(other.peqBands, other.filters, peqBypassed = other.peqBypassed, points = 90)
                                        drawResponsePath(pts, InputCurveColors[idx].copy(alpha = 0.55f), state.eqShowPhase, w, h, 1.5f)
                                    }
                                }
                            } else {
                                state.outputs.forEachIndexed { idx, other ->
                                    if (idx != channelIndex && (state.eqShowAll || state.eqOverlayOutputs[idx])) {
                                        val pts = BiquadMath.computeChannelResponse(other.peqBands, other.filters, peqBypassed = other.peqBypassed, points = 90)
                                        drawResponsePath(pts, OutputCurveColors[idx].copy(alpha = 0.55f), state.eqShowPhase, w, h, 1.5f)
                                    }
                                }
                            }

                            // Active channel response curve
                            drawResponsePath(mainResponse, curveColor, state.eqShowPhase, w, h, 2.6f)

                            // HPF / LPF square handles
                            val hpfX = BiquadMath.freqToX(filters.hpfFreqHz, w)
                            drawRect(
                                color = if (filters.hpfBypassed) Color(0xFFB5C4D1) else Color.White,
                                topLeft = Offset(hpfX - 5.dp.toPx(), h / 2f - 5.dp.toPx()),
                                size = Size(10.dp.toPx(), 10.dp.toPx())
                            )
                            val lpfX = BiquadMath.freqToX(filters.lpfFreqHz, w)
                            drawRect(
                                color = if (filters.lpfBypassed) Color(0xFFB5C4D1).copy(alpha = 0.7f) else Color.White,
                                topLeft = Offset(lpfX - 5.dp.toPx(), h / 2f - 5.dp.toPx()),
                                size = Size(10.dp.toPx(), 10.dp.toPx())
                            )

                            // PEQ band dots
                            bands.forEachIndexed { idx, band ->
                                val bx = BiquadMath.freqToX(band.frequencyHz, w)
                                val by = h * (1f - (band.gainDb.coerceIn(-18f, 18f) + 18f) / 36f)
                                val dotColor = PeqBandColors.getOrElse(idx) { Color.White }
                                val isSelected = idx == selectedBandIdx
                                val radius = if (isSelected) 6.dp.toPx() else 4.2.dp.toPx()
                                drawCircle(
                                    color = if (band.bypassed) Color.Gray else dotColor,
                                    radius = radius,
                                    center = Offset(bx, by)
                                )
                                if (isSelected) {
                                    drawCircle(
                                        color = Color.White,
                                        radius = radius + 1.5.dp.toPx(),
                                        center = Offset(bx, by),
                                        style = Stroke(1.5f)
                                    )
                                }
                            }
                        }

                        // Floating yellow selected-band readout badge (matches screenshots!)
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 42.dp, top = 6.dp)
                                .background(Color(0xBB0C1A24), RoundedCornerShape(3.dp))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "PEQ ${selectedBandIdx + 1}  Q:${"%.2f".format(selectedBand.q)}",
                                color = Color(0xFFFFE44D),
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${formatFrequency(selectedBand.frequencyHz)}  ${formatDb(selectedBand.gainDb)}",
                                color = Color(0xFFFFE44D),
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Bottom freq axis ticks
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 36.dp, top = 1.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf("20Hz", "50Hz", "100Hz", "200Hz", "500Hz", "1KHz", "2KHz", "5KHz", "10KHz", "20KHz").forEach {
                        Text(it, color = GraphAxisText, fontSize = 7.5.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }

            // Bottom Control Section: PEQ Table | PEQ Parameter Faders | HighPass | LowPass | Gain
            val hScroll = rememberScrollState()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.56f)
                    .background(DeckPanelLight, RoundedCornerShape(6.dp))
                    .border(1.dp, DeckBorder, RoundedCornerShape(6.dp))
                    .padding(6.dp)
                    .then(if (!isWide) Modifier.horizontalScroll(hScroll) else Modifier),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Left: PEQ Band Table (8 bands for In, 9 bands for Out)
                Column(
                    modifier = if (isWide) Modifier.weight(0.46f).fillMaxHeight() else Modifier.width(340.dp).fillMaxHeight()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFC2D5EA), RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("PEQ", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = TextDark, modifier = Modifier.width(28.dp))
                        Text("Freq", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = TextDark, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                        Text("Q", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = TextDark, modifier = Modifier.width(38.dp), textAlign = TextAlign.Center)
                        Text("Gain", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = TextDark, modifier = Modifier.width(44.dp), textAlign = TextAlign.Center)
                        Text("Type", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = TextDark, modifier = Modifier.width(66.dp), textAlign = TextAlign.Center)
                        Text("Bypass", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = TextDark, modifier = Modifier.width(50.dp), textAlign = TextAlign.Center)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFFF3F7FB))
                            .border(1.dp, DeckBorder)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        bands.forEachIndexed { idx, band ->
                            val isSelected = idx == selectedBandIdx
                            PeqTableRow(
                                band = band,
                                isSelected = isSelected,
                                onSelect = { onSelectBand(idx) },
                                onTypeChange = { newType -> onUpdateBand(idx) { it.copy(type = newType) } },
                                onToggleBypass = { onUpdateBand(idx) { it.copy(bypassed = !it.bypassed) } }
                            )
                        }
                    }
                }

                // Middle: PEQ Parameter vertical faders (Freq, Q, Gain)
                ConsolePanel(
                    title = "PEQ Parameter (${selectedBandIdx + 1})",
                    modifier = if (isWide) Modifier.weight(0.24f).fillMaxHeight() else Modifier.width(176.dp).fillMaxHeight()
                ) {
                    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        // Log frequency slider 20Hz..20kHz mapped linearly 0..1
                        val logFreq = ((log10(selectedBand.frequencyHz.coerceIn(20f, 20000f)) - log10(20f)) / (log10(20000f) - log10(20f)))
                        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Freq", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = TextDark)
                            VerticalFader(
                                value = logFreq,
                                valueRange = 0f..1f,
                                onValueChange = { norm ->
                                    val hz = 20f * 1000f.pow(norm)
                                    onUpdateBand(selectedBandIdx) { it.copy(frequencyHz = hz.coerceIn(20f, 20000f)) }
                                },
                                contentDescriptionText = "PEQ frequency",
                                modifier = Modifier.fillMaxWidth().weight(1f)
                            )
                            ReadoutBox(formatFrequency(selectedBand.frequencyHz), modifier = Modifier.fillMaxWidth())
                        }
                        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Q", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = TextDark)
                            VerticalFader(
                                value = selectedBand.q,
                                valueRange = 0.4f..16f,
                                onValueChange = { q -> onUpdateBand(selectedBandIdx) { it.copy(q = q) } },
                                contentDescriptionText = "PEQ Q factor",
                                modifier = Modifier.fillMaxWidth().weight(1f)
                            )
                            ReadoutBox("%.2f".format(selectedBand.q), modifier = Modifier.fillMaxWidth())
                        }
                        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Gain", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = TextDark)
                            VerticalFader(
                                value = selectedBand.gainDb,
                                valueRange = -18f..18f,
                                onValueChange = { g -> onUpdateBand(selectedBandIdx) { it.copy(gainDb = g) } },
                                contentDescriptionText = "PEQ gain",
                                modifier = Modifier.fillMaxWidth().weight(1f)
                            )
                            ReadoutBox(formatDb(selectedBand.gainDb), modifier = Modifier.fillMaxWidth())
                        }
                    }
                }

                // HighPass Filter
                FilterStrip(
                    title = "HighPass",
                    freqHz = filters.hpfFreqHz,
                    slope = filters.hpfSlope,
                    bypassed = filters.hpfBypassed,
                    onFreqChange = { hz -> onUpdateFilters { it.copy(hpfFreqHz = hz) } },
                    onSlopeChange = { s -> onUpdateFilters { it.copy(hpfSlope = s) } },
                    onToggleBypass = { onUpdateFilters { it.copy(hpfBypassed = !it.hpfBypassed) } },
                    modifier = if (isWide) Modifier.weight(0.10f).fillMaxHeight() else Modifier.width(86.dp).fillMaxHeight()
                )

                // LowPass Filter
                FilterStrip(
                    title = "LowPass",
                    freqHz = filters.lpfFreqHz,
                    slope = filters.lpfSlope,
                    bypassed = filters.lpfBypassed,
                    onFreqChange = { hz -> onUpdateFilters { it.copy(lpfFreqHz = hz) } },
                    onSlopeChange = { s -> onUpdateFilters { it.copy(lpfSlope = s) } },
                    onToggleBypass = { onUpdateFilters { it.copy(lpfBypassed = !it.lpfBypassed) } },
                    modifier = if (isWide) Modifier.weight(0.10f).fillMaxHeight() else Modifier.width(86.dp).fillMaxHeight()
                )

                // Channel Gain Strip
                ConsolePanel(
                    title = "Gain",
                    modifier = if (isWide) Modifier.weight(0.10f).fillMaxHeight() else Modifier.width(96.dp).fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.Center) {
                            VerticalFader(
                                value = gainDb,
                                valueRange = GAIN_MIN_DB..GAIN_MAX_DB,
                                onValueChange = onGainChange,
                                contentDescriptionText = "$chName gain",
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                            LedMeter(
                                levelDb = if (muted) -60f else meterDb,
                                segments = 14,
                                modifier = Modifier.width(9.dp).fillMaxHeight().padding(vertical = 3.dp)
                            )
                        }
                        ReadoutBox(formatDb(gainDb), modifier = Modifier.fillMaxWidth())
                        ConsoleButton(
                            text = if (inverted) "Invert" else "Normal",
                            onClick = onPhaseToggle,
                            tone = if (inverted) ConsoleButtonTone.AMBER else ConsoleButtonTone.SILVER,
                            visualHeight = 20.dp,
                            fontSizeSp = 9.5f,
                            modifier = Modifier.fillMaxWidth()
                        )
                        ConsoleButton(
                            text = "Mute",
                            onClick = onMuteToggle,
                            tone = if (muted) ConsoleButtonTone.RED else ConsoleButtonTone.SILVER,
                            visualHeight = 20.dp,
                            fontSizeSp = 9.5f,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawResponsePath(
    points: List<BiquadMath.FreqPoint>,
    color: Color,
    showPhase: Boolean,
    width: Float,
    height: Float,
    strokeWidth: Float
) {
    if (points.isEmpty()) return
    val path = Path()
    points.forEachIndexed { idx, pt ->
        val x = BiquadMath.freqToX(pt.freqHz, width)
        val y = if (showPhase) {
            height * (1f - (pt.phaseDeg.coerceIn(-180f, 180f) + 180f) / 360f)
        } else {
            height * (1f - (pt.magDb.coerceIn(-18f, 18f) + 18f) / 36f)
        }
        if (idx == 0) path.moveTo(x, y)
        else if (showPhase && abs(pt.phaseDeg - points[idx - 1].phaseDeg) > 180f) {
            path.moveTo(x, y)
        } else {
            path.lineTo(x, y)
        }
    }
    drawPath(path, color = color, style = Stroke(width = strokeWidth))
}

@Composable
private fun PeqTableRow(
    band: PeqBand,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onTypeChange: (PeqType) -> Unit,
    onToggleBypass: () -> Unit
) {
    var typeExpanded by remember { mutableStateOf(false) }
    val rowBg = if (isSelected) Color(0xFFD5E9FF) else Color(0xFFF6F9FC)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .clickable(onClick = onSelect)
            .padding(horizontal = 3.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box(
            modifier = Modifier
                .width(24.dp)
                .height(18.dp)
                .background(
                    if (isSelected) Color(0xFF2FA839) else Color(0xFF5D92CC),
                    RoundedCornerShape(3.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text("${band.index + 1}", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
        ReadoutBox(
            text = formatFrequency(band.frequencyHz),
            textColor = if (isSelected) Color(0xFF0E6B1A) else TextDark,
            modifier = Modifier.weight(1f)
        )
        ReadoutBox(
            text = "%.2f".format(band.q),
            modifier = Modifier.width(38.dp)
        )
        ReadoutBox(
            text = formatDb(band.gainDb),
            textColor = if (band.gainDb > 0.05f) Color(0xFF0B66B8) else if (band.gainDb < -0.05f) Color(0xFFC22D2D) else TextDark,
            modifier = Modifier.width(44.dp)
        )
        Box(modifier = Modifier.width(66.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White, RoundedCornerShape(3.dp))
                    .border(1.dp, DeckBorder, RoundedCornerShape(3.dp))
                    .clickable { typeExpanded = true }
                    .padding(horizontal = 3.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = band.type.displayName,
                    fontSize = 9.sp,
                    color = TextDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            DropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                PeqType.entries.forEach { t ->
                    DropdownMenuItem(
                        text = { Text(t.displayName, fontSize = 12.sp) },
                        onClick = {
                            onTypeChange(t)
                            typeExpanded = false
                        }
                    )
                }
            }
        }
        ConsoleButton(
            text = if (band.bypassed) "BYP" else "Bypass",
            onClick = onToggleBypass,
            tone = if (band.bypassed) ConsoleButtonTone.RED else ConsoleButtonTone.SILVER,
            visualHeight = 18.dp,
            fontSizeSp = 8.5f,
            modifier = Modifier.width(50.dp)
        )
    }
}

@Composable
private fun FilterStrip(
    title: String,
    freqHz: Float,
    slope: FilterSlope,
    bypassed: Boolean,
    onFreqChange: (Float) -> Unit,
    onSlopeChange: (FilterSlope) -> Unit,
    onToggleBypass: () -> Unit,
    modifier: Modifier = Modifier
) {
    var slopeExpanded by remember { mutableStateOf(false) }
    val logNorm = ((log10(freqHz.coerceIn(19.7f, 20160f)) - log10(19.7f)) / (log10(20160f) - log10(19.7f))).coerceIn(0f, 1f)
    ConsolePanel(title = title, modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            VerticalFader(
                value = logNorm,
                valueRange = 0f..1f,
                onValueChange = { norm ->
                    val hz = 19.7f * (20160f / 19.7f).pow(norm)
                    onFreqChange(hz.coerceIn(19.7f, 20160f))
                },
                contentDescriptionText = "$title frequency",
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
            ReadoutBox(formatFrequency(freqHz), modifier = Modifier.fillMaxWidth())
            Text("Slope", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = TextDark)
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White, RoundedCornerShape(3.dp))
                        .border(1.dp, DeckBorder, RoundedCornerShape(3.dp))
                        .clickable { slopeExpanded = true }
                        .padding(vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(slope.label, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = TextDark)
                }
                DropdownMenu(expanded = slopeExpanded, onDismissRequest = { slopeExpanded = false }) {
                    FilterSlope.entries.forEach { s ->
                        DropdownMenuItem(
                            text = { Text(s.label, fontSize = 12.sp) },
                            onClick = {
                                onSlopeChange(s)
                                slopeExpanded = false
                            }
                        )
                    }
                }
            }
            ConsoleButton(
                text = "Bypass",
                onClick = onToggleBypass,
                tone = if (bypassed) ConsoleButtonTone.RED else ConsoleButtonTone.SILVER,
                visualHeight = 20.dp,
                fontSizeSp = 9.5f,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun RadioPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(if (selected) Color(0xFFFFD84D) else Color.Transparent, RoundedCornerShape(50))
                .border(1.2.dp, Color(0xFFFFD84D), RoundedCornerShape(50))
        )
        Text(
            text = label,
            color = if (selected) Color(0xFFFFD84D) else TextLight,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun OverlayCheckbox(label: String, color: Color, checked: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(if (checked) color else Color.Transparent, RoundedCornerShape(2.dp))
                .border(1.dp, color, RoundedCornerShape(2.dp))
        )
        Text(text = label, color = color, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
