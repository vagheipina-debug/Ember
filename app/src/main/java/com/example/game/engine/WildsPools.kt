package com.example.game.engine

import com.example.game.model.BiomeType
import com.example.game.model.EnemyType
import com.example.game.model.OreTier
import com.example.game.model.StatusReaction
import kotlin.random.Random

/**
 * Pooled transient simulation types mutated in-place (zero allocation during 60fps Canvas draws).
 */
class PooledParticle {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var size: Float = 5f
    var life: Float = 0f
    var maxLife: Float = 0.5f
    var colorArgb: Int = 0xFFFFD166.toInt()
    var gravity: Float = 160f
}

class FloatingPopup {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var vy: Float = -68f
    var text: String = ""
    var life: Float = 0f
    var maxLife: Float = 0.9f
    var colorArgb: Int = 0xFFFFFFFF.toInt()
    var isBig: Boolean = false
}

class ImpactCrater {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var radius: Float = 96f
    var timer: Float = 0f
    var maxTimer: Float = 0.45f
    var colorArgb: Int = 0xFFFFB703.toInt()
}

class EnemyEntity(
    val uid: Int,
    val type: EnemyType,
    var x: Float,
    var y: Float,
    val patrolMinX: Float,
    val patrolMaxX: Float,
) {
    var hp: Int = type.maxHp
    var facing: Float = -1f
    var patrolDir: Float = 1f
    var animTime: Float = Random.nextFloat() * 6f
    var hitFlashTimer: Float = 0f
    var staggerTimer: Float = 0f
    var attackCooldown: Float = 1.6f + Random.nextFloat() * 0.9f
    var windupTimer: Float = 0f
    var windupDuration: Float = 0f
    var windupKind: Int = 0 // 0=melee lunge, 1=fireball spread, 2=meteor rain
    var aggroActive: Boolean = false
    var knockbackVx: Float = 0f
    var dead: Boolean = false
    var deathFade: Float = 1f
    var bossPhaseCycle: Int = 0
    var shardIndex: Int = 0
    val status: EntityStatusContainer = EntityStatusContainer()
}

class OreNodeEntity(
    val uid: Int,
    val oreTier: OreTier,
    val x: Float,
    val y: Float,
    val maxHits: Int = 3,
    val shardIndex: Int = 0,
) {
    var remainingHits: Int = maxHits
    var hitFlash: Float = 0f
    var respawnTimer: Float = 0f
    val isDepleted: Boolean get() = remainingHits <= 0
}

class FireProjectile {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var radius: Float = 20f
    var damage: Int = 22
    var life: Float = 0f
    var colorArgb: Int = 0xFFFF5722.toInt()
}

class GroundHazard {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var radius: Float = 74f
    var timer: Float = 1.15f
    var maxTimer: Float = 1.15f
    var erupted: Boolean = false
    var damage: Int = 28
}

sealed class WildsEvent {
    data class OreMined(val oreId: String, val qty: Int, val xp: Int) : WildsEvent()
    data class EnemyDefeated(
        val type: EnemyType,
        val xp: Int,
        val gold: Int,
        val dropMaterialId: String,
    ) : WildsEvent()
    data class ReactionTriggered(val reaction: StatusReaction) : WildsEvent()
    data class BiomeChanged(val biome: BiomeType, val shardLabel: String) : WildsEvent()
    data class Sfx(val name: String) : WildsEvent()
    data object HeroDefeated : WildsEvent()
}
