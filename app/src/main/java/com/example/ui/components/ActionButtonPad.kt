package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.SubdirectoryArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.ControllerPreset
import com.example.model.PadButton
import com.example.model.PadState
import com.example.ui.theme.ActionPass
import com.example.ui.theme.ActionShoot
import com.example.ui.theme.ActionSkill
import com.example.ui.theme.ActionSprint
import com.example.ui.theme.ActionSwitch
import com.example.ui.theme.ActionThrough
import com.example.ui.theme.FloodlightWhite
import com.example.ui.theme.PitchCard
import com.example.ui.theme.PitchObsidian

/**
 * Multi-touch right-side football action button pad with:
 * - Upper shoulder triggers: Switch Player & Sprint
 * - Primary ergonomic 4-button diamond: Through, Skill, Shoot/Cross, Pass
 *
 * Each button independently tracks its own pointer down/up gesture so users can
 * hold Sprint while pressing Shoot/Pass and steering on the left thumbstick simultaneously.
 */
@Composable
fun FootballActionPad(
    padState: PadState,
    preset: ControllerPreset,
    sprintLatched: Boolean,
    onButtonChanged: (PadButton, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    // FL27 Alternate swaps Shoot/Cross and Through Ball positions
    val topButton = if (preset.alternateShootPassLayout) PadButton.SHOOT_CROSS else PadButton.THROUGH_BALL
    val rightButton = if (preset.alternateShootPassLayout) PadButton.THROUGH_BALL else PadButton.SHOOT_CROSS

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Upper shoulder pills: Switch Player & Sprint
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ShoulderPillButton(
                button = PadButton.SWITCH_PLAYER,
                label = "SWITCH",
                icon = Icons.AutoMirrored.Rounded.CompareArrows,
                accentColor = ActionSwitch,
                pressed = padState.isPressed(PadButton.SWITCH_PLAYER),
                badgeText = null,
                onButtonChanged = onButtonChanged,
                modifier = Modifier.weight(1f)
            )
            ShoulderPillButton(
                button = PadButton.SPRINT,
                label = "SPRINT",
                icon = Icons.Rounded.ElectricBolt,
                accentColor = ActionSprint,
                pressed = padState.isPressed(PadButton.SPRINT),
                badgeText = when {
                    preset.sprintToggleMode && sprintLatched -> "ON"
                    preset.sprintToggleMode -> "TGL"
                    else -> null
                },
                onButtonChanged = onButtonChanged,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Classic ergonomic 4-button football diamond
        Box(
            modifier = Modifier
                .width(232.dp)
                .height(210.dp),
            contentAlignment = Alignment.Center
        ) {
            // Top diamond button (Through or Shoot in Alt preset)
            ActionCircleButton(
                button = topButton,
                icon = iconFor(topButton),
                accentColor = colorFor(topButton),
                pressed = padState.isPressed(topButton),
                diameter = 66.dp,
                onButtonChanged = onButtonChanged,
                modifier = Modifier.align(Alignment.TopCenter)
            )

            // Left diamond button (Skill)
            ActionCircleButton(
                button = PadButton.SKILL,
                icon = iconFor(PadButton.SKILL),
                accentColor = colorFor(PadButton.SKILL),
                pressed = padState.isPressed(PadButton.SKILL),
                diameter = 66.dp,
                onButtonChanged = onButtonChanged,
                modifier = Modifier.align(Alignment.CenterStart)
            )

            // Right diamond button (Shoot/Cross or Through in Alt preset)
            ActionCircleButton(
                button = rightButton,
                icon = iconFor(rightButton),
                accentColor = colorFor(rightButton),
                pressed = padState.isPressed(rightButton),
                diameter = 70.dp,
                onButtonChanged = onButtonChanged,
                modifier = Modifier.align(Alignment.CenterEnd)
            )

            // Bottom primary diamond button (Pass)
            ActionCircleButton(
                button = PadButton.PASS,
                icon = iconFor(PadButton.PASS),
                accentColor = colorFor(PadButton.PASS),
                pressed = padState.isPressed(PadButton.PASS),
                diameter = 72.dp,
                onButtonChanged = onButtonChanged,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

@Composable
private fun ShoulderPillButton(
    button: PadButton,
    label: String,
    icon: ImageVector,
    accentColor: Color,
    pressed: Boolean,
    badgeText: String?,
    onButtonChanged: (PadButton, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "shoulder_scale_${button.name}"
    )
    val bgColor by animateColorAsState(
        targetValue = if (pressed) accentColor else PitchCard,
        label = "shoulder_bg_${button.name}"
    )
    val contentColor by animateColorAsState(
        targetValue = if (pressed) PitchObsidian else accentColor,
        label = "shoulder_fg_${button.name}"
    )

    Row(
        modifier = modifier
            .height(48.dp)
            .scale(scale)
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(
                width = if (pressed) 2.dp else 1.5.dp,
                color = if (pressed) accentColor else accentColor.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp)
            )
            .semantics { contentDescription = button.label }
            .testTag("btn_${button.name.lowercase()}")
            .pointerInput(button) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val id = down.id
                    onButtonChanged(button, true)
                    down.consume()

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == id } ?: break
                        if (!change.pressed) {
                            onButtonChanged(button, false)
                            change.consume()
                            break
                        }
                    }
                }
            }
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (pressed) PitchObsidian else FloodlightWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (badgeText != null) {
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall,
                color = if (pressed) PitchObsidian else accentColor,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (pressed) PitchObsidian.copy(alpha = 0.16f) else accentColor.copy(alpha = 0.16f))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            )
        }
    }
}

