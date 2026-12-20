package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.game.engine.ForgeEngine
import com.example.game.model.*
import com.example.ui.components.CelButton
import com.example.ui.render.drawStyledWeapon
import com.example.ui.theme.*

@Composable
fun ArmoryScreen(
    weapons: List<WeaponData>,
    materials: Map<String, Int>,
    gold: Int,
    onEquip: (WeaponData) -> Unit,
    onEnhance: (WeaponData) -> Unit,
    onInfuse: (WeaponData, ElementType, Boolean) -> Unit,
    onSalvage: (WeaponData) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var selectedId by remember { mutableStateOf<Long?>(null) }
    var infuseSecondary by remember { mutableStateOf(false) }
    val scratchPath = remember { Path() }
    var timeSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0.016f else ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                last = now
                timeSec += dt
            }
        }
    }

    val selectedWeapon = weapons.firstOrNull { it.id == selectedId } ?: weapons.firstOrNull()

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepSlate)
            .padding(top = 56.dp, start = 14.dp, end = 14.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Left: Weapon inventory list
        Column(
            modifier = Modifier
                .weight(0.45f)
                .fillMaxHeight()
                .background(PanelSurface, RoundedCornerShape(18.dp))
                .border(2.5.dp, InkBlack, RoundedCornerShape(18.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "ARMORY (${weapons.size})",
                style = MaterialTheme.typography.titleMedium,
                color = EmberGold,
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(weapons, key = { it.id }) { weapon ->
                    val isSel = selectedWeapon?.id == weapon.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("weapon_item_${weapon.id}")
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSel) PanelSurfaceElevated else InkBlack.copy(alpha = 0.35f))
                            .border(2.dp, if (isSel) weapon.rarity.color else InkBlack, RoundedCornerShape(12.dp))
                            .clickable { selectedId = weapon.id }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${weapon.name} +${weapon.enhanceLevel}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = WarmCream,
                                )
                                if (weapon.isEquipped) {
                                    Box(
                                        modifier = Modifier
                                            .background(EmeraldVitality, RoundedCornerShape(6.dp))
                                            .padding(horizontal = 5.dp, vertical = 1.dp),
                                    ) {
                                        Text("EQUIPPED", style = MaterialTheme.typography.labelSmall, color = InkBlack)
                                    }
                                }
                            }
                            Text(
                                text = "ATK ${weapon.effectiveAttack} • ${weapon.rarity.displayName} • ${weapon.primaryStatus.shortName}/${weapon.secondaryStatus.shortName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftStone,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .background(weapon.auraColor, RoundedCornerShape(4.dp)),
                        )
                    }
                }
            }
        }

        // Right: Selected Weapon Aura Preview + Enhance + Status Infusion + Salvage
        if (selectedWeapon != null) {
            val enhCost = ForgeEngine.enhanceCost(selectedWeapon)
            val enhOreHave = materials[enhCost.oreId] ?: 0
            val enhBonusHave = enhCost.bonusDropId?.let { materials[it] ?: 0 } ?: 1
            val canEnhance = selectedWeapon.enhanceLevel < ForgeEngine.MAX_ENHANCE_LEVEL &&
                enhOreHave >= enhCost.oreQty && enhBonusHave >= 1 && gold >= enhCost.gold
            val salvage = ForgeEngine.salvageYield(selectedWeapon)

            Column(
                modifier = Modifier
                    .weight(0.55f)
                    .fillMaxHeight()
                    .background(PanelSurface, RoundedCornerShape(18.dp))
                    .border(2.5.dp, selectedWeapon.rarity.color, RoundedCornerShape(18.dp))
                    .padding(12.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "${selectedWeapon.name} +${selectedWeapon.enhanceLevel}",
                            style = MaterialTheme.typography.titleLarge,
                            color = WarmCream,
                        )
                        Text(
                            text = "${selectedWeapon.rarity.displayName} ${selectedWeapon.blueprint.displayName} • Aura: ${ForgeEngine.auraTierLabel(selectedWeapon.enhanceLevel)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = selectedWeapon.auraColor,
                        )
                    }
                    if (!selectedWeapon.isEquipped) {
                        CelButton(
                            text = "EQUIP",
                            accent = EmeraldVitality,
                            testTag = "equip_weapon_button",
                            onClick = { onEquip(selectedWeapon) },
                        )
                    }
                }

                // Live animated weapon aura preview pedestal
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(InkBlack.copy(alpha = 0.65f))
                        .border(2.dp, InkBlack, RoundedCornerShape(14.dp)),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawStyledWeapon(
                            weapon = selectedWeapon,
                            origin = Offset(size.width * 0.34f, size.height * 0.56f),
                            scale = 1.65f,
                            rotationDeg = -10f,
                            timeSec = timeSec,
                            scratchPath = scratchPath,
                            drawAura = true,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StatBadge("ATK", "${selectedWeapon.effectiveAttack}", MoltenOrange)
                        StatBadge("CRIT", "${(selectedWeapon.critChance * 100).toInt()}%", EmberGold)
                        StatBadge("QUAL", "${selectedWeapon.forgeQuality}%", AdventureCerulean)
                    }
                }

                // Enhance +0 -> +10 Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Filled.AutoAwesome, "Enhance", tint = AdventureCerulean, modifier = Modifier.size(16.dp))
                            Text(
                                text = if (selectedWeapon.enhanceLevel >= 10) "MAX ENHANCEMENT (+10)" else "ENHANCE TO +${selectedWeapon.enhanceLevel + 1}",
                                style = MaterialTheme.typography.titleSmall,
                                color = WarmCream,
                            )
                        }
                        if (selectedWeapon.enhanceLevel < 10) {
                            val bonusText = enhCost.bonusDropId?.let { " • 1 ${MaterialCatalog.get(it).name}" } ?: ""
                            Text(
                                text = "${enhCost.oreQty} ${MaterialCatalog.get(enhCost.oreId).name} ($enhOreHave) • ${enhCost.gold}g$bonusText",
                                style = MaterialTheme.typography.labelSmall,
                                color = SoftStone,
                            )
                        }
                    }
                    CelButton(
                        text = if (selectedWeapon.enhanceLevel >= 10) "MAX" else "ENHANCE",
                        accent = AdventureCerulean,
                        enabled = canEnhance,
                        testTag = "armory_enhance_button",
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onEnhance(selectedWeapon)
                        },
                    )
                }

                // Elemental Status Engine Infusion (Slot 1 & Slot 2 for Reactions!)
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(InkBlack))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("STATUS ENGINE INFUSION", style = MaterialTheme.typography.titleSmall, color = EmberGold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SlotToggle("Slot 1: ${selectedWeapon.primaryStatus.shortName}", !infuseSecondary) { infuseSecondary = false }
                        SlotToggle("Slot 2: ${selectedWeapon.secondaryStatus.shortName}", infuseSecondary) { infuseSecondary = true }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    ElementType.entries.filter { it != ElementType.NONE }.forEach { el ->
                        val count = materials[el.coreMaterialId] ?: 0
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (count > 0) el.color.copy(alpha = 0.25f) else InkBlack.copy(alpha = 0.4f))
                                .border(2.dp, if (count > 0) el.color else MutedSlate.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                .clickable(enabled = count > 0) { onInfuse(selectedWeapon, el, infuseSecondary) }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("${el.shortName} ($count)", style = MaterialTheme.typography.labelSmall, color = if (count > 0) WarmCream else MutedSlate)
                        }
                    }
                }

                // Salvage unwanted weapon into Gold & Ores
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(InkBlack))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Filled.DeleteOutline, "Salvage", tint = ForgeRed, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (selectedWeapon.isEquipped) "Unequip to salvage" else "Salvage → +${salvage.gold}g, +${salvage.oreQty} ${MaterialCatalog.get(salvage.oreId).name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SoftStone,
                        )
                    }
                    CelButton(
                        text = "SALVAGE",
                        accent = ForgeRed,
                        enabled = !selectedWeapon.isEquipped && weapons.size > 1,
                        testTag = "salvage_weapon_button",
                        onClick = { onSalvage(selectedWeapon) },
                    )
                }
            }
        }
    }
}

@Composable
private fun StatBadge(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Row(
        modifier = Modifier
            .background(PanelSurfaceGlass, RoundedCornerShape(8.dp))
            .border(1.5.dp, InkBlack, RoundedCornerShape(8.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = SoftStone)
        Text(value, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

@Composable
private fun SlotToggle(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .heightIn(min = 32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) MoltenOrange else InkBlack.copy(alpha = 0.45f))
            .border(1.5.dp, InkBlack, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) InkBlack else WarmCream)
    }
}
