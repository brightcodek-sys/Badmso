package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ChalkMuted
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.PitchBorder
import com.example.ui.theme.PitchCard
import com.example.ui.theme.PitchObsidian
import com.example.ui.theme.TurboCyan
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

/**
 * Multi-touch virtual analog thumbstick with radial deadzone ring, directional vector arc,
 * smooth spring return on release, and normalized (-1f..1f) telemetry badge.
 */
@Composable
fun AnalogThumbstick(
    normalizedX: Float,
    normalizedY: Float,
    deadzone: Float,
    accentColor: Color,
    onStickChanged: (rawX: Float, rawY: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val stickCd = stringResource(R.string.cd_virtual_thumbstick)
    var isDragging by remember { mutableStateOf(false) }
    var dragRawX by remember { mutableFloatStateOf(0f) }
    var dragRawY by remember { mutableFloatStateOf(0f) }

    val displayX by animateFloatAsState(
        targetValue = if (isDragging) dragRawX else 0f,
        animationSpec = if (isDragging) {
            spring(stiffness = Spring.StiffnessHigh, dampingRatio = Spring.DampingRatioNoBouncy)
        } else {
            spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.62f)
        },
        label = "thumbstick_x"
    )
    val displayY by animateFloatAsState(
        targetValue = if (isDragging) dragRawY else 0f,
        animationSpec = if (isDragging) {
            spring(stiffness = Spring.StiffnessHigh, dampingRatio = Spring.DampingRatioNoBouncy)
        } else {
            spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.62f)
        },
        label = "thumbstick_y"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f, fill = false)
                .widthIn(max = 228.dp)
                .aspectRatio(1f)
                .semantics { contentDescription = stickCd }
                .testTag("virtual_thumbstick")
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val activePointerId = down.id
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val maxRadius = (min(size.width, size.height) / 2f) * 0.72f

                        fun emitFromPosition(pos: Offset) {
                            val dx = pos.x - center.x
                            val dy = pos.y - center.y
                            val dist = hypot(dx, dy)
                            val clampedDist = dist.coerceAtMost(maxRadius)
                            val rawX = if (dist > 0f && maxRadius > 0f) (dx / dist) * (clampedDist / maxRadius) else 0f
                            val rawY = if (dist > 0f && maxRadius > 0f) (dy / dist) * (clampedDist / maxRadius) else 0f
                            dragRawX = rawX
                            dragRawY = rawY
                            onStickChanged(rawX, rawY)
                        }

                        isDragging = true
                        emitFromPosition(down.position)
                        down.consume()

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == activePointerId } ?: break
                            if (!change.pressed) {
                                isDragging = false
                                dragRawX = 0f
                                dragRawY = 0f
                                onStickChanged(0f, 0f)
                                change.consume()
                                break
                            }
                            if (change.positionChange() != Offset.Zero) {
                                emitFromPosition(change.position)
                                change.consume()
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val outerRadius = min(size.width, size.height) / 2f
                val trackRadius = outerRadius * 0.72f
                val dzRadius = (trackRadius * deadzone.coerceIn(0f, 0.45f)).coerceAtLeast(10f)
                val mag = hypot(displayX, displayY).coerceIn(0f, 1f)
                val inDeadzone = mag <= deadzone

                // Recessed machined well
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF13221C),
                            Color(0xFF0A120F),
                            Color(0xFF060B09)
                        ),
                        center = center,
                        radius = outerRadius
                    ),
                    radius = outerRadius,
                    center = center
                )

                // Outer metallic bezel ring
                drawCircle(
                    color = if (isDragging && !inDeadzone) accentColor.copy(alpha = 0.7f) else PitchBorder,
                    radius = outerRadius - 2.dp.toPx(),
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )

                // Inner precision tick ring
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = outerRadius * 0.88f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )

                // 8-way cardinal ticks
                for (i in 0 until 8) {
                    val angle = Math.toRadians((i * 45).toDouble())
                    val isCardinal = i % 2 == 0
                    val innerR = outerRadius * if (isCardinal) 0.76f else 0.82f
                    val outerR = outerRadius * 0.90f
                    drawLine(
                        color = if (isCardinal) Color.White.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.12f),
                        start = Offset(
                            center.x + (kotlin.math.cos(angle) * innerR).toFloat(),
                            center.y + (kotlin.math.sin(angle) * innerR).toFloat()
                        ),
                        end = Offset(
                            center.x + (kotlin.math.cos(angle) * outerR).toFloat(),
                            center.y + (kotlin.math.sin(angle) * outerR).toFloat()
                        ),
                        strokeWidth = if (isCardinal) 2.dp.toPx() else 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Pitch crosshair lines
                drawLine(
                    color = Color.White.copy(alpha = 0.07f),
                    start = Offset(center.x - trackRadius, center.y),
                    end = Offset(center.x + trackRadius, center.y),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.07f),
                    start = Offset(center.x, center.y - trackRadius),
                    end = Offset(center.x, center.y + trackRadius),
                    strokeWidth = 1.dp.toPx()
                )

                // Radial deadzone boundary ring (dashed)
                drawCircle(
                    color = if (isDragging && inDeadzone) Color(0xFFFBBF24).copy(alpha = 0.55f) else accentColor.copy(alpha = 0.28f),
                    radius = dzRadius,
                    center = center,
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    )
                )

                // Active directional sweep arc when outside deadzone
                if (mag > deadzone) {
                    val angleDeg = Math.toDegrees(atan2(displayY.toDouble(), displayX.toDouble())).toFloat()
                    val arcInset = outerRadius * 0.12f
                    val arcDiameter = (outerRadius - arcInset) * 2f
                    drawArc(
                        color = accentColor.copy(alpha = 0.85f * mag),
                        startAngle = angleDeg - 28f,
                        sweepAngle = 56f,
                        useCenter = false,
                        topLeft = Offset(center.x - arcDiameter / 2f, center.y - arcDiameter / 2f),
                        size = Size(arcDiameter, arcDiameter),
                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Thumbstick knob position
                val knobOffset = Offset(
                    x = center.x + displayX * trackRadius,
                    y = center.y + displayY * trackRadius
                )
                val knobRadius = outerRadius * 0.34f

                // Tether beam from center to knob
                if (mag > 0.04f) {
                    drawLine(
                        color = accentColor.copy(alpha = 0.35f),
                        start = center,
                        end = knobOffset,
                        strokeWidth = 4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Shadow under knob
                drawCircle(
                    color = Color.Black.copy(alpha = 0.55f),
                    radius = knobRadius * 1.06f,
                    center = Offset(knobOffset.x, knobOffset.y + 4.dp.toPx())
                )

                // Brushed concave thumb cap
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF2B4339),
                            Color(0xFF1A2A24),
                            Color(0xFF0E1713)
                        ),
                        center = Offset(knobOffset.x - knobRadius * 0.2f, knobOffset.y - knobRadius * 0.2f),
                        radius = knobRadius * 1.25f
                    ),
                    radius = knobRadius,
                    center = knobOffset
                )

                // Glowing accent ring around knob cap
                drawCircle(
                    color = if (isDragging && !inDeadzone) accentColor else accentColor.copy(alpha = 0.45f),
                    radius = knobRadius - 2.dp.toPx(),
                    center = knobOffset,
                    style = Stroke(width = if (isDragging) 3.dp.toPx() else 2.dp.toPx())
                )

                // Inner grip ridges
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f),
                    radius = knobRadius * 0.62f,
                    center = knobOffset,
                    style = Stroke(width = 1.dp.toPx())
                )
                drawCircle(
                    color = if (isDragging && !inDeadzone) accentColor else Color.White.copy(alpha = 0.32f),
                    radius = knobRadius * 0.18f,
                    center = knobOffset
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Normalized X/Y readout pill
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(PitchCard)
                .border(1.dp, PitchBorder, RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .testTag("stick_readout_pill"),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AxisBadge(axis = "X", value = normalizedX, activeColor = ElectricLime)
            Box(
                modifier = Modifier
                    .height(10.dp)
                    .widthIn(min = 1.dp)
                    .background(PitchBorder)
            )
            AxisBadge(axis = "Y", value = normalizedY, activeColor = TurboCyan)
        }
    }
}

@Composable
private fun AxisBadge(axis: String, value: Float, activeColor: Color) {
    val active = kotlin.math.abs(value) > 0.01f
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = axis,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) activeColor else ChalkMuted
        )
        Text(
            text = "%+.2f".format(value),
            style = MaterialTheme.typography.labelMedium,
            color = if (active) Color.White else ChalkMuted
        )
    }
}
