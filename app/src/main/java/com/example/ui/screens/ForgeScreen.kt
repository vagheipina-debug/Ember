package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Whatshot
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
import com.example.game.engine.ForgeEngine
import com.example.game.model.*
import com.example.ui.ForgeUiState
import com.example.ui.components.CelButton
import com.example.ui.render.ForgeStageCanvas
import com.example.ui.theme.*

@Composable
fun ForgeScreen(
    forgeState: ForgeUiState,
    equippedWeapon: WeaponData,
    materials: Map<String, Int>,
    gold: Int,
    onSelectBlueprint: (WeaponBlueprint) -> Unit,
    onSelectOre: (OreTier) -> Unit,
    onSelectCore: (ElementType) -> Unit,
    onStartForge: () -> Unit,
    onPumpBellows: () -> Unit,
    onLockHeat: () -> Unit,
    onStrikeAnvil: () -> Unit,
    onQuench: () -> Unit,
    onFinishReveal: () -> Unit,
    onEnhanceEquipped: () -> Unit,
    onGoToWilds: () -> Unit,
    onStepForge: (Float) -> Unit,
) {
    val haptics = LocalHapticFeedback.current

    // 60fps forge mini-game tick loop
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0.016f else ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                last = now
                onStepForge(dt)
            }
        }
    }

    val previewWeapon = remember(
        equippedWeapon,
        forgeState.selectedBlueprint,
        forgeState.selectedOre,
        forgeState.selectedCore,
    ) {
        equippedWeapon
    }
    val cost = ForgeEngine.forgeCost(forgeState.selectedBlueprint, forgeState.selectedOre, forgeState.selectedCore)
    val oreQty = materials[cost.oreId] ?: 0
    val coreQty = cost.coreId?.let { materials[it] ?: 0 } ?: 99
    val canForge = oreQty >= cost.oreQty && coreQty >= 1 && gold >= cost.gold

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-bleed 2.5D animated Forge Canvas
        ForgeStageCanvas(
            state = forgeState,
            previewWeapon = previewWeapon,
            onAnvilTap = {
                if (forgeState.phase == ForgePhase.HAMMER) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onStrikeAnvil()
                }
            },
        )

        // Landscape left & right compact translucent panels leaving the central anvil wide open!
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 56.dp, start = 12.dp, end = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left Panel: Blueprint / Ore / Elemental Core selection (during SELECT)
            if (forgeState.phase == ForgePhase.SELECT) {
                Column(
                    modifier = Modifier
                        .width(226.dp)
                        .fillMaxHeight()
                        .background(PanelSurfaceGlass, RoundedCornerShape(18.dp))
                        .border(2.5.dp, InkBlack, RoundedCornerShape(18.dp))
                        .padding(10.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "BLUEPRINT",
                        style = MaterialTheme.typography.titleSmall,
                        color = EmberGold,
                    )
                    FlowChipRow(
                        items = WeaponBlueprint.entries,
                        selected = forgeState.selectedBlueprint,
                        label = { it.displayName },
                        accent = { MoltenOrange },
                        onSelect = onSelectBlueprint,
                    )

                    Text(
                        text = "ORE TIER",
                        style = MaterialTheme.typography.titleSmall,
                        color = EmberGold,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OreTier.entries.forEach { ore ->
                            val have = materials[ore.id] ?: 0
                            val sel = ore == forgeState.selectedOre
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (sel) PanelSurfaceElevated else InkBlack.copy(alpha = 0.35f))
                                    .border(2.dp, if (sel) ore.tint else InkBlack, RoundedCornerShape(10.dp))
                                    .clickable { onSelectOre(ore) }
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(modifier = Modifier.size(10.dp).background(ore.tint, RoundedCornerShape(3.dp)))
                                    Text(ore.displayName, style = MaterialTheme.typography.bodySmall, color = WarmCream)
                                }
                                Text("x$have", style = MaterialTheme.typography.labelSmall, color = if (have >= forgeState.selectedBlueprint.oreCost) EmeraldVitality else ForgeRed)
                            }
                        }
                    }

                    Text(
                        text = "ELEMENT CORE",
                        style = MaterialTheme.typography.titleSmall,
                        color = EmberGold,
                    )
                    FlowChipRow(
                        items = ElementType.entries,
                        selected = forgeState.selectedCore,
                        label = { el ->
                            if (el == ElementType.NONE) "None" else "${el.shortName} (${materials[el.coreMaterialId] ?: 0})"
                        },
                        accent = { it.color },
                        onSelect = onSelectCore,
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(12.dp))
            }

            // Center floating judgment label during HAMMER phase
            Box(modifier = Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                if (forgeState.phase == ForgePhase.HAMMER) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 6.dp)) {
                        Text(
                            text = "STRIKE ${forgeState.strikesDone}/${ForgeEngine.TOTAL_STRIKES}",
                            style = MaterialTheme.typography.titleLarge,
                            color = WarmCream,
                        )
                        forgeState.lastJudgment?.let { j ->
                            Text(
                                text = j.label,
                                style = MaterialTheme.typography.displayMedium,
                                color = Color(j.colorHex),
                            )
                        }
                    }
                } else if (forgeState.phase == ForgePhase.REVEAL && forgeState.revealWeapon != null) {
                    val rw = forgeState.revealWeapon
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .background(PanelSurfaceGlass, RoundedCornerShape(18.dp))
                            .border(3.dp, rw.rarity.color, RoundedCornerShape(18.dp))
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "${rw.rarity.displayName.uppercase()} FORGED!",
                            style = MaterialTheme.typography.titleSmall,
                            color = rw.rarity.color,
                        )
                        Text(
                            text = rw.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = WarmCream,
                        )
                        Text(
                            text = "ATK ${rw.effectiveAttack} • Quality ${rw.forgeQuality}% • ${rw.primaryStatus.displayName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftStone,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CelButton(
                                text = "FORGE AGAIN",
                                accent = EmberGold,
                                testTag = "forge_again_button",
                                onClick = onFinishReveal,
                            )
                            CelButton(
                                text = "TEST IN WILDS",
                                accent = EmeraldVitality,
                                testTag = "test_wilds_button",
                                onClick = {
                                    onFinishReveal()
                                    onGoToWilds()
                                },
                            )
                        }
                    }
                }
            }

            // Right Panel: Action controls for current Forge phase + Quick Enhance Equipped Weapon
            Column(
                modifier = Modifier
                    .width(214.dp)
                    .background(PanelSurfaceGlass, RoundedCornerShape(18.dp))
                    .border(2.5.dp, InkBlack, RoundedCornerShape(18.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when (forgeState.phase) {
                    ForgePhase.SELECT -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.AutoAwesome, "Equipped", tint = equippedWeapon.auraColor, modifier = Modifier.size(18.dp))
                            Text(
                                text = "${equippedWeapon.name} +${equippedWeapon.enhanceLevel}",
                                style = MaterialTheme.typography.titleSmall,
                                color = WarmCream,
                            )
                        }
                        Text(
                            text = "ATK ${equippedWeapon.effectiveAttack} • ${ForgeEngine.auraTierLabel(equippedWeapon.enhanceLevel)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = equippedWeapon.auraColor,
                        )
                        val enhCost = ForgeEngine.enhanceCost(equippedWeapon)
                        CelButton(
                            text = if (equippedWeapon.enhanceLevel >= 10) "MAX +10" else "ENHANCE +${equippedWeapon.enhanceLevel + 1}",
                            accent = AdventureCerulean,
                            enabled = equippedWeapon.enhanceLevel < ForgeEngine.MAX_ENHANCE_LEVEL,
                            testTag = "quick_enhance_button",
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onEnhanceEquipped()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = if (equippedWeapon.enhanceLevel >= 10) "Max glow achieved!" else "Enh: ${enhCost.oreQty} ${MaterialCatalog.get(enhCost.oreId).name} • ${enhCost.gold}g",
                            style = MaterialTheme.typography.labelSmall,
                            color = SoftStone,
                        )

                        Spacer(modifier = Modifier.height(2.dp))
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(InkBlack))
                        Spacer(modifier = Modifier.height(2.dp))

                        Text(
                            text = "Forge: ${cost.oreQty} ${forgeState.selectedOre.displayName} • ${cost.gold}g",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (canForge) EmberGold else ForgeRed,
                        )
                        CelButton(
                            text = "BEGIN FORGING",
                            accent = MoltenOrange,
                            enabled = canForge,
                            testTag = "begin_forge_button",
                            onClick = onStartForge,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    ForgePhase.HEAT -> {
                        Icon(Icons.Filled.Whatshot, "Heat", tint = MoltenOrange, modifier = Modifier.size(28.dp))
                        Text("STEP 1: HEAT", style = MaterialTheme.typography.titleMedium, color = EmberGold)
                        // Vertical heat gauge with green sweet zone
                        val inSweet = forgeState.heatLevel in ForgeEngine.SWEET_MIN..ForgeEngine.SWEET_MAX
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(InkBlack)
                                .border(2.dp, if (inSweet) EmeraldVitality else MutedSlate, RoundedCornerShape(10.dp)),
                        ) {
                            // Sweet zone overlay
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(ForgeEngine.SWEET_MAX - ForgeEngine.SWEET_MIN)
                                    .offset(x = (190 * ForgeEngine.SWEET_MIN).dp)
                                    .background(EmeraldVitality.copy(alpha = 0.28f)),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(forgeState.heatLevel.coerceIn(0f, 1f))
                                    .background(if (inSweet) EmeraldVitality else MoltenOrange),
                            )
                        }
                        CelButton(
                            text = "PUMP BELLOWS",
                            accent = MoltenOrange,
                            testTag = "pump_bellows_button",
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPumpBellows()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        CelButton(
                            text = "TO ANVIL →",
                            accent = if (inSweet) EmeraldVitality else EmberGold,
                            testTag = "lock_heat_button",
                            onClick = onLockHeat,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    ForgePhase.HAMMER -> {
                        Text("STEP 2: HAMMER", style = MaterialTheme.typography.titleMedium, color = EmberGold)
                        Text(
                            text = "Tap when the shrinking ring meets the gold circle!",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftStone,
                        )
                        CelButton(
                            text = "STRIKE!",
                            accent = EmberGold,
                            testTag = "strike_anvil_button",
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onStrikeAnvil()
                            },
                            modifier = Modifier.fillMaxWidth().height(58.dp),
                        )
                    }

                    ForgePhase.QUENCH -> {
                        Icon(Icons.Filled.LocalFireDepartment, "Quench", tint = AdventureCerulean, modifier = Modifier.size(28.dp))
                        Text("STEP 3: QUENCH", style = MaterialTheme.typography.titleMedium, color = AdventureCerulean)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(InkBlack)
                                .border(2.dp, AdventureCerulean, RoundedCornerShape(10.dp)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(0.24f)
                                    .offset(x = (190 * 0.60f).dp)
                                    .background(EmeraldVitality.copy(alpha = 0.45f)),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(8.dp)
                                    .offset(x = (182 * forgeState.quenchMarker).dp)
                                    .background(WarmCream),
                            )
                        }
                        CelButton(
                            text = "PLUNGE & REVEAL",
                            accent = AdventureCerulean,
                            testTag = "quench_button",
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onQuench()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    ForgePhase.REVEAL -> {
                        Text("MASTERWORK!", style = MaterialTheme.typography.titleMedium, color = EmberGold)
                        Text("Equipped automatically with live aura.", style = MaterialTheme.typography.bodySmall, color = SoftStone)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> FlowChipRow(
    items: List<T>,
    selected: T,
    label: (T) -> String,
    accent: (T) -> Color,
    onSelect: (T) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        items.forEach { item ->
            val isSel = item == selected
            Box(
                modifier = Modifier
                    .heightIn(min = 32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (isSel) accent(item) else InkBlack.copy(alpha = 0.4f))
                    .border(2.dp, if (isSel) InkBlack else MutedSlate.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
                    .clickable { onSelect(item) }
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label(item),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSel) InkBlack else WarmCream,
                )
            }
        }
    }
}
