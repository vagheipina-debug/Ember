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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.game.engine.ForgeEngine
import com.example.game.engine.PooledParticle
import com.example.game.model.*
import com.example.ui.components.CelButton
import com.example.ui.render.drawStyledWeapon
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun ArmoryScreen(
    weapons: List<WeaponData>,
    materials: Map<String, Int>,
    gold: Int,
    lastForgedWeaponId: Long,
    salvageBurstTick: Int,
    onEquip: (WeaponData) -> Unit,
    onEnhance: (WeaponData) -> Unit,
    onInfuse: (WeaponData, ElementType, Boolean) -> Unit,
    onSalvage: (WeaponData) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var selectedId by remember { mutableStateOf<Long?>(null) }
    var infuseSecondary by remember { mutableStateOf(false) }
    val scratchPath = remember { Path() }
    val shatterParticles = remember { Array(32) { PooledParticle() } }
    var timeSec by remember { mutableFloatStateOf(0f) }

    // Trigger shatter material particles when Salvage is pressed!
    LaunchedEffect(salvageBurstTick) {
        if (salvageBurstTick == 0) return@LaunchedEffect
        for (i in shatterParticles.indices) {
            val p = shatterParticles[i]
            val angle = Random.nextFloat() * 2f * PI.toFloat()
            val spd = 85f + Random.nextFloat() * 195f
            p.active = true
            p.x = 0.45f
            p.y = 0.52f
            p.vx = cos(angle) * spd
            p.vy = sin(angle) * spd - 65f
            p.size = 5f + Random.nextFloat() * 7f
            p.maxLife = 0.52f
            p.life = p.maxLife
            p.colorArgb = if (i % 3 == 0) 0xFFFFD166.toInt() else if (i % 3 == 1) 0xFFFF5252.toInt() else 0xFFAAB4C4.toInt()
            p.gravity = 290f
        }
    }

    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0.016f else ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                last = now
                timeSec += dt
                for (p in shatterParticles) {
                    if (!p.active) continue
                    p.life -= dt
                    if (p.life <= 0f) { p.active = false; continue }
                    p.x += (p.vx * dt) / 360f
                    p.y += (p.vy * dt) / 110f
                    p.vy += p.gravity * dt
                }
            }
        }
    }

    val selectedWeapon = weapons.firstOrNull { it.id == selectedId }
        ?: weapons.firstOrNull { it.id == lastForgedWeaponId }
        ?: weapons.firstOrNull()

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepSlate)
            .padding(top = 56.dp, start = 14.dp, end = 14.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Left: Weapon inventory list with NEW last-forged highlight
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
                    val isLastForged = weapon.id == lastForgedWeaponId && lastForgedWeaponId > 0L
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("weapon_item_${weapon.id}")
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSel) PanelSurfaceElevated else InkBlack.copy(alpha = 0.35f))
                            .border(
                                width = if (isSel || isLastForged) 2.5.dp else 2.dp,
                                color = if (isSel) weapon.rarity.color else if (isLastForged) EmberGold else InkBlack,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clickable { selectedId = weapon.id }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${weapon.name} +${weapon.enhanceLevel}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = WarmCream,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (weapon.isEquipped) {
                                    TagChip("EQUIPPED", EmeraldVitality)
                                }
                                if (isLastForged) {
                                    TagChip("NEW", EmberGold)
                                }
                                if (weapon.modifier != WeaponModifier.NONE) {
                                    TagChip(weapon.modifier.shortBadge, weapon.modifier.color)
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

        // Right: Selected Weapon Aura Preview + Enhance + Status Infusion + Salvage Break Animation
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${selectedWeapon.name} +${selectedWeapon.enhanceLevel}",
                            style = MaterialTheme.typography.titleLarge,
                            color = WarmCream,
                        )
                        Text(
                            text = "${selectedWeapon.rarity.displayName} • ${selectedWeapon.blueprint.combatStyle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = selectedWeapon.auraColor,
                        )
                        Text(
                            text = selectedWeapon.rarity.lore,
                            style = MaterialTheme.typography.labelSmall,
                            color = SoftStone,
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

                // Live animated weapon aura preview pedestal + salvage break shards!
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
                            origin = Offset(size.width * 0.32f, size.height * 0.56f),
                            scale = 1.65f,
                            rotationDeg = -10f,
                            timeSec = timeSec,
                            scratchPath = scratchPath,
                            drawAura = true,
                        )
                        for (p in shatterParticles) {
                            if (!p.active) continue
                            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
                            drawCircle(
                                color = Color(p.colorArgb).copy(alpha = alpha),
                                radius = p.size * (0.4f + alpha * 0.6f),
                                center = Offset(p.x * size.width, p.y * size.height),
                            )
                        }
                    }
                    if (selectedWeapon.modifier != WeaponModifier.NONE) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                                .background(selectedWeapon.modifier.color, RoundedCornerShape(8.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "${selectedWeapon.modifier.displayName}: ${selectedWeapon.modifier.summary}",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkBlack,
                            )
                        }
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

                // Elemental Status Engine Infusion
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

                // Salvage unwanted weapon with shatter animation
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
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSalvage(selectedWeapon)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun TagChip(text: String, color: Color) {
    Box(
        modifier = Modifier
            .background(color, RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = InkBlack)
    }
}

@Composable
private fun StatBadge(label: String, value: String, color: Color) {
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
