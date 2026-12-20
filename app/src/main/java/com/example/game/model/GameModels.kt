package com.example.game.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.*

enum class GameTab(val label: String) {
    FORGE("Forge"),
    ARMORY("Armory"),
    WILDS("Wilds"),
    CODEX("Codex"),
}

enum class WeaponBlueprint(
    val displayName: String,
    val baseAtkMult: Float,
    val critBonus: Float,
    val swingCooldown: Float,
    val rangePx: Float,
    val oreCost: Int,
) {
    BLADE("Blade", 1.0f, 0.08f, 0.24f, 118f, 3),
    GREATSWORD("Greatsword", 1.48f, 0.12f, 0.36f, 152f, 5),
    TWIN_DAGGERS("Daggers", 0.78f, 0.24f, 0.16f, 96f, 3),
    WAR_HAMMER("Hammer", 1.56f, 0.06f, 0.39f, 134f, 5),
    HALBERD("Halberd", 1.24f, 0.10f, 0.30f, 170f, 4),
}

enum class OreTier(
    val id: String,
    val displayName: String,
    val tier: Int,
    val baseAtk: Int,
    val tint: Color,
    val edgeTint: Color,
) {
    IRON("iron_ore", "Iron Ore", 1, 22, OreIron, Color(0xFFE3EAF4)),
    SUN_COPPER("sun_copper", "Sun Copper", 2, 34, OreSunCopper, Color(0xFFFFD8A6)),
    FROST_QUARTZ("frost_quartz", "Frost Quartz", 3, 46, OreFrostQuartz, Color(0xFFE3FAFF)),
    EMBERITE("emberite", "Emberite", 4, 62, OreEmberite, Color(0xFFFFD27D)),
    MYTHRIL("mythril_core", "Mythril Core", 5, 82, OreMythril, Color(0xFFFFF0FF)),
}

enum class Rarity(
    val displayName: String,
    val statMult: Float,
    val color: Color,
    val salvageGold: Int,
) {
    COMMON("Common", 1.0f, RarityCommon, 25),
    RARE("Rare", 1.18f, RarityRare, 55),
    EPIC("Epic", 1.38f, RarityEpic, 110),
    LEGENDARY("Legendary", 1.64f, RarityLegendary, 220),
    MYTHIC("Mythic", 1.95f, RarityMythic, 380),
}

enum class ElementType(
    val displayName: String,
    val shortName: String,
    val color: Color,
    val coreMaterialId: String,
    val description: String,
) {
    NONE("Physical", "PHY", SoftStone, "", "Pure steel impact."),
    BURN("Burn", "BRN", StatusBurn, "ember_core", "DoT flame every 0.8s & -15% DEF melt."),
    FREEZE("Freeze", "FRZ", StatusFreeze, "frost_core", "Slows enemy speed & attacks by 40%."),
    SHOCK("Shock", "SHK", StatusShock, "volt_core", "Chain lightning ticks & interrupts windups."),
    VENOM("Venom", "VNM", StatusVenom, "venom_core", "Stacks up to 5× toxic damage over time."),
    BLEED("Bleed", "BLD", StatusBleed, "blood_core", "Ruptures for burst damage at 3 stacks."),
}

enum class StatusReaction(
    val displayName: String,
    val first: ElementType,
    val second: ElementType,
    val color: Color,
    val bonusDamageMult: Float,
    val summary: String,
) {
    MELTBURST(
        "Meltburst!",
        ElementType.BURN,
        ElementType.FREEZE,
        Color(0xFFFF9800),
        2.2f,
        "Thermal shock triggers massive true-damage burst.",
    ),
    SUPERCONDUCT(
        "Superconduct!",
        ElementType.FREEZE,
        ElementType.SHOCK,
        Color(0xFF7CF3FF),
        1.7f,
        "Cryo-volt arc shreds enemy defense by 30%.",
    ),
    BLAST_BLOOM(
        "Blast Bloom!",
        ElementType.BURN,
        ElementType.VENOM,
        Color(0xFFB4FF39),
        2.0f,
        "Volatile toxin ignition explodes with heavy knockback.",
    ),
    TEMPEST_REND(
        "Tempest Rend!",
        ElementType.SHOCK,
        ElementType.BLEED,
        Color(0xFFFFEA00),
        1.85f,
        "Arcing slash triggers bonus bleed rupture ticks.",
    ),
}