@Composable
private fun ActionCircleButton(
    button: PadButton,
    icon: ImageVector,
    accentColor: Color,
    pressed: Boolean,
    diameter: Dp,
    onButtonChanged: (PadButton, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh, dampingRatio = 0.55f),
        label = "circle_scale_${button.name}"
    )

    val shortTitle = when (button) {
        PadButton.PASS -> "PASS"
        PadButton.SHOOT_CROSS -> "SHOOT"
        PadButton.THROUGH_BALL -> "THRU"
        PadButton.SKILL -> "SKILL"
        PadButton.SPRINT -> "SPRINT"
        PadButton.SWITCH_PLAYER -> "SWITCH"
    }

    Box(
        modifier = modifier
            .size(diameter)
            .scale(scale)
            .shadow(
                elevation = if (pressed) 14.dp else 4.dp,
                shape = CircleShape,
                ambientColor = accentColor,
                spotColor = accentColor
            )
            .clip(CircleShape)
            .background(
                if (pressed) {
                    Brush.radialGradient(
                        colors = listOf(accentColor, accentColor.copy(alpha = 0.85f))
                    )
                } else {
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF1D3028), Color(0xFF0E1814))
                    )
                }
            )
            .border(
                width = if (pressed) 2.5.dp else 2.dp,
                color = if (pressed) Color.White.copy(alpha = 0.9f) else accentColor.copy(alpha = 0.72f),
                shape = CircleShape
            )
            .semantics { contentDescription = button.label }
            .testTag("btn_${button.name.lowercase()}")
            .pointerInput(button) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val id = down.id
                    onButtonChanged(button, true)
                    down.consume()

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == id } ?: break
                        if (!change.pressed) {
                            onButtonChanged(button, false)
                            change.consume()
                            break
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (pressed) PitchObsidian else accentColor,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = shortTitle,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (pressed) PitchObsidian else FloodlightWhite,
                maxLines = 1
            )
        }
    }
}

private fun colorFor(button: PadButton): Color = when (button) {
    PadButton.PASS -> ActionPass
    PadButton.SHOOT_CROSS -> ActionShoot
    PadButton.THROUGH_BALL -> ActionThrough
    PadButton.SPRINT -> ActionSprint
    PadButton.SWITCH_PLAYER -> ActionSwitch
    PadButton.SKILL -> ActionSkill
}

private fun iconFor(button: PadButton): ImageVector = when (button) {
    PadButton.PASS -> Icons.Rounded.SubdirectoryArrowRight
    PadButton.SHOOT_CROSS -> Icons.Rounded.SportsSoccer
    PadButton.THROUGH_BALL -> Icons.AutoMirrored.Rounded.CallMade
    PadButton.SPRINT -> Icons.Rounded.ElectricBolt
    PadButton.SWITCH_PLAYER -> Icons.AutoMirrored.Rounded.CompareArrows
    PadButton.SKILL -> Icons.Rounded.AutoAwesome
}
