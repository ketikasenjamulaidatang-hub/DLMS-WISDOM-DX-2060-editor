package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ConnectionStatus
import com.example.ui.theme.ButtonAmberBottom
import com.example.ui.theme.ButtonAmberTop
import com.example.ui.theme.ButtonBorder
import com.example.ui.theme.ButtonGreenBottom
import com.example.ui.theme.ButtonGreenTop
import com.example.ui.theme.ButtonRedBottom
import com.example.ui.theme.ButtonRedTop
import com.example.ui.theme.ButtonSilverBottom
import com.example.ui.theme.ButtonSilverTop
import com.example.ui.theme.ButtonTealBottom
import com.example.ui.theme.ButtonTealTop
import com.example.ui.theme.DeckBorder
import com.example.ui.theme.DeckHeaderBlue
import com.example.ui.theme.DeckHeaderBlueLight
import com.example.ui.theme.DeckHeaderText
import com.example.ui.theme.DeckPanelLight
import com.example.ui.theme.DeckPanelMid
import com.example.ui.theme.FaderCapDark
import com.example.ui.theme.FaderCapHighlight
import com.example.ui.theme.FaderSlot
import com.example.ui.theme.FaderSlotInner
import com.example.ui.theme.FaderTick
import com.example.ui.theme.MeterGreen
import com.example.ui.theme.MeterOff
import com.example.ui.theme.MeterRed
import com.example.ui.theme.MeterYellow
import com.example.ui.theme.TextDark
import com.example.ui.theme.TextLight
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class ConsoleButtonTone {
    SILVER,
    GREEN,
    RED,
    TEAL,
    AMBER
}

@Composable
fun ConsoleButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: ConsoleButtonTone = ConsoleButtonTone.SILVER,
    enabled: Boolean = true,
    testTag: String? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
    visualHeight: Dp = 28.dp,
    fontSizeSp: Float = 11f
) {
    val (topColor, bottomColor, textColor) = when (tone) {
        ConsoleButtonTone.SILVER -> Triple(ButtonSilverTop, ButtonSilverBottom, TextDark)
        ConsoleButtonTone.GREEN -> Triple(ButtonGreenTop, ButtonGreenBottom, Color(0xFF062E08))
        ConsoleButtonTone.RED -> Triple(ButtonRedTop, ButtonRedBottom, Color.White)
        ConsoleButtonTone.TEAL -> Triple(ButtonTealTop, ButtonTealBottom, Color.White)
        ConsoleButtonTone.AMBER -> Triple(ButtonAmberTop, ButtonAmberBottom, TextDark)
    }
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 2.dp, horizontal = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(visualHeight)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            if (enabled) topColor else ButtonSilverTop.copy(alpha = 0.5f),
                            if (enabled) bottomColor else ButtonSilverBottom.copy(alpha = 0.5f)
                        )
                    )
                )
                .border(1.dp, if (tone == ConsoleButtonTone.TEAL) Color(0xFF0B3C52) else ButtonBorder, shape)
                .padding(contentPadding),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                color = if (enabled) textColor else textColor.copy(alpha = 0.5f),
                fontSize = fontSizeSp.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun ConsolePanel(
    title: String,
    modifier: Modifier = Modifier,
    headerAccent: Color? = null,
    onHeaderClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(6.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(listOf(DeckPanelLight, DeckPanelMid))
            )
            .border(1.dp, DeckBorder, shape)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        if (headerAccent != null) {
                            listOf(headerAccent.copy(alpha = 0.85f), headerAccent)
                        } else {
                            listOf(DeckHeaderBlueLight, DeckHeaderBlue)
                        }
                    )
                )
                .then(
                    if (onHeaderClick != null) {
                        Modifier.minimumInteractiveComponentSize().clickable(onClick = onHeaderClick)
                    } else Modifier
                )
                .padding(horizontal = 6.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = title,
                color = if (headerAccent != null) Color.White else DeckHeaderText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
        ) {
            content()
        }
    }
}

