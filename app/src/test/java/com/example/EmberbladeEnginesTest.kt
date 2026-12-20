package com.example

import com.example.game.engine.*
import com.example.game.model.*
import org.junit.Assert.*
import org.junit.Test

class EmberbladeEnginesTest {

    @Test
    fun statusEngine_triggersMeltburstReaction() {
        val status = EntityStatusContainer()
        // First apply enough BURN to activate it
        val burnRes = StatusEngine.applyElement(
            container = status,
            element = ElementType.BURN,
            power = 120,
            enemyType = EnemyType.ASH_ZOMBIE,
            weaponAtk = 50,
        )
        assertNotNull(burnRes)
        assertEquals(ElementType.BURN, burnRes?.triggeredStatus)
        assertTrue(status.active.containsKey(ElementType.BURN))

        // Then apply FREEZE to trigger Meltburst!
        val reactionRes = StatusEngine.applyElement(
            container = status,
            element = ElementType.FREEZE,
            power = 120,
            enemyType = EnemyType.ASH_ZOMBIE,
            weaponAtk = 50,
        )
        assertEquals(StatusReaction.MELTBURST, reactionRes?.reaction)
        assertTrue((reactionRes?.reactionDamage ?: 0) > 80)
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
    fun forgeEngine_rhythmAndAuraTiersScaleCleanly() {
        assertEquals(StrikeJudgment.PERFECT, ForgeEngine.judgeRhythmStrike(0.97f))
        assertEquals(StrikeJudgment.GOOD, ForgeEngine.judgeRhythmStrike(0.78f))
        assertEquals(StrikeJudgment.MISS, ForgeEngine.judgeRhythmStrike(0.45f))

        val highQuality = ForgeEngine.calculateQuality(
            heatLockedInSweet = true,
            strikeScores = List(6) { 100 },
            quenchBonus = 15f,
        )
        assertEquals(100, highQuality)
        assertEquals(Rarity.MYTHIC, ForgeEngine.rollRarity(highQuality, OreTier.EMBERITE))

        assertEquals(0, ForgeEngine.auraTier(0))
        assertEquals(1, ForgeEngine.auraTier(2))
        assertEquals(2, ForgeEngine.auraTier(3))
        assertEquals(3, ForgeEngine.auraTier(5))
        assertEquals(4, ForgeEngine.auraTier(8))
        assertEquals(5, ForgeEngine.auraTier(10))
    }

    @Test
    fun wildsEngine_spawnsZombiesDragonAndMinesOre() {
        val wilds = WildsEngine(BiomeType.MOSSGROVE, maxHp = 200)
        assertTrue(wilds.enemies.any { it.type == EnemyType.ASH_ZOMBIE })

        // Walk to first Iron Ore node and mine it 3 times until depleted
        val node = wilds.oreNodes.first()
        wilds.heroX = node.x - 30f
        wilds.heroYNorm = node.y
        repeat(3) {
            wilds.mineTimer = 0f
            wilds.triggerMine()
        }
        assertTrue(node.isDepleted)
        val events = wilds.drainEvents()
        assertTrue(events.any { it is WildsEvent.OreMined && it.oreId == node.oreTier.id })

        // Smooth camera lerp follows hero rightward
        wilds.heroX = 1100f
        val startCam = wilds.cameraX
        wilds.step(0.05f, 0f, 0f)
        assertTrue(wilds.cameraX > startCam)

        // Switch immediately to Obsidian Caldera and confirm Crimson Dragon boss spawns
        wilds.loadBiome(BiomeType.OBSIDIAN_CALDERA, maxHp = 200, healToFull = true)
        assertTrue(wilds.enemies.any { it.type == EnemyType.CRIMSON_DRAGON })
    }
}
