package com.example.game.engine

import androidx.compose.ui.graphics.Color
import com.example.game.model.*
import kotlin.math.*
import kotlin.random.Random

/**
 * High-performance 2.5D free-roam simulation engine for World 2 (Wilds Frontier).
 * Features distinct per-blueprint swing feel, dramatic reaction flashes & hitstop,
 * enemy stagger, impact craters, first-swing legendary fanfare, and pooled entities.
 */
class WildsEngine(
    biome: BiomeType = BiomeType.MOSSGROVE,
    maxHp: Int = 180,
) {
    companion object {
        const val WORLD_WIDTH = WorldShardRegistry.WORLD_WIDTH
        const val AI_ACTIVE_RANGE = 980f
        const val LANE_MIN_Y = 0.56f
        const val LANE_MAX_Y = 0.90f
        const val MAX_PARTICLES = 72
        const val MAX_POPUPS = 20
        const val MAX_PROJECTILES = 16
        const val MAX_HAZARDS = 8
        const val MAX_CRATERS = 4
        const val HEAL_COOLDOWN_SEC = 8.0f
        const val DASH_COOLDOWN_SEC = 1.05f
        const val MINE_RANGE = 118f
    }

    var biome: BiomeType = biome
        private set
    var previousBiome: BiomeType = biome
        private set
    var biomeBlendAlpha: Float = 1f
        private set
    var currentShardIndex: Int = 0
        private set
    val loadedShardIndices: MutableSet<Int> = mutableSetOf()
    private val defeatedEnemyUids: MutableSet<Int> = mutableSetOf()

    // Hero world state
    var heroX: Float = 260f
    var heroYNorm: Float = 0.74f
    var heroFacing: Float = 1f
    var heroHp: Int = maxHp
    var heroMaxHp: Int = maxHp
    var heroAnim: HeroAnimState = HeroAnimState.IDLE
    var heroAnimTime: Float = 0f
    var heroHitFlash: Float = 0f
    var invulnTimer: Float = 0f

    // Combat action timers & blueprint visual trail state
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
    var burstCharge: Float = 45f
    var slashArcTimer: Float = 0f
    var slashArcMax: Float = 0.22f
    var slashBlueprint: WeaponBlueprint = WeaponBlueprint.BLADE
    var slashColorArgb: Int = 0xFFFFD166.toInt()
    var hitCount: Int = 0
    var defeated: Boolean = false
    var firstSwingWeaponId: Long = -1L

    // Full-screen elemental reaction flash feedback
    var reactionFlashTimer: Float = 0f
    var reactionFlashColorArgb: Int = 0xFFFF9800.toInt()
    var reactionBannerText: String = ""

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
    val craters: Array<ImpactCrater> = Array(MAX_CRATERS) { ImpactCrater() }

    private var particleCursor = 0
    private var popupCursor = 0
    private var craterCursor = 0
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

    fun armFirstSwing(weapon: WeaponData) {
        if (weapon.rarity >= Rarity.LEGENDARY) {
            firstSwingWeaponId = weapon.id
        }
    }

    fun loadBiome(target: BiomeType, maxHp: Int, healToFull: Boolean) {
        biome = target
        previousBiome = target
        biomeBlendAlpha = 1f
        heroMaxHp = maxHp
        if (healToFull || heroHp <= 0) heroHp = maxHp
        heroX = WorldShardRegistry.fastTravelX(target)
        heroYNorm = 0.75f
        heroFacing = 1f
        defeated = false
        heroAnim = HeroAnimState.IDLE
        attackTimer = 0f
        mineTimer = 0f
        dashTimer = 0f
        invulnTimer = 0.4f
        slashArcTimer = 0f
        reactionFlashTimer = 0f
        shakeIntensity = 0f
        hitStopTimer = 0f

        enemies.clear()
        oreNodes.clear()
        loadedShardIndices.clear()
        defeatedEnemyUids.clear()
        particles.forEach { it.active = false }
        popups.forEach { it.active = false }
        projectiles.forEach { it.active = false }
        hazards.forEach { it.active = false }
        craters.forEach { it.active = false }

        currentShardIndex = WorldShardRegistry.shardIndexAt(heroX)
        streamShardsAround(currentShardIndex)
        cameraX = (heroX - viewportWidth * 0.36f)
            .coerceIn(0f, (WORLD_WIDTH - viewportWidth).coerceAtLeast(0f))
    }

    /** Seamless waystone jump keeping defeated bosses and world state intact. */
    fun fastTravelTo(target: BiomeType) {
        val destX = WorldShardRegistry.fastTravelX(target)
        previousBiome = biome
        biome = target
        biomeBlendAlpha = if (previousBiome == target) 1f else 0f
        heroX = destX
        heroYNorm = 0.75f
        heroFacing = 1f
        invulnTimer = 0.6f
        projectiles.forEach { it.active = false }
        hazards.forEach { it.active = false }
        currentShardIndex = WorldShardRegistry.shardIndexAt(heroX)
        streamShardsAround(currentShardIndex)
        cameraX = (heroX - viewportWidth * 0.36f)
            .coerceIn(0f, (WORLD_WIDTH - viewportWidth).coerceAtLeast(0f))
        spawnBurst(heroX, heroYNorm - 0.04f, colorToArgb(target.accentColor), 16, speed = 220f, gravity = -40f)
        pendingEvents.add(WildsEvent.BiomeChanged(target, WorldShardRegistry.shardAt(heroX).label))
    }

    private fun streamShardsAround(centerIdx: Int) {
        val wanted = ((centerIdx - 1)..(centerIdx + 1))
            .filter { it in 0 until WorldShardRegistry.SHARD_COUNT }
            .toSet()

        // Unload distant shards cleanly
        val toUnload = loadedShardIndices - wanted
        if (toUnload.isNotEmpty()) {
            enemies.removeAll { it.shardIndex in toUnload }
            oreNodes.removeAll { it.shardIndex in toUnload }
            loadedShardIndices.removeAll(toUnload)
        }

        // Load newly entered neighbor shards
        for (idx in wanted) {
            if (idx in loadedShardIndices) continue
            val shard = WorldShardRegistry.SHARDS[idx]
            for (os in shard.oreSpawns) {
                oreNodes.add(OreNodeEntity(os.uid, os.oreTier, os.x, os.yNorm, maxHits = 3, shardIndex = idx))
            }
            for (es in shard.enemySpawns) {
                if (es.uid in defeatedEnemyUids) continue
                val entity = EnemyEntity(es.uid, es.type, es.x, es.yNorm, es.patrolMinX, es.patrolMaxX).apply {
                    shardIndex = idx
                }
                enemies.add(entity)
            }
            loadedShardIndices.add(idx)
        }
    }

    private fun updateShardAndBiomeTransitions(dt: Float) {
        if (biomeBlendAlpha < 1f) {
            biomeBlendAlpha = (biomeBlendAlpha + dt * 1.4f).coerceAtMost(1f)
        }
        val newIdx = WorldShardRegistry.shardIndexAt(heroX)
        if (newIdx != currentShardIndex) {
            currentShardIndex = newIdx
            streamShardsAround(newIdx)
            val newShard = WorldShardRegistry.SHARDS[newIdx]
            if (newShard.biome != biome) {
                previousBiome = biome
                biome = newShard.biome
                biomeBlendAlpha = 0f
                pendingEvents.add(WildsEvent.BiomeChanged(newShard.biome, newShard.label))
            } else {
                spawnPopup(heroX, heroYNorm - 0.14f, newShard.label, colorToArgb(newShard.biome.accentColor), big = true)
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

    fun bossDangerLabel(): String? {
        val boss = activeBoss() ?: return null
        if (boss.windupTimer <= 0f) return null
        return when (boss.windupKind) {
            1 -> "DANGER: FIREBALL BARRAGE!"
            2 -> "DANGER: METEOR FLAME RAIN!"
            else -> "DANGER: ${boss.type.displayName.uppercase()} ATTACK!"
        }
    }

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
        spawnBurst(node.x, node.y, colorToArgb(node.oreTier.tint), 12, speed = 180f, gravity = 240f)
        pendingEvents.add(WildsEvent.Sfx("mine"))

        if (node.isDepleted) {
            node.respawnTimer = 14f
            val qty = 2 + if (Random.nextFloat() < 0.35f) 1 else 0
            val xp = 12 + node.oreTier.tier * 6
            spawnPopup(node.x, node.y - 0.05f, "+$qty ${node.oreTier.displayName}", colorToArgb(node.oreTier.tint), big = true)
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

        val isFirstSwing = weapon.id == firstSwingWeaponId && weapon.id > 0L
        if (isFirstSwing) {
            firstSwingWeaponId = -1L
            spawnPopup(heroX, heroYNorm - 0.14f, "${weapon.rarity.displayName.uppercase()} UNLEASHED!", colorToArgb(weapon.rarity.color), big = true)
            spawnBurst(heroX + heroFacing * 46f, heroYNorm - 0.04f, colorToArgb(weapon.rarity.color), 18, speed = 250f, gravity = 90f)
            pendingEvents.add(WildsEvent.Sfx("first_swing"))
        }

        if (isBurst) {
            burstCharge = 0f
            attackCooldown = 0.38f
            attackTimer = 0.34f
            comboStep = 3
            heroAnim = HeroAnimState.ATTACK_3
            shakeIntensity = max(shakeIntensity, 15f)
            pendingEvents.add(WildsEvent.Sfx("burst"))
        } else {
            attackCooldown = weapon.blueprint.swingCooldown
            attackTimer = when (weapon.blueprint) {
                WeaponBlueprint.GREATSWORD, WeaponBlueprint.WAR_HAMMER -> 0.30f
                WeaponBlueprint.TWIN_DAGGERS -> 0.18f
                else -> 0.24f
            }
            comboStep = if (comboResetTimer > 0f) {
                if (comboStep >= 3) 1 else comboStep + 1
            } else {
                1
            }
            comboResetTimer = 0.95f
            heroAnim = when (comboStep) {
                1 -> HeroAnimState.ATTACK_1
                2 -> HeroAnimState.ATTACK_2
                else -> HeroAnimState.ATTACK_3
            }
            // Distinct swing audio per blueprint!
            val sfx = when (weapon.blueprint) {
                WeaponBlueprint.TWIN_DAGGERS -> "slash_fast"
                WeaponBlueprint.GREATSWORD -> "slash_heavy"
                WeaponBlueprint.WAR_HAMMER -> "hammer_slam"
                else -> "slash"
            }
            pendingEvents.add(WildsEvent.Sfx(sfx))
        }

        // Blueprint-specific slash arc & impact crater
        slashBlueprint = weapon.blueprint
        slashArcMax = if (weapon.blueprint == WeaponBlueprint.GREATSWORD) 0.28f else 0.21f
        slashArcTimer = slashArcMax
        slashColorArgb = colorToArgb(weapon.auraColor)

        if (weapon.blueprint == WeaponBlueprint.WAR_HAMMER || isBurst) {
            spawnCrater(
                x = heroX + heroFacing * 68f,
                y = heroYNorm,
                radius = if (isBurst) 130f else 98f,
                colorArgb = colorToArgb(weapon.auraColor),
            )
            shakeIntensity = max(shakeIntensity, if (isBurst) 16f else 10.5f)
        }

        // Twin Daggers perform a 2-hit rapid flurry per attack!
        val strikes = if (weapon.blueprint == WeaponBlueprint.TWIN_DAGGERS && !isBurst) 2 else 1
        val reach = weapon.blueprint.rangePx + if (isBurst) 90f else 28f
        val verticalAllowance = if (isBurst) 0.28f else if (weapon.blueprint == WeaponBlueprint.HALBERD) 0.14f else 0.18f
        var hitAny = false
        var hadHeavyImpact = isFirstSwing

        for (hitIndex in 0 until strikes) {
            for (enemy in enemies) {
                if (enemy.dead) continue
                val dx = enemy.x - heroX
                val dyNorm = abs(enemy.y - heroYNorm)
                val inFront = isBurst || (dx * heroFacing >= -46f)
                if (inFront && abs(dx) <= reach + enemy.type.radius && dyNorm <= verticalAllowance) {
                    hitAny = true
                    if (applyHitToEnemy(enemy, weapon, isBurst, flurryOffset = hitIndex)) {
                        hadHeavyImpact = true
                    }
                }
            }
        }

        if (hitAny) {
            hitStopTimer = when {
                isBurst -> 0.075f
                hadHeavyImpact -> 0.050f
                weapon.blueprint == WeaponBlueprint.GREATSWORD || weapon.blueprint == WeaponBlueprint.WAR_HAMMER -> 0.045f
                else -> 0.025f
            }
            val shakeBoost = when (weapon.blueprint) {
                WeaponBlueprint.WAR_HAMMER -> 12f
                WeaponBlueprint.GREATSWORD -> 11f
                WeaponBlueprint.HALBERD -> 7.5f
                else -> 6f
            }
            shakeIntensity = max(shakeIntensity, if (isBurst) 17f else if (hadHeavyImpact) shakeBoost + 4f else shakeBoost)
        }
        return hitAny
    }

    private fun applyHitToEnemy(
        enemy: EnemyEntity,
        weapon: WeaponData,
        isBurst: Boolean,
        flurryOffset: Int,
    ): Boolean {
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

        // Distinct knockback per blueprint!
        val kbBase = when (weapon.blueprint) {
            WeaponBlueprint.WAR_HAMMER -> 280f
            WeaponBlueprint.GREATSWORD -> 235f
            WeaponBlueprint.HALBERD -> 190f
            WeaponBlueprint.BLADE -> 165f
            WeaponBlueprint.TWIN_DAGGERS -> 105f
        }
        enemy.knockbackVx = heroFacing * if (enemy.type.isBoss) kbBase * 0.34f else kbBase

        // Vampiric modifier heals hero on critical hits!
        if (isCrit && weapon.modifier == WeaponModifier.VAMPIRIC && heroHp < heroMaxHp) {
            val leech = (heroMaxHp * 0.08f).toInt().coerceAtLeast(8)
            heroHp = (heroHp + leech).coerceAtMost(heroMaxHp)
            spawnPopup(heroX, heroYNorm - 0.10f, "+$leech", 0xFF2ECC71.toInt(), big = false)
        }

        hitCount += 1
        if (!isBurst) {
            burstCharge = (burstCharge + if (weapon.blueprint == WeaponBlueprint.TWIN_DAGGERS) 7f else 11f).coerceAtMost(100f)
        }

        val popupColor = if (isBurst) colorToArgb(weapon.auraColor) else if (isCrit) 0xFFFFD166.toInt() else 0xFFFFFFFF.toInt()
        val label = if (isCrit) "$dmg!" else "$dmg"
        spawnPopup(enemy.x, enemy.y - 0.09f - flurryOffset * 0.045f, label, popupColor, big = isCrit || isBurst)
        spawnBurst(
            enemy.x,
            enemy.y - 0.03f,
            colorToArgb(weapon.auraColor),
            if (isBurst) 18 else 8,
            speed = if (isBurst) 240f else 155f,
            gravity = 190f,
        )

        var heavyTriggered = isCrit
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
                heavyTriggered = true
                enemy.hp = (enemy.hp - res.reactionDamage).coerceAtLeast(0)
                enemy.staggerTimer = 0.65f
                if (reaction == StatusReaction.BLAST_BLOOM) {
                    enemy.knockbackVx = heroFacing * if (enemy.type.isBoss) 110f else 330f
                }
                // Full-screen elemental reaction flash + huge popup + distinct SFX + Codex discovery!
                reactionFlashTimer = 0.34f
                reactionFlashColorArgb = colorToArgb(reaction.color)
                reactionBannerText = "${reaction.displayName.uppercase()} ${res.reactionDamage}"
                spawnPopup(
                    enemy.x,
                    enemy.y - 0.19f,
                    "${reaction.displayName} ${res.reactionDamage}",
                    colorToArgb(reaction.color),
                    big = true,
                )
                spawnBurst(enemy.x, enemy.y - 0.04f, colorToArgb(reaction.color), 22, speed = 290f, gravity = 100f)
                spawnCrater(enemy.x, enemy.y, 110f, colorToArgb(reaction.color))
                shakeIntensity = max(shakeIntensity, 16f)
                hitStopTimer = max(hitStopTimer, 0.075f)
                pendingEvents.add(WildsEvent.Sfx(reaction.sfxName))
                pendingEvents.add(WildsEvent.ReactionTriggered(reaction))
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
        return heavyTriggered
    }

    private fun handleEnemyDefeated(enemy: EnemyEntity) {
        enemy.dead = true
        enemy.deathFade = 1f
        defeatedEnemyUids.add(enemy.uid)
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

        shakeIntensity = (shakeIntensity - dt * 32f).coerceAtLeast(0f)
        if (reactionFlashTimer > 0f) {
            reactionFlashTimer = (reactionFlashTimer - dt).coerceAtLeast(0f)
        }
        if (hitStopTimer > 0f) {
            hitStopTimer -= dt
            return
        }

        updateParticles(dt)
        updatePopups(dt)
        updateCraters(dt)

        if (defeated) return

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

        // Stream shards seamlessly and fade biomes as player crosses 3000f / 6000f
        updateShardAndBiomeTransitions(dt)

        val targetCam = (heroX - viewportWidth * 0.36f)
            .coerceIn(0f, (WORLD_WIDTH - viewportWidth).coerceAtLeast(0f))
        val lerpAlpha = (1f - exp(-7.2f * dt)).coerceIn(0f, 1f)
        cameraX += (targetCam - cameraX) * lerpAlpha

        for (node in oreNodes) {
            if (node.hitFlash > 0f) node.hitFlash = (node.hitFlash - dt).coerceAtLeast(0f)
            if (node.isDepleted) {
                node.respawnTimer -= dt
                if (node.respawnTimer <= 0f) node.remainingHits = node.maxHits
            }
        }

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
            if (e.staggerTimer > 0f) {
                e.staggerTimer = (e.staggerTimer - dt).coerceAtLeast(0f)
            }

            if (abs(e.knockbackVx) > 2f) {
                e.x = (e.x + e.knockbackVx * dt).coerceIn(80f, WORLD_WIDTH - 80f)
                e.knockbackVx *= exp(-8f * dt)
            }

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
            if (e.dead || e.staggerTimer > 0f) continue

            val speedMult = e.status.speedMultiplier()
            val dx = heroX - e.x
            // Mobile performance rule: skip expensive AI thinking for distant enemies
            if (abs(dx) > AI_ACTIVE_RANGE) continue
            val dy = (heroYNorm - e.y) * 320f
            val dist = hypot(dx, dy)

            val aggroRange = if (e.type == EnemyType.CRIMSON_DRAGON) 680f else 390f
            if (dist < aggroRange) e.aggroActive = true

            if (e.windupTimer > 0f) {
                e.windupTimer -= dt * speedMult
                e.facing = if (dx >= 0f) 1f else -1f
                if (e.windupTimer <= 0f) executeEnemyAttack(e, dx, dy)
                continue
            }

            if (e.attackCooldown > 0f) e.attackCooldown -= dt * speedMult

            if (!e.aggroActive) {
                e.x += e.patrolDir * (e.type.speed * 0.48f) * speedMult * dt
                e.facing = e.patrolDir
                if (e.x >= e.patrolMaxX) e.patrolDir = -1f
                if (e.x <= e.patrolMinX) e.patrolDir = 1f
            } else if (e.type == EnemyType.CRIMSON_DRAGON) {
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
                        0 -> { e.windupKind = 1; e.windupDuration = 0.72f; e.windupTimer = e.windupDuration }
                        1 -> { e.windupKind = 2; e.windupDuration = 0.65f; e.windupTimer = e.windupDuration }
                        else -> { e.windupKind = 0; e.windupDuration = 0.78f; e.windupTimer = e.windupDuration }
                    }
                    e.attackCooldown = 2.5f
                }
            } else {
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
                val baseAngle = atan2(dy, dx)
                for (offset in listOf(-0.26f, 0f, 0.26f)) {
                    val a = baseAngle + offset
                    spawnProjectile(e.x + e.facing * 52f, e.y - 0.04f, cos(a) * 390f, sin(a) * 0.62f, e.type.damage)
                }
                pendingEvents.add(WildsEvent.Sfx("fireball"))
                shakeIntensity = max(shakeIntensity, 6f)
            }
            2 -> {
                spawnHazard(heroX, heroYNorm, e.type.damage + 6)
                spawnHazard((heroX + 145f).coerceIn(100f, WORLD_WIDTH - 100f), (heroYNorm - 0.05f).coerceIn(LANE_MIN_Y, LANE_MAX_Y), e.type.damage)
                spawnHazard((heroX - 135f).coerceIn(100f, WORLD_WIDTH - 100f), (heroYNorm + 0.04f).coerceIn(LANE_MIN_Y, LANE_MAX_Y), e.type.damage)
                pendingEvents.add(WildsEvent.Sfx("fireball"))
            }
            else -> {
                val lungeStep = if (e.type.isBoss) 82f else 48f
                e.x = (e.x + e.facing * lungeStep).coerceIn(80f, WORLD_WIDTH - 80f)
                if (abs(heroX - e.x) <= e.type.radius + 70f && abs(heroYNorm - e.y) <= 0.12f) {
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
            if (abs(p.x - heroX) <= p.radius + 24f && abs(p.y - heroYNorm) * 320f <= p.radius + 32f) {
                damageHero(p.damage, if (p.vx >= 0f) 1f else -1f)
                spawnBurst(p.x, p.y, 0xFFFF5722.toInt(), 12, speed = 180f, gravity = 140f)
                p.active = false
                continue
            }
            if (p.life <= 0f || p.x < 0f || p.x > WORLD_WIDTH) p.active = false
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
                if (hypot(heroX - h.x, (heroYNorm - h.y) * 300f) <= h.radius + 14f) {
                    damageHero(h.damage, if (heroX >= h.x) 1f else -1f)
                }
            } else if (h.erupted && h.timer <= 0f) {
                h.active = false
            }
        }
    }

    private fun spawnCrater(x: Float, y: Float, radius: Float, colorArgb: Int) {
        val c = craters[craterCursor]
        craterCursor = (craterCursor + 1) % MAX_CRATERS
        c.active = true
        c.x = x
        c.y = y
        c.radius = radius
        c.maxTimer = 0.45f
        c.timer = c.maxTimer
        c.colorArgb = colorArgb
    }

    private fun spawnProjectile(x: Float, y: Float, vx: Float, vy: Float, damage: Int) {
        val slot = projectiles.firstOrNull { !it.active } ?: return
        slot.active = true
        slot.x = x; slot.y = y; slot.vx = vx; slot.vy = vy
        slot.radius = 20f; slot.damage = damage; slot.life = 2.8f
        slot.colorArgb = 0xFFFF5722.toInt()
    }

    private fun spawnHazard(x: Float, y: Float, damage: Int) {
        val slot = hazards.firstOrNull { !it.active } ?: return
        slot.active = true
        slot.x = x; slot.y = y; slot.radius = 74f
        slot.maxTimer = 1.1f; slot.timer = 1.1f
        slot.erupted = false; slot.damage = damage
    }

    fun spawnBurst(x: Float, y: Float, colorArgb: Int, count: Int, speed: Float, gravity: Float) {
        repeat(count) {
            val angle = Random.nextFloat() * (2f * PI.toFloat())
            val mag = speed * (0.45f + Random.nextFloat() * 0.65f)
            spawnSingleParticle(x, y, cos(angle) * mag, sin(angle) * mag - 45f, 4f + Random.nextFloat() * 6f, 0.28f + Random.nextFloat() * 0.34f, colorArgb, gravity)
        }
    }

    private fun spawnSingleParticle(x: Float, y: Float, vx: Float, vy: Float, size: Float, maxLife: Float, colorArgb: Int, gravity: Float) {
        val p = particles[particleCursor]
        particleCursor = (particleCursor + 1) % MAX_PARTICLES
        p.active = true; p.x = x; p.y = y; p.vx = vx; p.vy = vy
        p.size = size; p.life = maxLife; p.maxLife = maxLife
        p.colorArgb = colorArgb; p.gravity = gravity
    }

    private fun spawnPopup(x: Float, y: Float, text: String, colorArgb: Int, big: Boolean) {
        val pop = popups[popupCursor]
        popupCursor = (popupCursor + 1) % MAX_POPUPS
        pop.active = true; pop.x = x + (Random.nextFloat() - 0.5f) * 26f; pop.y = y
        pop.vy = if (big) -0.18f else -0.14f; pop.text = text
        pop.life = if (big) 0.95f else 0.72f; pop.maxLife = pop.life
        pop.colorArgb = colorArgb; pop.isBig = big
    }

    private fun updateParticles(dt: Float) {
        for (p in particles) {
            if (!p.active) continue
            p.life -= dt
            if (p.life <= 0f) { p.active = false; continue }
            p.x += p.vx * dt; p.vy += p.gravity * dt; p.y += (p.vy / 420f) * dt
        }
    }

    private fun updatePopups(dt: Float) {
        for (pop in popups) {
            if (!pop.active) continue
            pop.life -= dt
            if (pop.life <= 0f) { pop.active = false; continue }
            pop.y += pop.vy * dt
        }
    }

    private fun updateCraters(dt: Float) {
        for (c in craters) {
            if (!c.active) continue
            c.timer -= dt
            if (c.timer <= 0f) c.active = false
        }
    }

    private fun colorToArgb(color: Color): Int {
        val a = (color.alpha * 255f).toInt().coerceIn(0, 255)
        val r = (color.red * 255f).toInt().coerceIn(0, 255)
        val g = (color.green * 255f).toInt().coerceIn(0, 255)
        val b = (color.blue * 255f).toInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }
}
