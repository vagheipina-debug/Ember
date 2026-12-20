package com.example

import com.example.game.engine.*
import com.example.game.model.*
import org.junit.Assert.*
import org.junit.Test

class EmberbladeEnginesTest {

    @Test
    fun statusEngine_triggersMeltburstAndCatalystModifier() {
        val status = EntityStatusContainer()
        val burnRes = StatusEngine.applyElement(
            container = status,
            element = ElementType.BURN,
            power = 120,
            enemyType = EnemyType.ASH_ZOMBIE,
            weaponAtk = 50,
        )
        assertEquals(ElementType.BURN, burnRes?.triggeredStatus)

        val reactionRes = StatusEngine.applyElement(
            container = status,
            element = ElementType.FREEZE,
            power = 120,
            enemyType = EnemyType.ASH_ZOMBIE,
            weaponAtk = 50,
            reactionDamageMultiplier = 1.35f,
        )
        assertEquals(StatusReaction.MELTBURST, reactionRes?.reaction)
        assertTrue((reactionRes?.reactionDamage ?: 0) >= 145)
        assertFalse(status.active.containsKey(ElementType.BURN))
    }

    @Test
    fun statusEngine_bleedRupturesAtThreeStacks() {
        val status = EntityStatusContainer()
        repeat(3) {
            StatusEngine.applyElement(
                container = status,
                element = ElementType.BLEED,
                power = 130,
                enemyType = EnemyType.FOREST_SLIME,
                weaponAtk = 40,
            )
        }
        val ticks = StatusEngine.tick(status, 0.1f)
        assertTrue(ticks.any { it.isRupture && it.element == ElementType.BLEED })
        assertFalse(status.active.containsKey(ElementType.BLEED))
    }

    @Test
    fun forgeEngine_guidedNamingAuraAndModifiers() {
        // Guided rhythm assist gives generous Perfect window
        assertEquals(StrikeJudgment.PERFECT, ForgeEngine.judgeRhythmStrike(0.75f, guidedAssist = true))
        assertEquals(StrikeJudgment.PERFECT, ForgeEngine.judgeRhythmStrike(0.97f, guidedAssist = false))
        assertEquals(StrikeJudgment.GOOD, ForgeEngine.judgeRhythmStrike(0.78f, guidedAssist = false))
        assertEquals(StrikeJudgment.MISS, ForgeEngine.judgeRhythmStrike(0.45f, guidedAssist = false))

        val highQuality = ForgeEngine.calculateQuality(
            heatLockedInSweet = true,
            strikeScores = List(6) { 100 },
            quenchBonus = 15f,
            smithRank = 3,
        )
        assertEquals(100, highQuality)

        val guided = ForgeEngine.forgeWeapon(
            blueprint = WeaponBlueprint.GREATSWORD,
            oreTier = OreTier.EMBERITE,
            coreElement = ElementType.NONE,
            quality = 94,
            smithRank = 2,
            guidedFirstForge = true,
        )
        assertEquals(ElementType.BURN, guided.primaryStatus)
        assertEquals(ElementType.FREEZE, guided.secondaryStatus)
        assertNotEquals(WeaponModifier.NONE, guided.modifier)
        assertTrue(guided.name.contains("Greatsword"))
        assertTrue(guided.auraIntensity > 0.35f)
    }

    @Test
    fun wildsEngine_hammerCraterDaggerFlurryAndReactionDiscovery() {
        // War Hammer creates ground impact crater
        val wilds = WildsEngine(BiomeType.CRYSTAL_CAVERNS, maxHp = 200)
        val golem = wilds.enemies.first { it.type == EnemyType.ICE_GOLEM }
        wilds.heroX = golem.x - 50f
        wilds.heroYNorm = golem.y

        val hammer = ForgeEngine.forgeWeapon(WeaponBlueprint.WAR_HAMMER, OreTier.IRON, ElementType.BURN, 80)
        wilds.triggerAttack(hammer)
        assertTrue(wilds.craters.any { it.active })

        // Twin Daggers strike twice (flurry) & trigger Meltburst reaction
        val hitsBefore = wilds.hitCount
        wilds.attackCooldown = 0f
        val daggers = ForgeEngine.forgeWeapon(WeaponBlueprint.TWIN_DAGGERS, OreTier.IRON, ElementType.BURN, 80)
            .copy(secondaryStatus = ElementType.FREEZE, secondaryStatusPower = 140, primaryStatusPower = 140)
        wilds.triggerAttack(daggers)
        assertTrue(wilds.hitCount - hitsBefore >= 2)
        assertTrue(wilds.reactionFlashTimer > 0f)
        assertTrue(wilds.drainEvents().any { it is WildsEvent.ReactionTriggered && it.reaction == StatusReaction.MELTBURST })
    }

    @Test
    fun wildsEngine_bossDangerAndMining() {
        val wilds = WildsEngine(BiomeType.OBSIDIAN_CALDERA, maxHp = 200)
        val dragon = wilds.enemies.first { it.type == EnemyType.CRIMSON_DRAGON }
        dragon.windupKind = 1
        dragon.windupTimer = 0.5f
        assertNotNull(wilds.bossDangerLabel())

        val node = wilds.oreNodes.first()
        wilds.heroX = node.x - 30f
        wilds.heroYNorm = node.y
        repeat(3) {
            wilds.mineTimer = 0f
            wilds.triggerMine()
        }
        assertTrue(node.isDepleted)
    }

    @Test
    fun wildsEngine_shardStreamingFastTravelAndBiomeTransition() {
        assertEquals(9000f, WildsEngine.WORLD_WIDTH, 0.01f)
        val wilds = WildsEngine(BiomeType.MOSSGROVE, maxHp = 200)
        assertTrue(0 in wilds.loadedShardIndices)
        assertTrue(1 in wilds.loadedShardIndices)
        assertFalse(5 in wilds.loadedShardIndices)

        // Defeat an enemy in Mossgrove shard 0 so we can confirm persistence after fast travel
        val target = wilds.enemies.first { it.shardIndex == 0 }
        val defeatedUid = target.uid
        target.hp = 1
        wilds.heroX = target.x - 24f
        wilds.heroYNorm = target.y
        val blade = ForgeEngine.forgeWeapon(WeaponBlueprint.BLADE, OreTier.IRON, ElementType.BURN, 80)
        wilds.triggerAttack(blade)
        assertTrue(wilds.enemies.none { it.uid == defeatedUid && it.hp > 0 })

        // Walk across the 3000f border into Crystal Caverns (shard 2)
        wilds.drainEvents()
        wilds.heroX = 3080f
        repeat(6) { wilds.step(0.016f, 0f, 0f) }
        assertEquals(2, wilds.currentShardIndex)
        assertTrue(3 in wilds.loadedShardIndices)
        assertFalse(0 in wilds.loadedShardIndices)
        assertEquals(BiomeType.CRYSTAL_CAVERNS, wilds.biome)
        assertTrue(wilds.drainEvents().any { it is WildsEvent.BiomeChanged && it.biome == BiomeType.CRYSTAL_CAVERNS })

        // Fast-travel directly to Obsidian Caldera boss roost (shard 5)
        wilds.fastTravelTo(BiomeType.OBSIDIAN_CALDERA)
        assertEquals(5, wilds.currentShardIndex)
        assertTrue(wilds.enemies.any { it.type == EnemyType.CRIMSON_DRAGON })

        // Returning to Mossgrove preserves defeated enemies
        wilds.fastTravelTo(BiomeType.MOSSGROVE)
        assertTrue(wilds.enemies.none { it.uid == defeatedUid })
    }
}
