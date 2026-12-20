package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.model.GameTab
import com.example.game.model.PlayerProgressData
import com.example.ui.theme.*
import kotlin.math.hypot

/**
 * Slim landscape top pill navigation bar keeping the entire bottom play area unobstructed.
 */
@Composable
fun TopGameBar(
    activeTab: GameTab,
    progress: PlayerProgressData,
    heroHp: Int,
    onSelectTab: (GameTab) -> Unit,
    onToggleSound: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left: Level & HP bar pill
        Row(
            modifier = Modifier
                .background(PanelSurfaceGlass, RoundedCornerShape(14.dp))
                .border(2.dp, InkBlack, RoundedCornerShape(14.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .background(MoltenOrange, CircleShape)
                    .border(2.dp, InkBlack, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${progress.level}",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkBlack,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val hpRatio = (heroHp.toFloat() / progress.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .width(78.dp)
                        .height(9.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(InkBlack),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(hpRatio)
                            .background(if (hpRatio > 0.35f) EmeraldVitality else ForgeRed),
                    )
                }
                Text(
                    text = "$heroHp/${progress.maxHp} HP",
                    style = MaterialTheme.typography.labelSmall,
                    color = WarmCream,
                    fontSize = 9.sp,
                )
            }
        }

        // Center: Slim Pill Navigation Switcher
        Row(
            modifier = Modifier
                .background(PanelSurfaceGlass, RoundedCornerShape(24.dp))
                .border(2.dp, InkBlack, RoundedCornerShape(24.dp))
                .padding(horizontal = 4.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GameTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val icon = when (tab) {
                    GameTab.FORGE -> Icons.Filled.Hardware
                    GameTab.ARMORY -> Icons.Filled.Shield
                    GameTab.WILDS -> Icons.Filled.Explore
                    GameTab.CODEX -> Icons.Filled.MenuBook
                }
                Row(
                    modifier = Modifier
                        .testTag("nav_${tab.name.lowercase()}")
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (selected) MoltenOrange else Color.Transparent)
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.label,
                        tint = if (selected) InkBlack else WarmCream,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) InkBlack else WarmCream,
                    )
                }
            }
        }

        // Right: Gold & Audio Mute toggle
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier
                    .background(PanelSurfaceGlass, RoundedCornerShape(14.dp))
                    .border(2.dp, InkBlack, RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.MonetizationOn,
                    contentDescription = "Gold",
                    tint = EmberGold,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "${progress.gold}g",
                    style = MaterialTheme.typography.labelLarge,
                    color = EmberGold,
                )
            }
            IconButton(
                onClick = onToggleSound,
                modifier = Modifier
                    .testTag("sound_toggle_button")
                    .background(PanelSurfaceGlass, CircleShape)
                    .border(2.dp, InkBlack, CircleShape),
            ) {
                Icon(
                    imageVector = if (progress.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                    contentDescription = if (progress.soundEnabled) "Mute sound" else "Enable sound",
                    tint = if (progress.soundEnabled) WarmCream else MutedSlate,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/**
 * Responsive multi-touch Virtual Thumbstick for World 2 free-roam movement.
 */
@Composable
fun VirtualThumbstick(
    onMoveChanged: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 126.dp,
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .size(sizeDp)
            .testTag("virtual_thumbstick")
            .pointerInput(Unit) {
                val maxRadius = size.width * 0.36f
                detectDragGestures(
                    onDragStart = { start ->
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val delta = start - center
                        val len = hypot(delta.x, delta.y).coerceAtLeast(1f)
                        val clamped = if (len > maxRadius) delta * (maxRadius / len) else delta
                        knobOffset = clamped
                        onMoveChanged(clamped.x / maxRadius, clamped.y / maxRadius)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val delta = change.position - center
                        val len = hypot(delta.x, delta.y).coerceAtLeast(1f)
                        val clamped = if (len > maxRadius) delta * (maxRadius / len) else delta
                        knobOffset = clamped
                        onMoveChanged(clamped.x / maxRadius, clamped.y / maxRadius)
                    },
                    onDragEnd = {
                        knobOffset = Offset.Zero
                        onMoveChanged(0f, 0f)
                    },
                    onDragCancel = {
                        knobOffset = Offset.Zero
                        onMoveChanged(0f, 0f)
                    },
                )
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerR = size.minDimension * 0.46f
            drawCircle(
                color = PanelSurfaceGlass.copy(alpha = 0.65f),
                radius = outerR,
                center = center,
            )
            drawCircle(
                color = WarmCream.copy(alpha = 0.32f),
                radius = outerR,
                center = center,
                style = Stroke(width = 4f),
            )
            drawCircle(
                color = InkBlack,
                radius = outerR + 2f,
                center = center,
                style = Stroke(width = 3f),
            )
            // Inner knob
            val knobPos = center + knobOffset
            drawCircle(
                color = MoltenOrange.copy(alpha = 0.90f),
                radius = outerR * 0.42f,
                center = knobPos,
            )
            drawCircle(
                color = EmberGold,
                radius = outerR * 0.24f,
                center = knobPos,
            )
            drawCircle(
                color = InkBlack,
                radius = outerR * 0.42f,
                center = knobPos,
                style = Stroke(width = 4f),
            )
        }
    }
}

@Composable
fun ActionCircleButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    sizeDp: Dp,
    enabled: Boolean = true,
    progressRing: Float? = null,
    highlightPulse: Boolean = false,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(sizeDp)
            .testTag(testTag)
            .shadow(4.dp, CircleShape)
            .clip(CircleShape)
            .background(if (enabled) PanelSurfaceGlass.copy(alpha = 0.88f) else InkBlack.copy(alpha = 0.55f))
            .border(
                width = if (highlightPulse) 4.dp else 3.dp,
                color = if (highlightPulse) EmberGold else if (enabled) accent else MutedSlate,
                shape = CircleShape,
            )
            .pointerInput(enabled) {
                if (enabled) {
                    detectTapGestures(onTap = { onClick() })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (progressRing != null && progressRing > 0f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = 360f * progressRing.coerceIn(0f, 1f),
                    useCenter = false,
                    style = Stroke(width = 8f, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) accent else MutedSlate,
                modifier = Modifier.size(sizeDp * 0.40f),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (enabled) WarmCream else MutedSlate,
                fontSize = 9.sp,
            )
        }
    }
}

@Composable
fun CelButton(
    text: String,
    accent: Color,
    enabled: Boolean = true,
    testTag: String = "",
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (enabled) accent else PanelSurfaceElevated)
            .border(2.5.dp, InkBlack, RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) InkBlack else MutedSlate,
        )
    }
}