@Composable
fun VerticalFader(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = FaderCapDark,
    contentDescriptionText: String = "Fader",
    testTag: String? = null
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentRange by rememberUpdatedState(valueRange)
    var dragHeight by remember { mutableFloatStateOf(1f) }

    Box(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .semantics { contentDescription = contentDescriptionText }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    val pad = 12f
                    val usable = (size.height - pad * 2f).coerceAtLeast(1f)
                    val norm = 1f - ((offset.y - pad) / usable).coerceIn(0f, 1f)
                    currentOnChange(currentRange.start + norm * (currentRange.endInclusive - currentRange.start))
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectDragGestures(
                    onDragStart = { offset ->
                        dragHeight = size.height.toFloat()
                        val pad = 12f
                        val usable = (dragHeight - pad * 2f).coerceAtLeast(1f)
                        val norm = 1f - ((offset.y - pad) / usable).coerceIn(0f, 1f)
                        currentOnChange(currentRange.start + norm * (currentRange.endInclusive - currentRange.start))
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val pad = 12f
                        val usable = (size.height - pad * 2f).coerceAtLeast(1f)
                        val norm = 1f - ((change.position.y - pad) / usable).coerceIn(0f, 1f)
                        currentOnChange(currentRange.start + norm * (currentRange.endInclusive - currentRange.start))
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val padY = 12.dp.toPx().coerceAtMost(h * 0.14f)
            val trackH = (h - padY * 2f).coerceAtLeast(10f)

            // Horizontal tick marks on both sides
            val tickCount = 12
            for (i in 0..tickCount) {
                val y = padY + (trackH * i / tickCount)
                val major = i % 3 == 0
                val halfSpan = if (major) 10.dp.toPx() else 6.dp.toPx()
                drawLine(
                    color = FaderTick,
                    start = Offset(cx - halfSpan - 3.dp.toPx(), y),
                    end = Offset(cx - 4.dp.toPx(), y),
                    strokeWidth = if (major) 1.5f else 1f
                )
                drawLine(
                    color = FaderTick,
                    start = Offset(cx + 4.dp.toPx(), y),
                    end = Offset(cx + halfSpan + 3.dp.toPx(), y),
                    strokeWidth = if (major) 1.5f else 1f
                )
            }

            // Recessed slot
            val slotW = 5.dp.toPx()
            drawRoundRect(
                color = FaderSlot,
                topLeft = Offset(cx - slotW / 2f - 0.5f, padY),
                size = Size(slotW + 1f, trackH),
                cornerRadius = CornerRadius(3f, 3f)
            )
            drawRoundRect(
                color = FaderSlotInner,
                topLeft = Offset(cx - slotW / 2f + 1f, padY + 1f),
                size = Size(slotW - 2f, trackH - 2f),
                cornerRadius = CornerRadius(2f, 2f)
            )

            // Metallic fader cap
            val capW = (w * 0.52f).coerceIn(18.dp.toPx(), 28.dp.toPx())
            val capH = 22.dp.toPx().coerceAtMost(h * 0.25f)
            val capCenterY = padY + (1f - fraction) * trackH
            val capTop = capCenterY - capH / 2f

            // Subtle drop shadow
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.28f),
                topLeft = Offset(cx - capW / 2f + 1.5f, capTop + 2f),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(FaderCapHighlight, accentColor, Color(0xFF1A2A3D)),
                    startY = capTop,
                    endY = capTop + capH
                ),
                topLeft = Offset(cx - capW / 2f, capTop),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
            drawRoundRect(
                color = Color(0xFF9EB4CC),
                topLeft = Offset(cx - capW / 2f, capTop),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                style = Stroke(width = 1f)
            )
            // White center line on cap
            drawLine(
                color = Color(0xFFEAF3FC),
                start = Offset(cx - capW * 0.42f, capCenterY),
                end = Offset(cx + capW * 0.42f, capCenterY),
                strokeWidth = 2f
            )
        }
    }
}

