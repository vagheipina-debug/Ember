package com.example.game.engine

import com.example.game.model.*
import kotlin.math.abs
import kotlin.math.roundToInt

enum class StrikeJudgment(val label: String, val score: Int, val colorHex: Long) {
    PERFECT("PERFECT!", 100, 0xFFFFD166),
    GOOD("GOOD", 68, 0xFF4FC3F7),
    MISS("MISS", 20, 0xFFFF5252),
}

data class ForgeCost(
    val oreId: String,
    val oreQty: Int,
    val coreId: String?,
    val gold: Int,
)

data class EnhanceCost(
    val oreId: String,
    val oreQty: Int,
    val gold: Int,
    val bonusDropId: String?,
)

data class SalvageYield(
    val gold: Int,
    val oreId: String,
    val oreQty: Int,
)

/**
 * Pure game logic for crafting, rhythm hammer scoring, rarity rolls,
 * +0..+10 enhancement scaling, aura tiers, and salvaging.
 */
object ForgeEngine {
    const val SWEET_MIN = 0.62f
    const val SWEET_MAX = 0.88f
    const val TOTAL_STRIKES = 6
    const val MAX_ENHANCE_LEVEL = 10

    fun forgeCost(blueprint: WeaponBlueprint, oreTier: OreTier, coreElement: ElementType): ForgeCost {
        return ForgeCost(
            oreId = oreTier.id,
            oreQty = blueprint.oreCost,
            coreId = coreElement.coreMaterialId.takeIf { it.isNotEmpty() },
            gold = 20 + oreTier.tier * 18,
        )
    }

    fun enhanceCost(weapon: WeaponData): EnhanceCost {
        val next = weapon.enhanceLevel + 1
        return EnhanceCost(
            oreId = weapon.oreTier.id,
            oreQty = 1 + (next / 2),
            gold = 30 + next * 25,
            bonusDropId = when {
                next >= 7 -> "dragon_scale"
                next >= 4 -> "crystal_shard"
                else -> null
            },
        )
    }

    fun salvageYield(weapon: WeaponData): SalvageYield {
        val oreBack = (weapon.blueprint.oreCost / 2 + weapon.enhanceLevel).coerceAtLeast(1)
        val goldBack = weapon.rarity.salvageGold + weapon.enhanceLevel * 22
        return SalvageYield(
            gold = goldBack,
            oreId = weapon.oreTier.id,
            oreQty = oreBack,
        )
    }

    fun judgeRhythmStrike(ringProgress: Float): StrikeJudgment {
        // Ring closes from 0f (far) -> 1f (exact target) -> 1.25f (late)
        val delta = abs(1f - ringProgress)
        return when {
            delta <= 0.13f -> StrikeJudgment.PERFECT
            delta <= 0.28f -> StrikeJudgment.GOOD
            else -> StrikeJudgment.MISS
        }
    }

    fun judgeQuench(marker: Float): Float {
        // Sweet spot centered at 0.72f
        val delta = abs(0.72f - marker)
        return when {
            delta <= 0.12f -> 15f
            delta <= 0.25f -> 7f
            else -> 0f
        }
    }

    fun calculateQuality(
        heatLockedInSweet: Boolean,
        strikeScores: List<Int>,
        quenchBonus: Float,
    ): Int {
        val avgStrike = if (strikeScores.isEmpty()) 50f else strikeScores.average().toFloat()
        val heatBonus = if (heatLockedInSweet) 12f else 2f
        return ((avgStrike * 0.78f) + heatBonus + quenchBonus).roundToInt().coerceIn(15, 100)
    }

    fun rollRarity(quality: Int, oreTier: OreTier): Rarity {
        val weighted = quality + (oreTier.tier - 1) * 4
        return when {
            weighted >= 102 -> Rarity.MYTHIC
            weighted >= 90 -> Rarity.LEGENDARY
            weighted >= 75 -> Rarity.EPIC
            weighted >= 56 -> Rarity.RARE
            else -> Rarity.COMMON
        }
    }

    fun auraTier(enhanceLevel: Int): Int = when {
        enhanceLevel >= 10 -> 5
        enhanceLevel >= 7 -> 4
        enhanceLevel >= 5 -> 3
        enhanceLevel >= 3 -> 2
        enhanceLevel >= 1 -> 1
        else -> 0
    }

    fun auraTierLabel(enhanceLevel: Int): String = when (auraTier(enhanceLevel)) {
        5 -> "Mythic Blaze"
        4 -> "Radiant Surge"
        3 -> "Orbiting Motes"
        2 -> "Elemental Halo"
        1 -> "Edge Glint"
        else -> "Tempered Steel"
    }

    fun forgeWeapon(
        blueprint: WeaponBlueprint,
        oreTier: OreTier,
        coreElement: ElementType,
        quality: Int,
        rollSeed: Int = 0,
    ): WeaponData {
        val rarity = rollRarity(quality, oreTier)
        val qualityFactor = 0.85f + (quality / 100f) * 0.38f
        val baseAttack = (oreTier.baseAtk * blueprint.baseAtkMult * rarity.statMult * qualityFactor)
            .roundToInt()
            .coerceAtLeast(12)
        val critChance = (blueprint.critBonus + rarity.ordinal * 0.03f + quality * 0.0008f)
            .coerceIn(0.05f, 0.55f)
        val statusBase = if (coreElement == ElementType.NONE) 0 else (34 + oreTier.tier * 8 + rarity.ordinal * 6)

        val prefix = when (coreElement) {
            ElementType.BURN -> "Ember"
            ElementType.FREEZE -> "Glacier"
            ElementType.SHOCK -> "Tempest"
            ElementType.VENOM -> "Viper"
            ElementType.BLEED -> "Crimson"
            ElementType.NONE -> when (rarity) {
                Rarity.MYTHIC -> "Radiant"
                Rarity.LEGENDARY -> "Sunforged"
                Rarity.EPIC -> "Masterwork"
                Rarity.RARE -> "Tempered"
                Rarity.COMMON -> oreTier.displayName.substringBefore(' ')
            }
        }
        val name = "$prefix ${blueprint.displayName}"

        return WeaponData(
            name = name,
            blueprint = blueprint,
            oreTier = oreTier,
            rarity = rarity,
            forgeQuality = quality,
            baseAttack = baseAttack,
            critChance = critChance,
            enhanceLevel = 0,
            primaryStatus = coreElement,
            primaryStatusPower = statusBase,
            secondaryStatus = ElementType.NONE,
            secondaryStatusPower = 0,
            isEquipped = true,
            createdAt = System.currentTimeMillis() + rollSeed,
        )
    }
}
