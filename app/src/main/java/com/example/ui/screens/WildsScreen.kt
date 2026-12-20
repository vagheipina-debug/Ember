package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.game.engine.WildsEngine
import com.example.game.model.BiomeType
import com.example.game.model.WeaponData
import com.example.ui.components.ActionCircleButton
import com.example.ui.components.CelButton
import com.example.ui.components.VirtualThumbstick
import com.example.ui.render.WildsWorldCanvas
import com.example.ui.theme.*
import kotlin.math.ceil

@Composable
fun WildsScreen(
    engine: WildsEngine,
    activeBiome: BiomeType,
    equippedWeapon: WeaponData,
    frameTick: Long,
    onSelectBiome: (BiomeType) -> Unit,
    onMoveChanged: (Float, Float) -> Unit,
    onAttack: (Boolean) -> Unit,
    onDash: () -> Unit,
    onMine: () -> Unit,
    onHeal: () -> Unit,
    onStep: (Float) -> Unit,
    onReturnToForge: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current

    // 60fps real-time simulation loop paused automatically when leaving Wilds
    LaunchedEffect(activeBiome) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0.016f else ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                last = now
                onStep(dt)
            }
        }
    }

    val nearOre = engine.nearestMineableNode() != null
    val activeBoss = engine.activeBoss()
    val burstReady = engine.burstCharge >= 100f
    val healReady = engine.healCooldown <= 0f && engine.heroHp < engine.heroMaxHp

    Box(modifier = Modifier.fillMaxSize()) {
        // 60fps free-roam 2.5D Canvas world
        WildsWorldCanvas(
            engine = engine,
            weapon = equippedWeapon,
            biome = activeBiome,
            frameTick = frameTick,
        )

        // Top-left biome switcher pills — ALL 3 biomes instantly accessible!
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 56.dp, start = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BiomeType.entries.forEach { biome ->
                val sel = biome == activeBiome
                Box(
                    modifier = Modifier
                        .testTag("biome_${biome.name.lowercase()}")
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (sel) biome.accentColor else PanelSurfaceGlass)
                        .border(2.dp, InkBlack, RoundedCornerShape(14.dp))
                        .clickable { onSelectBiome(biome) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = biome.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (sel) InkBlack else WarmCream,
                    )
                }
            }
        }

        // Top-right mini status chip showing equipped weapon & combo hits
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 56.dp, end = 12.dp)
                .background(PanelSurfaceGlass, RoundedCornerShape(12.dp))
                .border(2.dp, InkBlack, RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "${equippedWeapon.name} +${equippedWeapon.enhanceLevel}",
                style = MaterialTheme.typography.labelSmall,
                color = equippedWeapon.auraColor,
            )
            if (nearOre) {
                Text(
                    text = "ORE NEARBY!",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmberGold,
                )
            }
        }

        // Boss HP bar across top-center (Crimson Dragon / Ice Golem / Moss Knight)
        if (activeBoss != null && (activeBoss.aggroActive || activeBoss.hp < activeBoss.type.maxHp)) {
            val ratio = (activeBoss.hp.toFloat() / activeBoss.type.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 100.dp)
                    .width(290.dp)
                    .background(PanelSurfaceGlass, RoundedCornerShape(14.dp))
                    .border(2.dp, InkBlack, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(activeBoss.type.displayName.uppercase(), style = MaterialTheme.typography.labelLarge, color = ForgeRed)
                    Text("Weak: ${activeBoss.type.weakness.shortName}", style = MaterialTheme.typography.labelSmall, color = activeBoss.type.weakness.color)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(InkBlack),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(ratio)
                            .background(MoltenOrange),
                    )
                }
            }
        }

        // Bottom-left: Virtual Thumbstick for smooth free-roam 2.5D movement
        if (!engine.defeated) {
            VirtualThumbstick(
                onMoveChanged = onMoveChanged,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 24.dp, bottom = 18.dp),
            )

            // Bottom-right: Ergonomic Thumb Action Cluster (Attack, Dash, Mine, Heal, Burst)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 14.dp)
                    .size(width = 236.dp, height = 188.dp),
            ) {
                // Heal Potion button (cooldown)
                val healLabel = if (engine.healCooldown > 0f) "${ceil(engine.healCooldown).toInt()}s" else "HEAL"
                ActionCircleButton(
                    label = healLabel,
                    icon = Icons.Filled.LocalHospital,
                    accent = EmeraldVitality,
                    sizeDp = 58.dp,
                    enabled = healReady || engine.healCooldown <= 0f,
                    progressRing = if (engine.healCooldown > 0f) 1f - (engine.healCooldown / WildsEngine.HEAL_COOLDOWN_SEC) else null,
                    testTag = "heal_button",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onHeal()
                    },
                    modifier = Modifier.align(Alignment.TopStart).offset(x = 8.dp, y = 24.dp),
                )

                // Charged Status Burst Skill button
                ActionCircleButton(
                    label = if (burstReady) "BURST!" else "${engine.burstCharge.toInt()}%",
                    icon = Icons.Filled.Bolt,
                    accent = equippedWeapon.auraColor,
                    sizeDp = 62.dp,
                    enabled = burstReady,
                    progressRing = (engine.burstCharge / 100f).coerceIn(0f, 1f),
                    highlightPulse = burstReady,
                    testTag = "burst_button",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onAttack(true)
                    },
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = (-10).dp, y = 0.dp),
                )

                // Mine button (pulses gold when standing beside a glowing ore node!)
                ActionCircleButton(
                    label = "MINE",
                    icon = Icons.Filled.Hardware,
                    accent = EmberGold,
                    sizeDp = 66.dp,
                    highlightPulse = nearOre,
                    testTag = "mine_button",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onMine()
                    },
                    modifier = Modifier.align(Alignment.BottomStart).offset(x = 34.dp, y = (-52).dp),
                )

                // Dash dodge button (brief i-frames for dodging Dragon fireballs!)
                val dashLabel = if (engine.dashCooldown > 0f) "DASH" else "DASH"
                ActionCircleButton(
                    label = dashLabel,
                    icon = Icons.Filled.DirectionsRun,
                    accent = AdventureCerulean,
                    sizeDp = 66.dp,
                    enabled = engine.dashCooldown <= 0f,
                    progressRing = if (engine.dashCooldown > 0f) 1f - (engine.dashCooldown / WildsEngine.DASH_COOLDOWN_SEC) else null,
                    testTag = "dash_button",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDash()
                    },
                    modifier = Modifier.align(Alignment.BottomStart).offset(x = 56.dp, y = 0.dp),
                )

                // Primary Attack button (3-hit combo slash)
                ActionCircleButton(
                    label = "ATTACK",
                    icon = Icons.Filled.Gavel,
                    accent = MoltenOrange,
                    sizeDp = 86.dp,
                    testTag = "attack_button",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onAttack(false)
                    },
                    modifier = Modifier.align(Alignment.BottomEnd),
                )
            }
        }

        // Defeated overlay (keeps all mined ores & XP!)
        if (engine.defeated) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(InkBlack.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .width(340.dp)
                        .background(PanelSurface, RoundedCornerShape(22.dp))
                        .border(3.dp, ForgeRed, RoundedCornerShape(22.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("DEFEATED", style = MaterialTheme.typography.displayMedium, color = ForgeRed)
                    Text(
                        text = "All mined ores, monster drops, and XP are safe! Return to Sunspire Forge to auto-heal and upgrade your weapon.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = SoftStone,
                    )
                    CelButton(
                        text = "RETURN TO FORGE",
                        accent = EmberGold,
                        testTag = "defeated_return_button",
                        onClick = onReturnToForge,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
