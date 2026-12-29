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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DspTab
import com.example.model.DspUiState
import com.example.ui.components.ConsoleButton
import com.example.ui.components.ConsoleButtonTone
import com.example.ui.components.ConsolePanel
import com.example.ui.theme.CurveInA
import com.example.ui.theme.CurveInB
import com.example.ui.theme.DeckBorder
import com.example.ui.theme.DeckPanelLight
import com.example.ui.theme.GraphBackground
import com.example.ui.theme.MatrixBlockBottom
import com.example.ui.theme.MatrixBlockTop
import com.example.ui.theme.TextDark

@Composable
fun MatrixScreen(
    state: DspUiState,
    onToggleRoute: (outputIndex: Int, fromInA: Boolean) -> Unit,
    onNavigateTab: (DspTab) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(6.dp)) {
        val isWide = maxWidth >= 680.dp
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Top Signal-Flow Block Diagram
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.56f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(GraphBackground)
                    .border(1.dp, Color(0xFF4F708C), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (!isWide) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left Input Chains (InA, InB)
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .then(if (isWide) Modifier.weight(0.42f) else Modifier.width(300.dp)),
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        InputSignalRow(
                            label = state.inputs[0].name,
                            onJump = onNavigateTab,
                            inputTab = DspTab.IN_A
                        )
                        InputSignalRow(
                            label = state.inputs[1].name,
                            onJump = onNavigateTab,
                            inputTab = DspTab.IN_B
                        )
                    }

                    // Dynamic Routing Lines Canvas (Magenta = InA, Gold = InB)
                    Canvas(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(if (isWide) 64.dp else 48.dp)
                    ) {
                        val w = size.width
                        val h = size.height
                        val inAY = h * 0.30f
                        val inBY = h * 0.70f

                        state.outputs.forEachIndexed { idx, out ->
                            val outY = h * (idx + 0.5f) / 6f
                            if (out.routeFromInA) {
                                drawLine(
                                    color = CurveInA,
                                    start = Offset(0f, inAY),
                                    end = Offset(w, outY),
                                    strokeWidth = 2.4f
                                )
                            } else {
                                drawLine(
                                    color = CurveInA.copy(alpha = 0.14f),
                                    start = Offset(0f, inAY),
                                    end = Offset(w, outY),
                                    strokeWidth = 1f
                                )
                            }
                            if (out.routeFromInB) {
                                drawLine(
                                    color = CurveInB,
                                    start = Offset(0f, inBY),
                                    end = Offset(w, outY),
                                    strokeWidth = 2.4f
                                )
                            } else {
                                drawLine(
                                    color = CurveInB.copy(alpha = 0.14f),
                                    start = Offset(0f, inBY),
                                    end = Offset(w, outY),
                                    strokeWidth = 1f
                                )
                            }
                        }
                    }

                    // Right Output Chains (Out1..Out6)
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .then(if (isWide) Modifier.weight(0.58f) else Modifier.width(340.dp)),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        state.outputs.forEachIndexed { idx, out ->
                            val outTab = DspTab.entries[DspTab.OUT_1.ordinal + idx]
                            OutputSignalRow(
                                label = out.name,
                                isMuted = out.muted,
                                onJump = onNavigateTab,
                                outputTab = outTab
                            )
                        }
                    }
                }
            }

            // Bottom Routing Toggle Buttons (Out1..Out6 columns with InA / InB toggles)
            val scrollState = rememberScrollState()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.44f)
                    .background(DeckPanelLight, RoundedCornerShape(6.dp))
                    .border(1.dp, DeckBorder, RoundedCornerShape(6.dp))
                    .padding(10.dp)
                    .then(if (!isWide) Modifier.horizontalScroll(scrollState) else Modifier),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
            ) {
                state.outputs.forEachIndexed { idx, out ->
                    ConsolePanel(
                        title = out.name,
                        modifier = if (isWide) Modifier.weight(1f).fillMaxHeight() else Modifier.width(104.dp).fillMaxHeight()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceEvenly,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ConsoleButton(
                                text = state.inputs[0].name,
                                onClick = { onToggleRoute(idx, true) },
                                tone = if (out.routeFromInA) ConsoleButtonTone.GREEN else ConsoleButtonTone.SILVER,
                                visualHeight = 32.dp,
                                fontSizeSp = 11f,
                                testTag = "matrix_out_${idx}_inA",
                                modifier = Modifier.fillMaxWidth()
                            )
                            ConsoleButton(
                                text = state.inputs[1].name,
                                onClick = { onToggleRoute(idx, false) },
                                tone = if (out.routeFromInB) ConsoleButtonTone.GREEN else ConsoleButtonTone.SILVER,
                                visualHeight = 32.dp,
                                fontSizeSp = 11f,
                                testTag = "matrix_out_${idx}_inB",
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
private fun InputSignalRow(
    label: String,
    inputTab: DspTab,
    onJump: (DspTab) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        SignalEndCap(label = label, onClick = { onJump(inputTab) }, modifier = Modifier.width(50.dp))
        SignalBlock("GAIN", { onJump(DspTab.GAIN) }, Modifier.weight(1f))
        SignalBlock("GATE", { onJump(DspTab.GATE) }, Modifier.weight(1f))
        SignalBlock("HP/LP", { onJump(inputTab) }, Modifier.weight(1f))
        SignalBlock("PEQ", { onJump(inputTab) }, Modifier.weight(1f))
        SignalBlock("PHASE", { onJump(DspTab.GAIN) }, Modifier.weight(1f))
        SignalBlock("DELAY", { onJump(DspTab.DELAY) }, Modifier.weight(1f))
    }
}

@Composable
private fun OutputSignalRow(
    label: String,
    isMuted: Boolean,
    outputTab: DspTab,
    onJump: (DspTab) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        SignalBlock("XOVER", { onJump(outputTab) }, Modifier.weight(1f))
        SignalBlock("PEQ", { onJump(outputTab) }, Modifier.weight(1f))
        SignalBlock("GAIN", { onJump(DspTab.GAIN) }, Modifier.weight(1f))
        SignalBlock("COMP", { onJump(DspTab.COMP) }, Modifier.weight(1f))
        SignalBlock("PHASE", { onJump(DspTab.GAIN) }, Modifier.weight(1f))
        SignalBlock("DELAY", { onJump(DspTab.DELAY) }, Modifier.weight(1f))
        SignalBlock(
            text = "MUTE",
            onClick = { onJump(DspTab.GAIN) },
            modifier = Modifier.weight(1f),
            alert = isMuted
        )
        Spacer(Modifier.width(2.dp))
        SignalEndCap(label = label, onClick = { onJump(outputTab) }, modifier = Modifier.width(48.dp))
    }
}

@Composable
private fun SignalEndCap(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(22.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(Color(0xFFEBF2F7))
            .border(1.dp, Color(0xFF9EB3C7), RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = TextDark,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SignalBlock(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    alert: Boolean = false
) {
    Box(
        modifier = modifier
            .height(22.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(
                Brush.verticalGradient(
                    if (alert) listOf(Color(0xFFFF6666), Color(0xFFB81E1E))
                    else listOf(MatrixBlockTop, MatrixBlockBottom)
                )
            )
            .border(0.8.dp, Color(0xFF5DC4D4), RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 7.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}
