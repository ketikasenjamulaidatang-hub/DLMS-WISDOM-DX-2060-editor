package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DspUiState
import com.example.model.GateSettings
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
import com.example.ui.theme.TextDark
import com.example.ui.theme.TextLight

@Composable
fun GateScreen(
    state: DspUiState,
    onSelectInput: (Int) -> Unit,
    onUpdateGate: (Int, (GateSettings) -> GateSettings) -> Unit
) {
    val activeIdx = state.selectedGateInput.coerceIn(0, 1)
    val activeChannel = state.inputs[activeIdx]

    Column(
        modifier = Modifier.fillMaxSize().padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Top Gate Transfer Curve Panel
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.46f)
                .clip(RoundedCornerShape(6.dp))
                .background(GraphBackground)
                .border(1.dp, Color(0xFF476985), RoundedCornerShape(6.dp))
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Left meter for active input
            Column(
                modifier = Modifier.fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(activeChannel.name, color = TextLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    MeterScaleLabels(modifier = Modifier.width(28.dp))
                    LedMeter(levelDb = state.inputMeters.getOrElse(activeIdx) { -60f }, modifier = Modifier.width(12.dp).fillMaxHeight())
                }
            }

            // Center transfer curve graph
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "${activeChannel.name} Gate",
                        color = TextLight,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(2.dp))
                Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    Column(
                        modifier = Modifier.fillMaxHeight().width(28.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End
                    ) {
                        listOf("20", "0", "-20", "-40", "-60", "-80", "-100").forEach {
                            Text(it, color = Color(0xFFFFDA5E), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(GraphBackgroundDeep)
                            .border(0.5.dp, GraphGridGreen)
                            .pointerInput(activeIdx) {
                                detectDragGestures { change, _ ->
                                    change.consume()
                                    val xNorm = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    val db = (-100f + xNorm * 120f).coerceIn(-90f, 0f)
                                    onUpdateGate(activeIdx) { it.copy(thresholdDb = db) }
                                }
                            }
                    ) {
                        val w = size.width
                        val h = size.height
                        for (i in 1..5) {
                            val y = h * i / 6f
                            drawLine(GraphGridGreen.copy(alpha = 0.65f), Offset(0f, y), Offset(w, y), 1f)
                            val x = w * i / 6f
                            drawLine(GraphGridGreen.copy(alpha = 0.65f), Offset(x, 0f), Offset(x, h), 1f)
                        }

                        // Gate curve from threshold to (+20,+20)
                        val thrDb = activeChannel.gate.thresholdDb.coerceIn(-100f, 20f)
                        val tx = ((thrDb + 100f) / 120f) * w
                        val ty = h - ((thrDb + 100f) / 120f) * h
                        val path = Path().apply {
                            moveTo(tx, h)
                            lineTo(tx, ty)
                            lineTo(w, 0f)
                        }
                        drawPath(path, color = Color.White, style = Stroke(width = 2.6f))
                        // Pink threshold handle dot
                        drawCircle(Color(0xFFFF9A9E), radius = 6.dp.toPx(), center = Offset(tx, ty))
                        drawCircle(Color.White, radius = 6.dp.toPx(), center = Offset(tx, ty), style = Stroke(1.5f))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 32.dp, top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf("-100", "-80", "-60", "-40", "-20", "0", "20").forEach {
                        Text(it, color = Color(0xFFFFDA5E), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }

            // Right InA & InB meters
            Row(
                modifier = Modifier.fillMaxHeight(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                state.inputs.forEachIndexed { idx, ch ->
                    Column(
                        modifier = Modifier.fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(ch.name, color = TextLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(2.dp))
                        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            MeterScaleLabels(modifier = Modifier.width(24.dp))
                            LedMeter(levelDb = state.inputMeters.getOrElse(idx) { -60f }, modifier = Modifier.width(10.dp).fillMaxHeight())
                        }
                    }
                }
            }
        }

        // Bottom Gate Cards for InA and InB
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.54f)
                .background(DeckPanelLight, RoundedCornerShape(6.dp))
                .border(1.dp, DeckBorder, RoundedCornerShape(6.dp))
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)
        ) {
            state.inputs.forEachIndexed { idx, ch ->
                val isSelected = idx == activeIdx
                ConsolePanel(
                    title = ch.name,
                    headerAccent = if (isSelected) Color(0xFF2873B8) else null,
                    onHeaderClick = { onSelectInput(idx) },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                ) {
                    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            GateParamFader(
                                label = "Threshold",
                                value = ch.gate.thresholdDb,
                                range = -90f..0f,
                                readout = "%.1fdB".format(ch.gate.thresholdDb),
                                onChange = { v -> onUpdateGate(idx) { it.copy(thresholdDb = v) } },
                                modifier = Modifier.weight(1f)
                            )
                            GateParamFader(
                                label = "Attack",
                                value = ch.gate.attackMs,
                                range = 1f..1000f,
                                readout = "${ch.gate.attackMs.toInt()}ms",
                                onChange = { v -> onUpdateGate(idx) { it.copy(attackMs = v) } },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            GateParamFader(
                                label = "Hold",
                                value = ch.gate.holdMs,
                                range = 10f..2000f,
                                readout = "${ch.gate.holdMs.toInt()}ms",
                                onChange = { v -> onUpdateGate(idx) { it.copy(holdMs = v) } },
                                modifier = Modifier.weight(1f)
                            )
                            GateParamFader(
                                label = "Release",
                                value = ch.gate.releaseMs,
                                range = 10f..2000f,
                                readout = "${ch.gate.releaseMs.toInt()}ms",
                                onChange = { v -> onUpdateGate(idx) { it.copy(releaseMs = v) } },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GateParamFader(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    readout: String,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            color = TextDark,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        VerticalFader(
            value = value,
            valueRange = range,
            onValueChange = onChange,
            contentDescriptionText = "$label fader",
            modifier = Modifier.fillMaxWidth().weight(1f)
        )
        ReadoutBox(text = readout, modifier = Modifier.fillMaxWidth())
    }
}