@Composable
fun LedMeter(
    levelDb: Float,
    modifier: Modifier = Modifier,
    segments: Int = 18
) {
    val norm = ((levelDb + 55f) / 70f).coerceIn(0f, 1f)
    val litCount = (norm * segments).toInt()
    Box(
        modifier = modifier
            .background(Color(0xFF0E1A22), RoundedCornerShape(2.dp))
            .border(1.dp, Color(0xFF455B70), RoundedCornerShape(2.dp))
            .padding(1.5.dp)
            .semantics { contentDescription = "Level meter" }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val gap = 1.5.dp.toPx()
            val segH = ((size.height - gap * (segments - 1)) / segments).coerceAtLeast(1f)
            for (i in 0 until segments) {
                val fromBottom = segments - 1 - i
                val isLit = fromBottom < litCount
                val segColor = when {
                    fromBottom >= segments - 2 -> MeterRed
                    fromBottom >= segments - 6 -> MeterYellow
                    else -> MeterGreen
                }
                val top = i * (segH + gap)
                drawRect(
                    color = if (isLit) segColor else MeterOff.copy(alpha = 0.7f),
                    topLeft = Offset(0f, top),
                    size = Size(size.width, segH)
                )
            }
        }
    }
}

@Composable
fun ReadoutBox(
    text: String,
    modifier: Modifier = Modifier,
    textColor: Color = TextDark,
    onClick: (() -> Unit)? = null
) {
    Box(
        modifier = modifier
            .background(Color(0xFFF6F9FC), RoundedCornerShape(3.dp))
            .border(1.dp, Color(0xFF8FA4BA), RoundedCornerShape(3.dp))
            .then(
                if (onClick != null) {
                    Modifier.minimumInteractiveComponentSize().clickable(onClick = onClick)
                } else Modifier
            )
            .padding(horizontal = 4.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun RotaryDelayKnob(
    fraction: Float,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 28.dp
) {
    val clamped = fraction.coerceIn(0f, 1f)
    Canvas(
        modifier = modifier
            .size(sizeDp)
            .semantics { contentDescription = "Delay indicator knob" }
    ) {
        val r = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)

        // Outer metallic ring
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFEC6E), Color(0xFFB58C13), Color(0xFF543F06)),
                center = Offset(center.x - r * 0.2f, center.y - r * 0.2f),
                radius = r * 1.1f
            ),
            radius = r,
            center = center
        )
        // Inner dark dial face
        drawCircle(
            color = Color(0xFF1E252C),
            radius = r * 0.72f,
            center = center
        )
        // Pointer dot rotating from -225 deg to +45 deg
        val angleDeg = 135f + clamped * 270f
        val rad = angleDeg * (PI / 180.0)
        val pEnd = Offset(
            center.x + (r * 0.56f * cos(rad)).toFloat(),
            center.y + (r * 0.56f * sin(rad)).toFloat()
        )
        drawLine(
            color = Color(0xFFFFE54C),
            start = center,
            end = pEnd,
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = Color(0xFF7AE8FF),
            radius = 2.dp.toPx(),
            center = pEnd
        )
    }
}

@Composable
fun StatusIndicatorPill(
    status: ConnectionStatus,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = when (status) {
        ConnectionStatus.ONLINE -> Color(0xFF178A28)
        ConnectionStatus.DEMO -> Color(0xFFB87F12)
        ConnectionStatus.SCANNING -> Color(0xFF1C6F9E)
        ConnectionStatus.OFFLINE -> Color(0xFF103146)
    }
    val dotColor = when (status) {
        ConnectionStatus.ONLINE -> Color(0xFF4CFF63)
        ConnectionStatus.DEMO -> Color(0xFFFFDF59)
        ConnectionStatus.SCANNING -> Color(0xFF5CE1FF)
        ConnectionStatus.OFFLINE -> Color(0xFFFF6868)
    }
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("status_connect_button")
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(bgColor)
                .border(1.dp, Color(0xFF5FA2C4), RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(dotColor, RoundedCornerShape(50))
            )
            Text(
                text = label,
                color = TextLight,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun MeterScaleLabels(modifier: Modifier = Modifier) {
    val labels = listOf("Limit", "Clip", "+12dB", "+5dB", "+0dB", "-5dB", "-10dB", "-20dB", "-30dB", "-50dB")
    Column(
        modifier = modifier.fillMaxHeight(),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.End
    ) {
        labels.forEach { lbl ->
            Text(
                text = lbl,
                color = when (lbl) {
                    "Limit", "Clip" -> Color(0xFFFF7A7A)
                    "+12dB", "+5dB" -> Color(0xFFFFDE6B)
                    else -> Color(0xFFDCE8F2)
                },
                fontSize = 8.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1
            )
        }
    }
}