enum class BiomeType(
    val displayName: String,
    val subtitle: String,
    val groundColor: Color,
    val horizonColor: Color,
    val accentColor: Color,
    val defaultOre: OreTier,
    val bonusOre: OreTier,
    val bossLabel: String,
) {
    MOSSGROVE(
        "Mossgrove Ruins",
        "Patrolling Zombies & Iron",
        Color(0xFF3E6F2D),
        Color(0xFF1E3A1C),
        EmeraldVitality,
        OreTier.IRON,
        OreTier.SUN_COPPER,
        "Moss Knight",
    ),
    CRYSTAL_CAVERNS(
        "Crystal Caverns",
        "Frost Quartz & Golems",
        Color(0xFF284863),
        Color(0xFF12233B),
        AdventureCerulean,
        OreTier.FROST_QUARTZ,
        OreTier.SUN_COPPER,
        "Ice Golem",
    ),
    OBSIDIAN_CALDERA(
        "Obsidian Caldera",
        "Crimson Dragon Boss!",
        Color(0xFF362229),
        Color(0xFF1D1016),
        MoltenOrange,
        OreTier.EMBERITE,
        OreTier.MYTHRIL,
        "Crimson Dragon",
    ),
}

enum class MaterialCategory { ORE, CORE, DROP }

data class MaterialDef(
    val id: String,
    val name: String,
    val category: MaterialCategory,
    val tier: Int,
    val color: Color,
    val element: ElementType = ElementType.NONE,
)

object MaterialCatalog {
    val ALL: List<MaterialDef> = listOf(
        MaterialDef("iron_ore", "Iron Ore", MaterialCategory.ORE, 1, OreIron),
        MaterialDef("sun_copper", "Sun Copper", MaterialCategory.ORE, 2, OreSunCopper),
        MaterialDef("frost_quartz", "Frost Quartz", MaterialCategory.ORE, 3, OreFrostQuartz),
        MaterialDef("emberite", "Emberite", MaterialCategory.ORE, 4, OreEmberite),
        MaterialDef("mythril_core", "Mythril Core", MaterialCategory.ORE, 5, OreMythril),
        MaterialDef("ember_core", "Ember Core", MaterialCategory.CORE, 2, StatusBurn, ElementType.BURN),
        MaterialDef("frost_core", "Frost Core", MaterialCategory.CORE, 2, StatusFreeze, ElementType.FREEZE),
        MaterialDef("volt_core", "Volt Core", MaterialCategory.CORE, 2, StatusShock, ElementType.SHOCK),
        MaterialDef("venom_core", "Venom Core", MaterialCategory.CORE, 2, StatusVenom, ElementType.VENOM),
        MaterialDef("blood_core", "Bleed Core", MaterialCategory.CORE, 2, StatusBleed, ElementType.BLEED),
        MaterialDef("zombie_essence", "Rotten Fang", MaterialCategory.DROP, 1, Color(0xFF8BC34A)),
        MaterialDef("crystal_shard", "Golem Shard", MaterialCategory.DROP, 3, Color(0xFF40C4FF)),
        MaterialDef("dragon_scale", "Dragon Scale", MaterialCategory.DROP, 5, Color(0xFFFF3D5E)),
    )

    private val byId = ALL.associateBy { it.id }

    fun get(id: String): MaterialDef = byId[id] ?: ALL.first()
}

