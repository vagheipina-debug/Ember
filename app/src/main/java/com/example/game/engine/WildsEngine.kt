package com.example.game.engine

import androidx.compose.ui.graphics.Color
import com.example.game.model.*
import kotlin.math.*
import kotlin.random.Random

/**
 * Pooled particle entry mutated in-place (zero allocation during 60fps Canvas draws).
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
    var attackCooldown: Float = 1.6f + Random.nextFloat() * 0.9f
    var windupTimer: Float = 0f
    var windupDuration: Float = 0f
    var windupKind: Int = 0 // 0=melee lunge, 1=fireball spread, 2=meteor rain
    var aggroActive: Boolean = false
    var lungeVx: Float = 0f
    var knockbackVx: Float = 0f
    var dead: Boolean = false
    var deathFade: Float = 1f
    var bossPhaseCycle: Int = 0
    val status: EntityStatusContainer = EntityStatusContainer()
}

class OreNodeEntity(
    val uid: Int,
    val oreTier: OreTier,
    val x: Float,
    val y: Float,
    val maxHits: Int = 3,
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
    data class Sfx(val name: String) : WildsEvent()
    data object HeroDefeated : WildsEvent()
}

/**
 * High-performance 2.5D free-roam simulation engine for World 2 (Wilds Frontier).
 * Keeps particle & popup pools capped and pre-allocated for steady 60fps mobile play.
 */
