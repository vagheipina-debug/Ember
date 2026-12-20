package com.example.game.engine

import com.example.game.model.*
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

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
 * Pure game logic for crafting, guided rhythm hammer scoring, quench rolls,
 * rich auto weapon naming, unique modifiers, Smith Rank bonuses, and salvaging.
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

    fun judgeRhythmStrike(ringProgress: Float, guidedAssist: Boolean = false): StrikeJudgment {
        val delta = abs(1f - ringProgress)
        val perfectWindow = if (guidedAssist) 0.28f else 0.13f
        val goodWindow = if (guidedAssist) 0.45f else 0.28f
        return when {
            delta <= perfectWindow -> StrikeJudgment.PERFECT
            delta <= goodWindow -> StrikeJudgment.GOOD
            else -> StrikeJudgment.MISS
        }
    }

    fun judgeQuench(marker: Float): Float {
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
        smithRank: Int = 1,
    ): Int {
        val avgStrike = if (strikeScores.isEmpty()) 50f else strikeScores.average().toFloat()
        val heatBonus = if (heatLockedInSweet) 12f else 2f
        val rankFloor = (smithRank - 1).coerceAtLeast(0) * 2f
        return ((avgStrike * 0.78f) + heatBonus + quenchBonus + rankFloor).roundToInt().coerceIn(15, 100)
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

    /** Generates vivid RPG names combining Ore + Element + Quality/Rarity. */
    fun generateWeaponName(
        blueprint: WeaponBlueprint,
        oreTier: OreTier,
        element: ElementType,
        rarity: Rarity,
        quality: Int,
    ): String {
        val bpName = blueprint.displayName
        val oreShort = oreTier.displayName.removeSuffix(" Ore").removeSuffix(" Core")
        val suffix = when (element) {
            ElementType.BURN -> "of the Caldera"
            ElementType.FREEZE -> "of the Glacier"
            ElementType.SHOCK -> "of the Storm"
            ElementType.VENOM -> "of the Mire"
            ElementType.BLEED -> "of the Fang"
            ElementType.NONE -> if (quality >= 90) "of Mastery" else ""
        }
        val prefix = when (rarity) {
            Rarity.MYTHIC -> "Mythic"
            Rarity.LEGENDARY -> "Sunforged"
            Rarity.EPIC -> if (element != ElementType.NONE) when (element) {
                ElementType.BURN -> "Cinder"
                ElementType.FREEZE -> "Frostbite"
                ElementType.SHOCK -> "Voltstrike"
                ElementType.VENOM -> "Viperfang"
                ElementType.BLEED -> "Crimson"
                ElementType.NONE -> oreShort
            } else oreShort
            Rarity.RARE -> oreShort
            Rarity.COMMON -> oreShort
        }
        return if (rarity >= Rarity.EPIC && suffix.isNotEmpty()) {
            "$prefix $oreShort $bpName"
        } else if (suffix.isNotEmpty()) {
            "$oreShort $bpName $suffix"
        } else {
            "$prefix $bpName"
        }
    }

    fun rollModifier(quality: Int, rarity: Rarity, smithRank: Int, forceRoll: Boolean = false): WeaponModifier {
        val pool = listOf(
            WeaponModifier.VAMPIRIC,
            WeaponModifier.SUNDER,
            WeaponModifier.CATALYST,
            WeaponModifier.LINGERING,
        )
        if (forceRoll || rarity >= Rarity.EPIC || quality >= 85) {
            return pool[Random.nextInt(pool.size)]
        }
        val chance = (0.20f + (quality - 55).coerceAtLeast(0) * 0.01f + smithRank * 0.02f).coerceAtMost(0.75f)
        return if (rarity >= Rarity.RARE && Random.nextFloat() < chance) {
            pool[Random.nextInt(pool.size)]
        } else {
            WeaponModifier.NONE
        }
    }

    fun forgeWeapon(
        blueprint: WeaponBlueprint,
        oreTier: OreTier,
        coreElement: ElementType,
        quality: Int,
        smithRank: Int = 1,
        rollSeed: Int = 0,
        guidedFirstForge: Boolean = false,
    ): WeaponData {
        val effectiveElement = if (guidedFirstForge && coreElement == ElementType.NONE) ElementType.BURN else coreElement
        val rarity = rollRarity(quality, oreTier)
        val qualityFactor = 0.85f + (quality / 100f) * 0.40f
        val baseAttack = (oreTier.baseAtk * blueprint.baseAtkMult * rarity.statMult * qualityFactor)
            .roundToInt()
            .coerceAtLeast(12)
        val critChance = (blueprint.critBonus + rarity.ordinal * 0.03f + quality * 0.0012f)
            .coerceIn(0.05f, 0.58f)
        val statusBase = if (effectiveElement == ElementType.NONE) {
            0
        } else {
            (36 + oreTier.tier * 8 + rarity.ordinal * 6 + (quality / 5))
        }
        val modifier = rollModifier(quality, rarity, smithRank, forceRoll = guidedFirstForge)
        val name = generateWeaponName(blueprint, oreTier, effectiveElement, rarity, quality)

        return WeaponData(
            name = name,
            blueprint = blueprint,
            oreTier = oreTier,
            rarity = rarity,
            forgeQuality = quality,
            baseAttack = baseAttack,
            critChance = critChance,
            enhanceLevel = 0,
            primaryStatus = effectiveElement,
            primaryStatusPower = statusBase,
            // Guided first forge grants Frost in Slot 2 so the player sees Meltburst immediately!
            secondaryStatus = if (guidedFirstForge) ElementType.FREEZE else ElementType.NONE,
            secondaryStatusPower = if (guidedFirstForge) 52 else 0,
            modifier = modifier,
            isEquipped = true,
            createdAt = System.currentTimeMillis() + rollSeed,
        )
    }
}
