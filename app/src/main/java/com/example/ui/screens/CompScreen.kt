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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.example.model.CompSettings
import com.example.model.DspUiState
import com.example.model.formatRatio
import com.example.ui.components.ConsoleButton
import com.example.ui.components.ConsolePanel
import com.example.ui.components.LedMeter
import com.example.ui.components.MeterScaleLabels
import com.example.ui.components.ReadoutBox
import com.example.ui.components.VerticalFader
import com.example.ui.theme.DeckBorder
import com.example.ui.theme.DeckPanelLight
import com.example.ui.theme.GraphBackground
import com.example.ui.theme.GraphBackgroundDeep
import com.example.ui.theme.GraphGridGreen
import com.example.ui.theme.OutputCurveColors
import com.example.ui.theme.TextDark
import com.example.ui.theme.TextLight

@Composable
fun CompScreen(
    state: DspUiState,
    onSelectOutput: (Int) -> Unit,
    onUpdateComp: (Int, (CompSettings) -> CompSettings) -> Unit
) {
    val activeIdx = state.selectedCompOutput.coerceIn(0, 5)
    val activeCh = state.outputs[activeIdx]

    BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(6.dp)) {
        val isWide = maxWidth >= 700.dp
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Top Compressor Transfer Curve + Out1..Out6 meters
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.43f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(GraphBackground)
                    .border(1.dp, Color(0xFF476985), RoundedCornerShape(6.dp))
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Active meter on left
                Column(
                    modifier = Modifier.fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(activeCh.name, color = TextLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        MeterScaleLabels(modifier = Modifier.width(26.dp))
                        LedMeter(levelDb = state.outputMeters.getOrElse(activeIdx) { -60f }, modifier = Modifier.width(10.dp).fillMaxHeight())
                    }
                }

                // Transfer curve Canvas
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "${activeCh.name} Compressor",
                            color = TextLight,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        Column(
                            modifier = Modifier.fillMaxHeight().width(26.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.End
                        ) {
                            listOf("20", "0", "-20", "-40", "-60", "-80", "-100").forEach {
                                Text(it, color = Color(0xFFFFDA5E), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                        Spacer(Modifier.width(3.dp))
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
                                        val thr = (-100f + xNorm * 120f).coerceIn(-40f, 20f)
                                        onUpdateComp(activeIdx) { it.copy(thresholdDb = thr) }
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

                            val thr = activeCh.comp.thresholdDb
                            val ratio = activeCh.comp.ratio.coerceAtLeast(1f)
                            val knee = activeCh.comp.kneeDb.coerceAtLeast(0f)
                            val path = Path()
                            val steps = 60
                            for (s in 0..steps) {
                                val inDb = -100f + (s.toFloat() / steps) * 120f
                                val outDb = when {
                                    knee > 0.1f && inDb > (thr - knee / 2f) && inDb < (thr + knee / 2f) -> {
                                        val diff = inDb - thr + knee / 2f
                                        inDb + ((1f / ratio) - 1f) * (diff * diff) / (2f * knee)
                                    }
                                    inDb > thr -> thr + (inDb - thr) / ratio
                                    else -> inDb
                                }.coerceIn(-100f, 20f)
                                val x = ((inDb + 100f) / 120f) * w
                                val y = h - ((outDb + 100f) / 120f) * h
                                if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            drawPath(path, color = Color.White, style = Stroke(width = 2.6f))
                            val tx = ((thr + 100f) / 120f) * w
                            val ty = h - ((thr + 100f) / 120f) * h
                            drawCircle(OutputCurveColors[activeIdx], radius = 5.dp.toPx(), center = Offset(tx, ty))
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 29.dp, top = 1.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf("-100", "-80", "-60", "-40", "-20", "0", "20").forEach {
                            Text(it, color = Color(0xFFFFDA5E), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }

                // Right bank of 6 output meters (clickable to select output)
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxHeight(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        state.outputs.forEachIndexed { idx, ch ->
                            Column(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .clickable { onSelectOutput(idx) }
                                    .background(if (idx == activeIdx) Color.White.copy(alpha = 0.08f) else Color.Transparent, RoundedCornerShape(3.dp))
                                    .padding(horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(ch.name, color = if (idx == activeIdx) OutputCurveColors[idx] else TextLight, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                LedMeter(levelDb = state.outputMeters.getOrElse(idx) { -60f }, modifier = Modifier.width(8.dp).weight(1f))
                            }
                        }
                    }
                }
            }

            // Bottom 6 Compressor Strip Cards (Out1..Out6)
            val scrollState = rememberScrollState()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.57f)
                    .background(DeckPanelLight, RoundedCornerShape(6.dp))
                    .border(1.dp, DeckBorder, RoundedCornerShape(6.dp))
                    .padding(6.dp)
                    .then(if (!isWide) Modifier.horizontalScroll(scrollState) else Modifier),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                state.outputs.forEachIndexed { idx, ch ->
                    val isSelected = idx == activeIdx
                    ConsolePanel(
                        title = ch.name,
                        headerAccent = if (isSelected) Color(0xFF2873B8) else null,
                        onHeaderClick = { onSelectOutput(idx) },
                        modifier = if (isWide) Modifier.weight(1f).fillMaxHeight() else Modifier.width(122.dp).fillMaxHeight()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            // Top row: Threshold + Attack faders
                            Row(
                                modifier = Modifier.fillMaxWidth().weight(0.52f),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("Thresh", color = TextDark, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    VerticalFader(
                                        value = ch.comp.thresholdDb,
                                        valueRange = -40f..20f,
                                        onValueChange = { v -> onUpdateComp(idx) { it.copy(thresholdDb = v) } },
                                        contentDescriptionText = "${ch.name} threshold",
                                        modifier = Modifier.weight(1f).fillMaxWidth()
                                    )
                                    ReadoutBox("%.1fdB".format(ch.comp.thresholdDb), modifier = Modifier.fillMaxWidth())
                                }
                                Column(
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("Attack", color = TextDark, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    VerticalFader(
                                        value = ch.comp.attackMs,
                                        valueRange = 1f..200f,
                                        onValueChange = { v -> onUpdateComp(idx) { it.copy(attackMs = v) } },
                                        contentDescriptionText = "${ch.name} attack",
                                        modifier = Modifier.weight(1f).fillMaxWidth()
                                    )
                                    ReadoutBox("${ch.comp.attackMs.toInt()}ms", modifier = Modifier.fillMaxWidth())
                                }
                            }

                            // Bottom row: Ratio + Knee steppers | Release fader
                            Row(
                                modifier = Modifier.fillMaxWidth().weight(0.48f),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    Text("Ratio", color = TextDark, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                                        ConsoleButton("-", {
                                            onUpdateComp(idx) {
                                                val steps = listOf(1f, 1.5f, 2f, 3f, 4f, 6f, 8f, 10f, 12f, 16f, 20f)
                                                val prev = steps.lastOrNull { s -> s < it.ratio - 0.05f } ?: 1f
                                                it.copy(ratio = prev)
                                            }
                                        }, visualHeight = 20.dp, fontSizeSp = 10f, modifier = Modifier.weight(1f))
                                        ConsoleButton("+", {
                                            onUpdateComp(idx) {
                                                val steps = listOf(1f, 1.5f, 2f, 3f, 4f, 6f, 8f, 10f, 12f, 16f, 20f)
                                                val next = steps.firstOrNull { s -> s > it.ratio + 0.05f } ?: 20f
                                                it.copy(ratio = next)
                                            }
                                        }, visualHeight = 20.dp, fontSizeSp = 10f, modifier = Modifier.weight(1f))
                                    }
                                    ReadoutBox(formatRatio(ch.comp.ratio), modifier = Modifier.fillMaxWidth())
                                    Text("Knee", color = TextDark, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                                        ConsoleButton("-", {
                                            onUpdateComp(idx) { it.copy(kneeDb = (it.kneeDb - 1f).coerceIn(0f, 12f)) }
                                        }, visualHeight = 20.dp, fontSizeSp = 10f, modifier = Modifier.weight(1f))
                                        ConsoleButton("+", {
                                            onUpdateComp(idx) { it.copy(kneeDb = (it.kneeDb + 1f).coerceIn(0f, 12f)) }
                                        }, visualHeight = 20.dp, fontSizeSp = 10f, modifier = Modifier.weight(1f))
                                    }
                                    ReadoutBox("${ch.comp.kneeDb.toInt()}dB", modifier = Modifier.fillMaxWidth())
                                }
                                Column(
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("Release", color = TextDark, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    VerticalFader(
                                        value = ch.comp.releaseMs,
                                        valueRange = 10f..2000f,
                                        onValueChange = { v -> onUpdateComp(idx) { it.copy(releaseMs = v) } },
                                        contentDescriptionText = "${ch.name} release",
                                        modifier = Modifier.weight(1f).fillMaxWidth()
                                    )
                                    ReadoutBox("${ch.comp.releaseMs.toInt()}ms", modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