class WildsEngine(
    biome: BiomeType = BiomeType.MOSSGROVE,
    maxHp: Int = 180,
) {
    companion object {
        const val WORLD_WIDTH = 2100f
        const val LANE_MIN_Y = 0.56f
        const val LANE_MAX_Y = 0.90f
        const val MAX_PARTICLES = 72
        const val MAX_POPUPS = 20
        const val MAX_PROJECTILES = 16
        const val MAX_HAZARDS = 8
        const val HEAL_COOLDOWN_SEC = 8.0f
        const val DASH_COOLDOWN_SEC = 1.05f
        const val MINE_RANGE = 118f
    }

    var biome: BiomeType = biome
        private set

    // Hero world state
    var heroX: Float = 260f
    var heroYNorm: Float = 0.74f // 0..1 screen-space height inside walkable lane
    var heroFacing: Float = 1f
    var heroHp: Int = maxHp
    var heroMaxHp: Int = maxHp
    var heroAnim: HeroAnimState = HeroAnimState.IDLE
    var heroAnimTime: Float = 0f
    var heroHitFlash: Float = 0f
    var invulnTimer: Float = 0f

    // Combat action timers
    var attackTimer: Float = 0f
    var attackCooldown: Float = 0f
    var comboStep: Int = 1
    var comboResetTimer: Float = 0f
    var mineTimer: Float = 0f
    var dashTimer: Float = 0f
    var dashCooldown: Float = 0f
    var dashDirX: Float = 1f
    var dashDirY: Float = 0f
    var healCooldown: Float = 0f
    var burstCharge: Float = 35f
    var slashArcTimer: Float = 0f
    var slashArcAngle: Float = 0f
    var slashColorArgb: Int = 0xFFFFD166.toInt()
    var hitCount: Int = 0
    var defeated: Boolean = false

    // Camera (smooth lerp follow) + shake + hit-stop
    var cameraX: Float = 0f
    var viewportWidth: Float = 960f
    var shakeIntensity: Float = 0f
    var hitStopTimer: Float = 0f
    var elapsedTime: Float = 0f

    // Entities & pre-allocated pools
    val enemies: MutableList<EnemyEntity> = mutableListOf()
    val oreNodes: MutableList<OreNodeEntity> = mutableListOf()
    val particles: Array<PooledParticle> = Array(MAX_PARTICLES) { PooledParticle() }
    val popups: Array<FloatingPopup> = Array(MAX_POPUPS) { FloatingPopup() }
    val projectiles: Array<FireProjectile> = Array(MAX_PROJECTILES) { FireProjectile() }
    val hazards: Array<GroundHazard> = Array(MAX_HAZARDS) { GroundHazard() }

    private var particleCursor = 0
    private var popupCursor = 0
    private val pendingEvents = mutableListOf<WildsEvent>()
    private var nextEnemyUid = 1

    init {
        loadBiome(biome, maxHp, healToFull = true)
    }

    fun drainEvents(): List<WildsEvent> {
        if (pendingEvents.isEmpty()) return emptyList()
        val copy = pendingEvents.toList()
        pendingEvents.clear()
        return copy
    }

    fun loadBiome(target: BiomeType, maxHp: Int, healToFull: Boolean) {
        biome = target
        heroMaxHp = maxHp
        if (healToFull || heroHp <= 0) heroHp = maxHp
        heroX = 240f
        heroYNorm = 0.75f
        heroFacing = 1f
        defeated = false
        heroAnim = HeroAnimState.IDLE
        attackTimer = 0f
        mineTimer = 0f
        dashTimer = 0f
        invulnTimer = 0.4f
        slashArcTimer = 0f
        cameraX = 0f
        shakeIntensity = 0f
        hitStopTimer = 0f

        enemies.clear()
        oreNodes.clear()
        particles.forEach { it.active = false }
        popups.forEach { it.active = false }
        projectiles.forEach { it.active = false }
        hazards.forEach { it.active = false }

        when (target) {
            BiomeType.MOSSGROVE -> {
                oreNodes.add(OreNodeEntity(1, OreTier.IRON, 470f, 0.67f))
                oreNodes.add(OreNodeEntity(2, OreTier.IRON, 980f, 0.82f))
                oreNodes.add(OreNodeEntity(3, OreTier.SUN_COPPER, 1480f, 0.69f))
                oreNodes.add(OreNodeEntity(4, OreTier.IRON, 1860f, 0.79f))

                spawnEnemy(EnemyType.ASH_ZOMBIE, 660f, 0.73f, 520f, 860f)
                spawnEnemy(EnemyType.FOREST_SLIME, 890f, 0.82f, 760f, 1080f)
                spawnEnemy(EnemyType.ASH_ZOMBIE, 1180f, 0.70f, 1020f, 1340f)
                spawnEnemy(EnemyType.ASH_ZOMBIE, 1450f, 0.80f, 1300f, 1620f)
                spawnEnemy(EnemyType.MOSS_KNIGHT, 1790f, 0.73f, 1580f, 1980f)
            }
            BiomeType.CRYSTAL_CAVERNS -> {
                oreNodes.add(OreNodeEntity(1, OreTier.FROST_QUARTZ, 440f, 0.68f))
                oreNodes.add(OreNodeEntity(2, OreTier.SUN_COPPER, 940f, 0.83f))
                oreNodes.add(OreNodeEntity(3, OreTier.FROST_QUARTZ, 1390f, 0.68f))
                oreNodes.add(OreNodeEntity(4, OreTier.FROST_QUARTZ, 1840f, 0.81f))

                spawnEnemy(EnemyType.CAVE_ZOMBIE, 680f, 0.72f, 540f, 880f)
                spawnEnemy(EnemyType.SHOCK_BEETLE, 1040f, 0.80f, 880f, 1220f)
                spawnEnemy(EnemyType.CAVE_ZOMBIE, 1320f, 0.70f, 1180f, 1480f)
                spawnEnemy(EnemyType.ICE_GOLEM, 1760f, 0.74f, 1540f, 1960f)
            }
            BiomeType.OBSIDIAN_CALDERA -> {
                oreNodes.add(OreNodeEntity(1, OreTier.EMBERITE, 430f, 0.67f))
                oreNodes.add(OreNodeEntity(2, OreTier.EMBERITE, 920f, 0.84f))
                oreNodes.add(OreNodeEntity(3, OreTier.MYTHRIL, 1840f, 0.66f))

                spawnEnemy(EnemyType.MAGMA_HOUND, 690f, 0.74f, 540f, 920f)
                spawnEnemy(EnemyType.MAGMA_HOUND, 1060f, 0.81f, 900f, 1240f)
                // Crimson Dragon Boss guarding the caldera plateau!
                spawnEnemy(EnemyType.CRIMSON_DRAGON, 1620f, 0.69f, 1280f, 1950f)
            }
        }
    }

    private fun spawnEnemy(type: EnemyType, x: Float, yNorm: Float, minX: Float, maxX: Float) {
        enemies.add(EnemyEntity(nextEnemyUid++, type, x, yNorm, minX, maxX))
    }

    fun nearestMineableNode(): OreNodeEntity? {
        var best: OreNodeEntity? = null
        var bestDist = MINE_RANGE
        for (node in oreNodes) {
            if (node.isDepleted) continue
            val dx = node.x - heroX
            val dy = (node.y - heroYNorm) * 320f
            val dist = hypot(dx, dy)
            if (dist <= bestDist) {
                bestDist = dist
                best = node
            }
        }
        return best
    }

    fun activeBoss(): EnemyEntity? = enemies.firstOrNull { !it.dead && it.type.isBoss }

    fun triggerHeal(): Boolean {
        if (defeated || healCooldown > 0f || heroHp >= heroMaxHp) return false
        val healAmount = (heroMaxHp * 0.45f).toInt().coerceAtLeast(35)
        heroHp = (heroHp + healAmount).coerceAtMost(heroMaxHp)
        healCooldown = HEAL_COOLDOWN_SEC
        spawnPopup(heroX, heroYNorm, "+$healAmount HP", 0xFF2ECC71.toInt(), big = true)
        spawnBurst(heroX, heroYNorm, 0xFF66BB6A.toInt(), 12, speed = 130f, gravity = -60f)
        pendingEvents.add(WildsEvent.Sfx("heal"))
        return true
    }

    fun triggerDash(inputX: Float, inputY: Float): Boolean {
        if (defeated || dashCooldown > 0f || dashTimer > 0f) return false
        val len = hypot(inputX, inputY)
        if (len > 0.15f) {
            dashDirX = inputX / len
            dashDirY = inputY / len
            heroFacing = if (dashDirX >= 0f) 1f else -1f
        } else {
            dashDirX = heroFacing
            dashDirY = 0f
        }
        dashTimer = 0.22f
        dashCooldown = DASH_COOLDOWN_SEC
        invulnTimer = 0.30f
        heroAnim = HeroAnimState.DASH
        spawnBurst(heroX, heroYNorm, 0xFF4FC3F7.toInt(), 8, speed = 110f, gravity = 0f)
        pendingEvents.add(WildsEvent.Sfx("dash"))
        return true
    }

    fun triggerMine(): Boolean {
        if (defeated || mineTimer > 0.08f) return false
        mineTimer = 0.28f
        heroAnim = HeroAnimState.MINE
        val node = nearestMineableNode()
        if (node == null) {
            spawnPopup(heroX, heroYNorm, "Move near ore", 0xFFFFD166.toInt(), big = false)
            return false
        }
        heroFacing = if (node.x >= heroX) 1f else -1f
        node.remainingHits -= 1
        node.hitFlash = 0.16f
        shakeIntensity = max(shakeIntensity, 5.5f)
        spawnBurst(node.x, node.y, oreColorArgb(node.oreTier), 12, speed = 180f, gravity = 240f)
        pendingEvents.add(WildsEvent.Sfx("mine"))

        if (node.isDepleted) {
            node.respawnTimer = 14f
            val qty = 2 + if (Random.nextFloat() < 0.35f) 1 else 0
            val xp = 12 + node.oreTier.tier * 6
            spawnPopup(node.x, node.y - 0.05f, "+$qty ${node.oreTier.displayName}", oreColorArgb(node.oreTier), big = true)
            pendingEvents.add(WildsEvent.OreMined(node.oreTier.id, qty, xp))
            shakeIntensity = max(shakeIntensity, 8.5f)
        } else {
            spawnPopup(node.x, node.y - 0.04f, "CRACK!", 0xFFFFF7ED.toInt(), big = false)
        }
        return true
    }

    fun triggerAttack(weapon: WeaponData, isBurst: Boolean = false): Boolean {
        if (defeated) return false
        if (isBurst && burstCharge < 100f) return false
        if (!isBurst && attackCooldown > 0f) return false

        if (isBurst) {
            burstCharge = 0f
            attackCooldown = 0.38f
            attackTimer = 0.34f
            comboStep = 3
            heroAnim = HeroAnimState.ATTACK_3
            shakeIntensity = max(shakeIntensity, 14f)
            pendingEvents.add(WildsEvent.Sfx("burst"))
        } else {
            attackCooldown = weapon.blueprint.swingCooldown
            attackTimer = 0.24f
            if (comboResetTimer > 0f) {
                comboStep = if (comboStep >= 3) 1 else comboStep + 1
            } else {
                comboStep = 1
            }
            comboResetTimer = 0.95f
            heroAnim = when (comboStep) {
                1 -> HeroAnimState.ATTACK_1
                2 -> HeroAnimState.ATTACK_2
                else -> HeroAnimState.ATTACK_3
            }
            pendingEvents.add(WildsEvent.Sfx("slash"))
        }

        slashArcTimer = 0.20f
        slashArcAngle = when (comboStep) {
            1 -> -0.5f
            2 -> 0.55f
            else -> 0f
        }
        slashColorArgb = colorToArgb(weapon.auraColor)

        // Forgiving melee hitbox so combat feels super snappy
        val reach = weapon.blueprint.rangePx + if (isBurst) 88f else 28f
        val verticalAllowance = if (isBurst) 0.26f else 0.16f
        var hitAny = false

        for (enemy in enemies) {
            if (enemy.dead) continue
            val dx = enemy.x - heroX
            val dyNorm = abs(enemy.y - heroYNorm)
            val inFront = isBurst || (dx * heroFacing >= -46f)
            if (inFront && abs(dx) <= reach + enemy.type.radius && dyNorm <= verticalAllowance) {
                hitAny = true
                applyHitToEnemy(enemy, weapon, isBurst)
            }
        }

        if (hitAny) {
            hitStopTimer = if (isBurst) 0.065f else 0.028f
            shakeIntensity = max(shakeIntensity, if (isBurst) 16f else if (comboStep == 3) 9f else 5f)
        }
        return hitAny
    }

    private fun applyHitToEnemy(enemy: EnemyEntity, weapon: WeaponData, isBurst: Boolean) {
        val isCrit = isBurst || Random.nextFloat() < weapon.critChance
        val dmg = StatusEngine.calculateFinalHitDamage(
            weapon = weapon,
            enemyType = enemy.type,
            container = enemy.status,
            comboStep = comboStep,
            isCrit = isCrit,
            isBurst = isBurst,
        )
        enemy.hp = (enemy.hp - dmg).coerceAtLeast(0)
        enemy.hitFlashTimer = 0.14f
        enemy.aggroActive = true
        enemy.knockbackVx = heroFacing * if (enemy.type.isBoss) 58f else 175f
        hitCount += 1
        if (!isBurst) {
            burstCharge = (burstCharge + 10f).coerceAtMost(100f)
        }

        val popupColor = if (isBurst) colorToArgb(weapon.auraColor) else if (isCrit) 0xFFFFD166.toInt() else 0xFFFFFFFF.toInt()
        val label = if (isCrit) "$dmg!" else "$dmg"
        spawnPopup(enemy.x, enemy.y - 0.09f, label, popupColor, big = isCrit || isBurst)
        spawnBurst(
            enemy.x,
            enemy.y - 0.03f,
            colorToArgb(weapon.auraColor),
            if (isBurst) 18 else 8,
            speed = if (isBurst) 240f else 155f,
            gravity = 190f,
        )

        // Apply StatusEngine buildup & reactions
        val results = StatusEngine.applyWeaponStatuses(
            container = enemy.status,
            weapon = weapon,
            enemyType = enemy.type,
            buildupMultiplier = if (isBurst) 2.2f else 1.0f,
        )
        for (res in results) {
            if (res.interruptAttack && enemy.windupTimer > 0f && !enemy.type.isBoss) {
                enemy.windupTimer = 0f
            }
            val reaction = res.reaction
            if (reaction != null) {
                enemy.hp = (enemy.hp - res.reactionDamage).coerceAtLeast(0)
                spawnPopup(
                    enemy.x,
                    enemy.y - 0.16f,
                    "${reaction.displayName} ${res.reactionDamage}",
                    colorToArgb(reaction.color),
                    big = true,
                )
                spawnBurst(enemy.x, enemy.y - 0.04f, colorToArgb(reaction.color), 16, speed = 260f, gravity = 120f)
                shakeIntensity = max(shakeIntensity, 12f)
                pendingEvents.add(WildsEvent.Sfx("burst"))
            } else if (res.triggeredStatus != null) {
                spawnPopup(
                    enemy.x,
                    enemy.y - 0.13f,
                    res.triggeredStatus.shortName,
                    colorToArgb(res.triggeredStatus.color),
                    big = false,
                )
            }
        }

        if (enemy.hp <= 0 && !enemy.dead) {
            handleEnemyDefeated(enemy)
        }
    }

    private fun handleEnemyDefeated(enemy: EnemyEntity) {
        enemy.dead = true
        enemy.deathFade = 1f
        spawnBurst(enemy.x, enemy.y - 0.04f, 0xFFFFB703.toInt(), 18, speed = 210f, gravity = 170f)
        spawnPopup(enemy.x, enemy.y - 0.14f, "+${enemy.type.goldReward}g", 0xFFFFD166.toInt(), big = true)
        pendingEvents.add(
            WildsEvent.EnemyDefeated(
                type = enemy.type,
                xp = enemy.type.xpReward,
                gold = enemy.type.goldReward,
                dropMaterialId = enemy.type.dropMaterialId,
            ),
        )
        pendingEvents.add(WildsEvent.Sfx("enemy_down"))
    }

    fun step(rawDt: Float, moveX: Float, moveY: Float) {
        val dt = rawDt.coerceIn(0f, 0.05f)
        elapsedTime += dt

        // Shake & hit-stop always decay smoothly
        shakeIntensity = (shakeIntensity - dt * 32f).coerceAtLeast(0f)
        if (hitStopTimer > 0f) {
            hitStopTimer -= dt
            return
        }

        // Update particles and popups even if defeated
        updateParticles(dt)
        updatePopups(dt)

        if (defeated) return

        // Timers
        if (attackCooldown > 0f) attackCooldown = (attackCooldown - dt).coerceAtLeast(0f)
        if (attackTimer > 0f) attackTimer = (attackTimer - dt).coerceAtLeast(0f)
        if (mineTimer > 0f) mineTimer = (mineTimer - dt).coerceAtLeast(0f)
        if (dashCooldown > 0f) dashCooldown = (dashCooldown - dt).coerceAtLeast(0f)
        if (healCooldown > 0f) healCooldown = (healCooldown - dt).coerceAtLeast(0f)
        if (invulnTimer > 0f) invulnTimer = (invulnTimer - dt).coerceAtLeast(0f)
        if (heroHitFlash > 0f) heroHitFlash = (heroHitFlash - dt).coerceAtLeast(0f)
        if (slashArcTimer > 0f) slashArcTimer = (slashArcTimer - dt).coerceAtLeast(0f)
        if (comboResetTimer > 0f) {
            comboResetTimer = (comboResetTimer - dt).coerceAtLeast(0f)
            if (comboResetTimer == 0f) comboStep = 1
        }

        // Hero movement
        if (dashTimer > 0f) {
            dashTimer = (dashTimer - dt).coerceAtLeast(0f)
            heroX = (heroX + dashDirX * 690f * dt).coerceIn(72f, WORLD_WIDTH - 72f)
            heroYNorm = (heroYNorm + dashDirY * 0.85f * dt).coerceIn(LANE_MIN_Y, LANE_MAX_Y)
            heroAnim = HeroAnimState.DASH
        } else {
            val mag = hypot(moveX, moveY)
            val moving = mag > 0.12f
            if (moving && attackTimer <= 0.08f && mineTimer <= 0.08f) {
                val speed = 285f
                heroX = (heroX + moveX * speed * dt).coerceIn(72f, WORLD_WIDTH - 72f)
                heroYNorm = (heroYNorm + moveY * 0.42f * dt).coerceIn(LANE_MIN_Y, LANE_MAX_Y)
                if (abs(moveX) > 0.08f) heroFacing = if (moveX >= 0f) 1f else -1f
                heroAnim = HeroAnimState.WALK
            } else if (attackTimer <= 0f && mineTimer <= 0f) {
                heroAnim = HeroAnimState.IDLE
            }
        }
        heroAnimTime += dt

        // Smooth lerp camera follow tied to player world X
        val targetCam = (heroX - viewportWidth * 0.36f)
            .coerceIn(0f, (WORLD_WIDTH - viewportWidth).coerceAtLeast(0f))
        val lerpAlpha = (1f - exp(-7.2f * dt)).coerceIn(0f, 1f)
        cameraX += (targetCam - cameraX) * lerpAlpha

        // Ore node flashes & respawn
        for (node in oreNodes) {
            if (node.hitFlash > 0f) node.hitFlash = (node.hitFlash - dt).coerceAtLeast(0f)
            if (node.isDepleted) {
                node.respawnTimer -= dt
                if (node.respawnTimer <= 0f) {
                    node.remainingHits = node.maxHits
                }
            }
        }

        // Enemies & Status ticks
        updateEnemies(dt)
        updateProjectiles(dt)
        updateHazards(dt)
    }

    private fun updateEnemies(dt: Float) {
        val iterator = enemies.iterator()
        while (iterator.hasNext()) {
            val e = iterator.next()
            if (e.dead) {
                e.deathFade -= dt * 2.2f
                if (e.deathFade <= 0f) iterator.remove()
                continue
            }

            e.animTime += dt
            if (e.hitFlashTimer > 0f) e.hitFlashTimer = (e.hitFlashTimer - dt).coerceAtLeast(0f)

            // Apply knockback decay
            if (abs(e.knockbackVx) > 2f) {
                e.x = (e.x + e.knockbackVx * dt).coerceIn(80f, WORLD_WIDTH - 80f)
                e.knockbackVx *= exp(-8f * dt)
            }

            // StatusEngine tick (DoT, Freeze slow, Bleed rupture)
            val tickEvents = StatusEngine.tick(e.status, dt)
            for (te in tickEvents) {
                e.hp = (e.hp - te.damage).coerceAtLeast(0)
                val label = if (te.isRupture) "RUPTURE ${te.damage}!" else "${te.damage}"
                spawnPopup(e.x, e.y - 0.11f, label, colorToArgb(te.element.color), big = te.isRupture)
                if (te.interrupted && e.windupTimer > 0f && !e.type.isBoss) e.windupTimer = 0f
                if (e.hp <= 0) {
                    handleEnemyDefeated(e)
                    break
                }
            }
            if (e.dead) continue

            val speedMult = e.status.speedMultiplier()
            val dx = heroX - e.x
            val dy = (heroYNorm - e.y) * 320f
            val dist = hypot(dx, dy)

            // Aggro check
            val aggroRange = if (e.type == EnemyType.CRIMSON_DRAGON) 680f else 390f
            if (dist < aggroRange) e.aggroActive = true

            if (e.windupTimer > 0f) {
                e.windupTimer -= dt * speedMult
                e.facing = if (dx >= 0f) 1f else -1f
                if (e.windupTimer <= 0f) {
                    executeEnemyAttack(e, dx, dy)
                }
                continue
            }

            if (e.attackCooldown > 0f) {
                e.attackCooldown -= dt * speedMult
            }

            if (!e.aggroActive) {
                // Patrolling AI (e.g., Mossgrove Zombies pacing cleanly along the ruin path)
                e.x += e.patrolDir * (e.type.speed * 0.48f) * speedMult * dt
                e.facing = e.patrolDir
                if (e.x >= e.patrolMaxX) e.patrolDir = -1f
                if (e.x <= e.patrolMinX) e.patrolDir = 1f
            } else if (e.type == EnemyType.CRIMSON_DRAGON) {
                // Crimson Dragon Boss AI: glides at ranged distance, fires fireballs & meteor rings!
                e.facing = if (dx >= 0f) 1f else -1f
                val preferredDist = 290f
                if (abs(dx) < preferredDist - 70f) {
                    e.x = (e.x - e.facing * e.type.speed * 0.65f * speedMult * dt).coerceIn(140f, WORLD_WIDTH - 120f)
                } else if (abs(dx) > preferredDist + 110f) {
                    e.x = (e.x + e.facing * e.type.speed * 0.8f * speedMult * dt).coerceIn(140f, WORLD_WIDTH - 120f)
                }
                e.y = (e.y + sign(heroYNorm - e.y) * 0.08f * speedMult * dt).coerceIn(LANE_MIN_Y, LANE_MAX_Y - 0.04f)

                if (e.attackCooldown <= 0f) {
                    e.bossPhaseCycle = (e.bossPhaseCycle + 1) % 3
                    when (e.bossPhaseCycle) {
                        0 -> {
                            e.windupKind = 1 // Triple Fireball Spread
                            e.windupDuration = 0.72f
                            e.windupTimer = e.windupDuration
                        }
                        1 -> {
                            e.windupKind = 2 // Meteor Flame Ground Hazards
                            e.windupDuration = 0.65f
                            e.windupTimer = e.windupDuration
                        }
                        else -> {
                            e.windupKind = 0 // Swoop Claw Rush
                            e.windupDuration = 0.78f
                            e.windupTimer = e.windupDuration
                        }
                    }
                    e.attackCooldown = 2.5f
                }
            } else {
                // Standard chasing mob (Zombies, Slimes, Beetles, Golem, Moss Knight, Magma Hound)
                e.facing = if (dx >= 0f) 1f else -1f
                if (abs(dx) > 68f || abs(dy) > 36f) {
                    e.x = (e.x + e.facing * e.type.speed * speedMult * dt).coerceIn(80f, WORLD_WIDTH - 80f)
                    e.y = (e.y + sign(heroYNorm - e.y) * 0.14f * speedMult * dt).coerceIn(LANE_MIN_Y, LANE_MAX_Y)
                }
                if (dist <= 112f && e.attackCooldown <= 0f) {
                    e.windupKind = 0
                    e.windupDuration = if (e.type.isBoss) 0.75f else 0.58f
                    e.windupTimer = e.windupDuration
                    e.attackCooldown = if (e.type.isBoss) 2.2f else 1.85f
                }
            }
        }
    }

    private fun executeEnemyAttack(e: EnemyEntity, dx: Float, dy: Float) {
        when (e.windupKind) {
            1 -> {
                // Crimson Dragon Ranged Fireball Spread!
                val baseAngle = atan2(dy, dx)
                val angles = listOf(-0.26f, 0f, 0.26f)
                for (offset in angles) {
                    val a = baseAngle + offset
                    spawnProjectile(
                        x = e.x + e.facing * 52f,
                        y = e.y - 0.04f,
                        vx = cos(a) * 390f,
                        vy = sin(a) * 0.62f,
                        damage = e.type.damage,
                    )
                }
                pendingEvents.add(WildsEvent.Sfx("fireball"))
                shakeIntensity = max(shakeIntensity, 6f)
            }
            2 -> {
                // Crimson Dragon Meteor Flame Rain around hero
                spawnHazard(heroX, heroYNorm, damage = e.type.damage + 6)
                spawnHazard((heroX + 145f).coerceIn(100f, WORLD_WIDTH - 100f), (heroYNorm - 0.05f).coerceIn(LANE_MIN_Y, LANE_MAX_Y), damage = e.type.damage)
                spawnHazard((heroX - 135f).coerceIn(100f, WORLD_WIDTH - 100f), (heroYNorm + 0.04f).coerceIn(LANE_MIN_Y, LANE_MAX_Y), damage = e.type.damage)
                pendingEvents.add(WildsEvent.Sfx("fireball"))
            }
            else -> {
                // Forgiving melee lunge check
                val lungeStep = if (e.type.isBoss) 82f else 48f
                e.x = (e.x + e.facing * lungeStep).coerceIn(80f, WORLD_WIDTH - 80f)
                val distX = abs(heroX - e.x)
                val distY = abs(heroYNorm - e.y)
                if (distX <= e.type.radius + 70f && distY <= 0.12f) {
                    damageHero(e.type.damage, e.facing)
                }
            }
        }
    }

    private fun damageHero(amount: Int, pushDir: Float) {
        if (invulnTimer > 0f || defeated) return
        heroHp = (heroHp - amount).coerceAtLeast(0)
        heroHitFlash = 0.22f
        invulnTimer = 0.65f
        heroX = (heroX + pushDir * 36f).coerceIn(72f, WORLD_WIDTH - 72f)
        shakeIntensity = max(shakeIntensity, 11f)
        spawnPopup(heroX, heroYNorm - 0.10f, "-$amount", 0xFFFF3D3D.toInt(), big = true)
        spawnBurst(heroX, heroYNorm - 0.04f, 0xFFFF5252.toInt(), 9, speed = 150f, gravity = 180f)
        pendingEvents.add(WildsEvent.Sfx("hit"))

        if (heroHp <= 0) {
            defeated = true
            pendingEvents.add(WildsEvent.HeroDefeated)
        }
    }

    private fun updateProjectiles(dt: Float) {
        for (p in projectiles) {
            if (!p.active) continue
            p.life -= dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            if (Random.nextFloat() < 0.45f) {
                spawnSingleParticle(p.x, p.y, -p.vx * 0.12f, -15f, 6f, 0.22f, 0xFFFFAB40.toInt(), -20f)
            }
            val dx = abs(p.x - heroX)
            val dy = abs(p.y - heroYNorm) * 320f
            if (dx <= p.radius + 24f && dy <= p.radius + 32f) {
                damageHero(p.damage, if (p.vx >= 0f) 1f else -1f)
                spawnBurst(p.x, p.y, 0xFFFF5722.toInt(), 12, speed = 180f, gravity = 140f)
                p.active = false
                continue
            }
            if (p.life <= 0f || p.x < 0f || p.x > WORLD_WIDTH) {
                p.active = false
            }
        }
    }

    private fun updateHazards(dt: Float) {
        for (h in hazards) {
            if (!h.active) continue
            h.timer -= dt
            if (!h.erupted && h.timer <= 0f) {
                h.erupted = true
                h.timer = 0.28f
                shakeIntensity = max(shakeIntensity, 10f)
                spawnBurst(h.x, h.y, 0xFFFF6B1A.toInt(), 16, speed = 210f, gravity = -100f)
                val dist = hypot(heroX - h.x, (heroYNorm - h.y) * 300f)
                if (dist <= h.radius + 14f) {
                    damageHero(h.damage, if (heroX >= h.x) 1f else -1f)
                }
            } else if (h.erupted && h.timer <= 0f) {
                h.active = false
            }
        }
    }

    private fun spawnProjectile(x: Float, y: Float, vx: Float, vy: Float, damage: Int) {
        val slot = projectiles.firstOrNull { !it.active } ?: return
        slot.active = true
        slot.x = x
        slot.y = y
        slot.vx = vx
        slot.vy = vy
        slot.radius = 20f
        slot.damage = damage
        slot.life = 2.8f
        slot.colorArgb = 0xFFFF5722.toInt()
    }

    private fun spawnHazard(x: Float, y: Float, damage: Int) {
        val slot = hazards.firstOrNull { !it.active } ?: return
        slot.active = true
        slot.x = x
        slot.y = y
        slot.radius = 74f
        slot.maxTimer = 1.1f
        slot.timer = 1.1f
        slot.erupted = false
        slot.damage = damage
    }

    fun spawnBurst(x: Float, y: Float, colorArgb: Int, count: Int, speed: Float, gravity: Float) {
        for (i in 0 until count) {
            val angle = Random.nextFloat() * (2f * PI.toFloat())
            val mag = speed * (0.45f + Random.nextFloat() * 0.65f)
            spawnSingleParticle(
                x = x,
                y = y,
                vx = cos(angle) * mag,
                vy = sin(angle) * mag - 45f,
                size = 4f + Random.nextFloat() * 6f,
                maxLife = 0.28f + Random.nextFloat() * 0.34f,
                colorArgb = colorArgb,
                gravity = gravity,
            )
        }
    }

    private fun spawnSingleParticle(
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        size: Float,
        maxLife: Float,
        colorArgb: Int,
        gravity: Float,
    ) {
        val p = particles[particleCursor]
        particleCursor = (particleCursor + 1) % MAX_PARTICLES
        p.active = true
        p.x = x
        p.y = y
        p.vx = vx
        p.vy = vy
        p.size = size
        p.life = maxLife
        p.maxLife = maxLife
        p.colorArgb = colorArgb
        p.gravity = gravity
    }

    private fun spawnPopup(x: Float, y: Float, text: String, colorArgb: Int, big: Boolean) {
        val pop = popups[popupCursor]
        popupCursor = (popupCursor + 1) % MAX_POPUPS
        pop.active = true
        pop.x = x + (Random.nextFloat() - 0.5f) * 26f
        pop.y = y
        pop.vy = if (big) -0.18f else -0.14f
        pop.text = text
        pop.life = if (big) 0.95f else 0.72f
        pop.maxLife = pop.life
        pop.colorArgb = colorArgb
        pop.isBig = big
    }

    private fun updateParticles(dt: Float) {
        for (p in particles) {
            if (!p.active) continue
            p.life -= dt
            if (p.life <= 0f) {
                p.active = false
                continue
            }
            p.x += p.vx * dt
            p.vy += p.gravity * dt
            p.y += (p.vy / 420f) * dt
        }
    }

    private fun updatePopups(dt: Float) {
        for (pop in popups) {
            if (!pop.active) continue
            pop.life -= dt
            if (pop.life <= 0f) {
                pop.active = false
                continue
            }
            pop.y += pop.vy * dt
        }
    }

    private fun colorToArgb(color: Color): Int {
        val a = (color.alpha * 255f).toInt().coerceIn(0, 255)
        val r = (color.red * 255f).toInt().coerceIn(0, 255)
        val g = (color.green * 255f).toInt().coerceIn(0, 255)
        val b = (color.blue * 255f).toInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun oreColorArgb(tier: OreTier): Int = colorToArgb(tier.tint)
}
