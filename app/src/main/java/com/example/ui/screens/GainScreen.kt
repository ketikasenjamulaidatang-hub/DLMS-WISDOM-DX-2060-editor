package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.BiquadMath
import com.example.model.DspUiState
import com.example.model.GAIN_MAX_DB
import com.example.model.GAIN_MIN_DB
import com.example.model.formatDb
import com.example.ui.components.ConsoleButton
import com.example.ui.components.ConsoleButtonTone
import com.example.ui.components.ConsolePanel
import com.example.ui.components.LedMeter
import com.example.ui.components.ReadoutBox
import com.example.ui.components.VerticalFader
import com.example.ui.theme.DeckBorder
import com.example.ui.theme.DeckHeaderBlue
import com.example.ui.theme.DeckPanelLight
import com.example.ui.theme.DeckPanelMid
import com.example.ui.theme.GraphAxisText
import com.example.ui.theme.GraphBackground
import com.example.ui.theme.GraphBackgroundDeep
import com.example.ui.theme.GraphGridGreen
import com.example.ui.theme.InputCurveColors
import com.example.ui.theme.OutputCurveColors
import com.example.ui.theme.TextDark
import com.example.ui.theme.TextLight

@Composable
fun GainScreen(
    state: DspUiState,
    onInputGainChange: (Int, Float) -> Unit,
    onOutputGainChange: (Int, Float) -> Unit,
    onToggleInputMute: (Int) -> Unit,
    onToggleOutputMute: (Int) -> Unit,
    onToggleInputPhase: (Int) -> Unit,
    onToggleOutputPhase: (Int) -> Unit,
    onToggleInputCurve: (Int) -> Unit,
    onToggleOutputCurve: (Int) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(6.dp)) {
        val isWide = maxWidth >= 680.dp
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Top Graphs Panel (Input & Output side-by-side on wide/landscape, stacked/scrollable on narrow)
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth().weight(0.44f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GainResponseGraph(
                        title = "Input",
                        labels = state.inputs.map { it.name },
                        colors = InputCurveColors,
                        checked = state.showInputCurves,
                        curves = state.inputs.mapIndexed { idx, ch ->
                            remember(ch.peqBands, ch.filters, ch.gainDb, ch.peqBypassed, state.showInputCurves[idx]) {
                                if (state.showInputCurves[idx]) {
                                    BiquadMath.computeChannelResponse(ch.peqBands, ch.filters, ch.gainDb, ch.peqBypassed, includeChannelGain = true, points = 90)
                                } else emptyList()
                            }
                        },
                        onToggle = onToggleInputCurve,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    GainResponseGraph(
                        title = "Output",
                        labels = state.outputs.map { it.name },
                        colors = OutputCurveColors,
                        checked = state.showOutputCurves,
                        curves = state.outputs.mapIndexed { idx, ch ->
                            remember(ch.peqBands, ch.filters, ch.gainDb, ch.peqBypassed, state.showOutputCurves[idx]) {
                                if (state.showOutputCurves[idx]) {
                                    BiquadMath.computeChannelResponse(ch.peqBands, ch.filters, ch.gainDb, ch.peqBypassed, includeChannelGain = true, points = 90)
                                } else emptyList()
                            }
                        },
                        onToggle = onToggleOutputCurve,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth().weight(0.42f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GainResponseGraph(
                        title = "Input",
                        labels = state.inputs.map { it.name },
                        colors = InputCurveColors,
                        checked = state.showInputCurves,
                        curves = state.inputs.mapIndexed { idx, ch ->
                            remember(ch.peqBands, ch.filters, ch.gainDb, ch.peqBypassed, state.showInputCurves[idx]) {
                                if (state.showInputCurves[idx]) {
                                    BiquadMath.computeChannelResponse(ch.peqBands, ch.filters, ch.gainDb, ch.peqBypassed, includeChannelGain = true, points = 80)
                                } else emptyList()
                            }
                        },
                        onToggle = onToggleInputCurve,
                        modifier = Modifier.fillMaxWidth().weight(0.48f)
                    )
                    GainResponseGraph(
                        title = "Output",
                        labels = state.outputs.map { it.name },
                        colors = OutputCurveColors,
                        checked = state.showOutputCurves,
                        curves = state.outputs.mapIndexed { idx, ch ->
                            remember(ch.peqBands, ch.filters, ch.gainDb, ch.peqBypassed, state.showOutputCurves[idx]) {
                                if (state.showOutputCurves[idx]) {
                                    BiquadMath.computeChannelResponse(ch.peqBands, ch.filters, ch.gainDb, ch.peqBypassed, includeChannelGain = true, points = 80)
                                } else emptyList()
                            }
                        },
                        onToggle = onToggleOutputCurve,
                        modifier = Modifier.fillMaxWidth().weight(0.52f)
                    )
                }
            }

            // Bottom Fader Bank (Input InA-InB | Output Out1-Out6)
            val scrollState = rememberScrollState()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.56f)
                    .background(DeckPanelLight, RoundedCornerShape(6.dp))
                    .border(1.dp, DeckBorder, RoundedCornerShape(6.dp))
                    .padding(6.dp)
                    .then(if (!isWide) Modifier.horizontalScroll(scrollState) else Modifier),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Input Group
                Column(
                    modifier = if (isWide) Modifier.weight(2f).fillMaxHeight() else Modifier.width(176.dp).fillMaxHeight()
                ) {
                    GroupSectionHeader(title = "Input")
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        state.inputs.forEachIndexed { idx, ch ->
                            GainChannelStrip(
                                name = ch.name,
                                gainDb = ch.gainDb,
                                meterDb = state.inputMeters.getOrElse(idx) { -60f },
                                inverted = ch.inverted,
                                muted = ch.muted,
                                accentColor = InputCurveColors[idx],
                                testTagPrefix = "in_${idx}",
                                onGainChange = { onInputGainChange(idx, it) },
                                onPhaseToggle = { onToggleInputPhase(idx) },
                                onMuteToggle = { onToggleInputMute(idx) },
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                        }
                    }
                }

                // Output Group (Out1..Out6)
                Column(
                    modifier = if (isWide) Modifier.weight(6f).fillMaxHeight() else Modifier.width(528.dp).fillMaxHeight()
                ) {
                    GroupSectionHeader(title = "Output")
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        state.outputs.forEachIndexed { idx, ch ->
                            GainChannelStrip(
                                name = ch.name,
                                gainDb = ch.gainDb,
                                meterDb = state.outputMeters.getOrElse(idx) { -60f },
                                inverted = ch.inverted,
                                muted = ch.muted,
                                accentColor = OutputCurveColors[idx],
                                testTagPrefix = "out_${idx}",
                                onGainChange = { onOutputGainChange(idx, it) },
                                onPhaseToggle = { onToggleOutputPhase(idx) },
                                onMuteToggle = { onToggleOutputMute(idx) },
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupSectionHeader(title: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF9FBDE0), RoundedCornerShape(3.dp))
            .padding(vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            color = Color(0xFF0E2B4C),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun GainChannelStrip(
    name: String,
    gainDb: Float,
    meterDb: Float,
    inverted: Boolean,
    muted: Boolean,
    accentColor: Color,
    testTagPrefix: String,
    onGainChange: (Float) -> Unit,
    onPhaseToggle: () -> Unit,
    onMuteToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    ConsolePanel(
        title = name,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                VerticalFader(
                    value = gainDb,
                    valueRange = GAIN_MIN_DB..GAIN_MAX_DB,
                    onValueChange = onGainChange,
                    accentColor = Color(0xFF2B4666),
                    contentDescriptionText = "$name gain fader",
                    testTag = "${testTagPrefix}_gain_fader",
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                Spacer(Modifier.width(2.dp))
                LedMeter(
                    levelDb = if (muted) -60f else meterDb,
                    segments = 16,
                    modifier = Modifier.width(10.dp).fillMaxHeight().padding(vertical = 4.dp)
                )
            }
            ReadoutBox(
                text = formatDb(gainDb),
                textColor = if (muted) Color(0xFFCC2323) else TextDark,
                modifier = Modifier.fillMaxWidth()
            )
            ConsoleButton(
                text = if (inverted) "Invert" else "Normal",
                onClick = onPhaseToggle,
                tone = if (inverted) ConsoleButtonTone.AMBER else ConsoleButtonTone.SILVER,
                visualHeight = 22.dp,
                fontSizeSp = 10f,
                testTag = "${testTagPrefix}_phase_btn",
                modifier = Modifier.fillMaxWidth()
            )
            ConsoleButton(
                text = "Mute",
                onClick = onMuteToggle,
                tone = if (muted) ConsoleButtonTone.RED else ConsoleButtonTone.SILVER,
                visualHeight = 22.dp,
                fontSizeSp = 10f,
                testTag = "${testTagPrefix}_mute_btn",
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun GainResponseGraph(
    title: String,
    labels: List<String>,
    colors: List<Color>,
    checked: List<Boolean>,
    curves: List<List<BiquadMath.FreqPoint>>,
    onToggle: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(GraphBackground)
            .border(1.dp, Color(0xFF476985), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        // Header row with title and colored checkboxes
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                color = TextLight,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.width(4.dp))
            labels.forEachIndexed { idx, lbl ->
                val isOn = checked.getOrElse(idx) { false }
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { onToggle(idx) }
                        .padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .background(if (isOn) colors[idx] else Color.Transparent, RoundedCornerShape(2.dp))
                            .border(1.dp, colors[idx], RoundedCornerShape(2.dp))
                    )
                    Text(
                        text = lbl,
                        color = colors[idx],
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Graph Canvas
        Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
            Column(
                modifier = Modifier.fillMaxHeight().width(32.dp).padding(vertical = 2.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                listOf("+18dB", "+12dB", "+6dB", "0dB", "-6dB", "-12dB", "-18dB").forEach { lbl ->
                    Text(
                        text = lbl,
                        color = GraphAxisText,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(GraphBackgroundDeep)
                    .border(0.5.dp, GraphGridGreen)
            ) {
                val w = size.width
                val h = size.height
                // Horizontal dB lines
                for (i in 1..5) {
                    val y = h * i / 6f
                    drawLine(
                        color = if (i == 3) GraphGridGreen else GraphGridGreen.copy(alpha = 0.55f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = if (i == 3) 1.5f else 1f
                    )
                }
                // Vertical log frequency lines (100Hz, 1KHz, 10KHz)
                listOf(100f, 1000f, 10000f).forEach { freq ->
                    val x = BiquadMath.freqToX(freq, w)
                    drawLine(
                        color = GraphGridGreen.copy(alpha = 0.7f),
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 1f
                    )
                }
                // Draw curves
                curves.forEachIndexed { idx, points ->
                    if (points.isNotEmpty()) {
                        val path = Path()
                        points.forEachIndexed { pi, pt ->
                            val x = BiquadMath.freqToX(pt.freqHz, w)
                            val clampedDb = pt.magDb.coerceIn(-18f, 18f)
                            val y = h * (1f - (clampedDb + 18f) / 36f)
                            if (pi == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(path, color = colors[idx], style = Stroke(width = 2.4f))
                    }
                }
            }
        }
        // Bottom freq labels
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 36.dp, top = 1.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("20Hz", "100Hz", "1KHz", "10KHz").forEach { lbl ->
                Text(
                    text = lbl,
                    color = GraphAxisText,
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}
