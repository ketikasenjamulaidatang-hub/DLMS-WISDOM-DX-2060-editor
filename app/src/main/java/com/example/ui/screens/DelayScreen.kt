package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DelayUnit
import com.example.model.DspUiState
import com.example.model.MAX_DELAY_MS
import com.example.model.formatDelay
import com.example.ui.components.ConsoleButton
import com.example.ui.components.ConsoleButtonTone
import com.example.ui.components.ConsolePanel
import com.example.ui.components.ReadoutBox
import com.example.ui.components.RotaryDelayKnob
import com.example.ui.components.VerticalFader
import com.example.ui.theme.DeckBorder
import com.example.ui.theme.DeckPanelLight
import com.example.ui.theme.GraphBackground
import com.example.ui.theme.GraphBackgroundDeep
import com.example.ui.theme.InputCurveColors
import com.example.ui.theme.OutputCurveColors
import com.example.ui.theme.TextDark
import com.example.ui.theme.TextLight

@Composable
fun DelayScreen(
    state: DspUiState,
    onInputDelayChange: (Int, Float) -> Unit,
    onOutputDelayChange: (Int, Float) -> Unit,
    onUnitChange: (DelayUnit) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(6.dp)) {
        val isWide = maxWidth >= 680.dp
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Top Dark Input Delay & Output Delay Knob Overview
            Row(
                modifier = Modifier.fillMaxWidth().weight(0.45f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DelayKnobBox(
                    title = "Input Delay",
                    items = state.inputs.mapIndexed { idx, ch ->
                        Triple(ch.name, ch.delayMs, InputCurveColors[idx])
                    },
                    unit = state.delayUnit,
                    modifier = Modifier.weight(0.42f).fillMaxHeight()
                )
                DelayKnobBox(
                    title = "Output Delay",
                    items = state.outputs.mapIndexed { idx, ch ->
                        Triple(ch.name, ch.delayMs, OutputCurveColors[idx])
                    },
                    unit = state.delayUnit,
                    modifier = Modifier.weight(0.58f).fillMaxHeight()
                )
            }

            // Bottom Delay Faders + Unit selector (ms / m / ft)
            val scrollState = rememberScrollState()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.55f)
                    .background(DeckPanelLight, RoundedCornerShape(6.dp))
                    .border(1.dp, DeckBorder, RoundedCornerShape(6.dp))
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(if (!isWide) Modifier.horizontalScroll(scrollState) else Modifier),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Input Delay Group
                    Column(
                        modifier = if (isWide) Modifier.weight(2f).fillMaxHeight() else Modifier.width(156.dp).fillMaxHeight()
                    ) {
                        DelaySectionHeader("Input")
                        Spacer(Modifier.height(4.dp))
                        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            state.inputs.forEachIndexed { idx, ch ->
                                DelayStrip(
                                    name = ch.name,
                                    delayMs = ch.delayMs,
                                    unit = state.delayUnit,
                                    onDelayChange = { onInputDelayChange(idx, it) },
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                            }
                        }
                    }

                    // Output Delay Group (Out1..Out6)
                    Column(
                        modifier = if (isWide) Modifier.weight(6f).fillMaxHeight() else Modifier.width(468.dp).fillMaxHeight()
                    ) {
                        DelaySectionHeader("Output")
                        Spacer(Modifier.height(4.dp))
                        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            state.outputs.forEachIndexed { idx, ch ->
                                DelayStrip(
                                    name = ch.name,
                                    delayMs = ch.delayMs,
                                    unit = state.delayUnit,
                                    onDelayChange = { onOutputDelayChange(idx, it) },
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                            }
                        }
                    }
                }

                // Unit selector panel (ms / m / ft)
                ConsolePanel(
                    title = "Unit",
                    modifier = Modifier.width(66.dp).fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceEvenly,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        DelayUnit.entries.forEach { u ->
                            ConsoleButton(
                                text = u.label,
                                onClick = { onUnitChange(u) },
                                tone = if (state.delayUnit == u) ConsoleButtonTone.GREEN else ConsoleButtonTone.SILVER,
                                visualHeight = 28.dp,
                                fontSizeSp = 11f,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DelaySectionHeader(title: String) {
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
private fun DelayKnobBox(
    title: String,
    items: List<Triple<String, Float, Color>>,
    unit: DelayUnit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(GraphBackground)
            .border(1.dp, Color(0xFF537591), RoundedCornerShape(6.dp))
            .padding(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(GraphBackgroundDeep, RoundedCornerShape(3.dp))
                .padding(vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(title, color = TextLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(4.dp))
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            items.forEach { (name, delayMs, color) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = name,
                        color = color,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(42.dp),
                        maxLines = 1
                    )
                    RotaryDelayKnob(
                        fraction = delayMs / MAX_DELAY_MS,
                        sizeDp = 24.dp
                    )
                    Text(
                        text = formatDelay(delayMs, unit),
                        color = TextLight,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun DelayStrip(
    name: String,
    delayMs: Float,
    unit: DelayUnit,
    onDelayChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    ConsolePanel(title = name, modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            VerticalFader(
                value = delayMs,
                valueRange = 0f..MAX_DELAY_MS,
                onValueChange = onDelayChange,
                contentDescriptionText = "$name delay fader",
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
            ReadoutBox(
                text = formatDelay(delayMs, unit),
                textColor = TextDark,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