enum class EnemyType(
    val id: String,
    val displayName: String,
    val biome: BiomeType,
    val maxHp: Int,
    val damage: Int,
    val speed: Float,
    val radius: Float,
    val xpReward: Int,
    val goldReward: Int,
    val dropMaterialId: String,
    val weakness: ElementType,
    val resistance: ElementType,
    val isBoss: Boolean = false,
) {
    ASH_ZOMBIE(
        "ash_zombie", "Patrol Zombie", BiomeType.MOSSGROVE,
        maxHp = 135, damage = 14, speed = 82f, radius = 34f,
        xpReward = 28, goldReward = 18, dropMaterialId = "zombie_essence",
        weakness = ElementType.BURN, resistance = ElementType.VENOM,
    ),
    FOREST_SLIME(
        "forest_slime", "Moss Slime", BiomeType.MOSSGROVE,
        maxHp = 95, damage = 11, speed = 68f, radius = 30f,
        xpReward = 20, goldReward = 14, dropMaterialId = "iron_ore",
        weakness = ElementType.SHOCK, resistance = ElementType.FREEZE,
    ),
    MOSS_KNIGHT(
        "moss_knight", "Moss Knight", BiomeType.MOSSGROVE,
        maxHp = 290, damage = 22, speed = 96f, radius = 44f,
        xpReward = 65, goldReward = 48, dropMaterialId = "sun_copper",
        weakness = ElementType.BURN, resistance = ElementType.BLEED,
        isBoss = true,
    ),
    CAVE_ZOMBIE(
        "cave_zombie", "Rime Zombie", BiomeType.CRYSTAL_CAVERNS,
        maxHp = 210, damage = 19, speed = 90f, radius = 36f,
        xpReward = 42, goldReward = 28, dropMaterialId = "frost_quartz",
        weakness = ElementType.BURN, resistance = ElementType.FREEZE,
    ),
    SHOCK_BEETLE(
        "shock_beetle", "Volt Beetle", BiomeType.CRYSTAL_CAVERNS,
        maxHp = 185, damage = 18, speed = 112f, radius = 34f,
        xpReward = 38, goldReward = 26, dropMaterialId = "volt_core",
        weakness = ElementType.VENOM, resistance = ElementType.SHOCK,
    ),
    ICE_GOLEM(
        "ice_golem", "Ice Golem", BiomeType.CRYSTAL_CAVERNS,
        maxHp = 480, damage = 30, speed = 64f, radius = 56f,
        xpReward = 95, goldReward = 78, dropMaterialId = "crystal_shard",
        weakness = ElementType.SHOCK, resistance = ElementType.FREEZE,
        isBoss = true,
    ),
    MAGMA_HOUND(
        "magma_hound", "Magma Hound", BiomeType.OBSIDIAN_CALDERA,
        maxHp = 260, damage = 24, speed = 128f, radius = 38f,
        xpReward = 55, goldReward = 40, dropMaterialId = "emberite",
        weakness = ElementType.FREEZE, resistance = ElementType.BURN,
    ),
    CRIMSON_DRAGON(
        "crimson_dragon", "Crimson Dragon", BiomeType.OBSIDIAN_CALDERA,
        maxHp = 1150, damage = 34, speed = 110f, radius = 78f,
        xpReward = 260, goldReward = 220, dropMaterialId = "dragon_scale",
        weakness = ElementType.FREEZE, resistance = ElementType.BURN,
        isBoss = true,
    ),
}

enum class ForgePhase { SELECT, HEAT, HAMMER, QUENCH, REVEAL }

enum class HeroAnimState { IDLE, WALK, ATTACK_1, ATTACK_2, ATTACK_3, MINE, DASH }

data class WeaponData(
    val id: Long = 0,
    val name: String,
    val blueprint: WeaponBlueprint,
    val oreTier: OreTier,
    val rarity: Rarity,
    val forgeQuality: Int,
    val baseAttack: Int,
    val critChance: Float,
    val enhanceLevel: Int,
    val primaryStatus: ElementType,
    val primaryStatusPower: Int,
    val secondaryStatus: ElementType,
    val secondaryStatusPower: Int,
    val isEquipped: Boolean,
    val createdAt: Long = System.currentTimeMillis(),
) {
    /** Attack power including +0 to +10 enhancement bonus */
    val effectiveAttack: Int
        get() = (baseAttack * (1f + enhanceLevel * 0.14f)).toInt()

    val effectivePrimaryPower: Int
        get() = if (primaryStatus == ElementType.NONE) 0 else (primaryStatusPower * (1f + enhanceLevel * 0.12f)).toInt()

    val effectiveSecondaryPower: Int
        get() = if (secondaryStatus == ElementType.NONE) 0 else (secondaryStatusPower * (1f + enhanceLevel * 0.12f)).toInt()

    val auraColor: Color
        get() = when {
            primaryStatus != ElementType.NONE -> primaryStatus.color
            else -> rarity.color
        }

    val secondaryAuraColor: Color
        get() = when {
            secondaryStatus != ElementType.NONE -> secondaryStatus.color
            enhanceLevel >= 7 -> EmberGold
            else -> oreTier.edgeTint
        }
}

data class PlayerProgressData(
    val level: Int = 1,
    val xp: Int = 0,
    val gold: Int = 180,
    val maxHp: Int = 180,
    val totalForged: Int = 1,
    val bossesDefeated: Int = 0,
    val soundEnabled: Boolean = true,
) {
    val xpForNextLevel: Int get() = 80 + level * 45
}

data class BestiaryEntryData(
    val monsterId: String,
    val timesDefeated: Int,
)
