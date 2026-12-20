package com.example.ui.render

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.game.engine.EnemyEntity
import com.example.game.engine.OreNodeEntity
import com.example.game.engine.WildsEngine
import com.example.game.model.*
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * High-performance 60fps 2.5D free-roam Wilds Frontier renderer.
 * Uses pre-allocated Paint & Path objects (no allocations inside Canvas onDraw).
 */
@Composable
fun WildsWorldCanvas(
    engine: WildsEngine,
    weapon: WeaponData,
    biome: BiomeType,
    frameTick: Long,
    modifier: Modifier = Modifier,
) {
    val scratchPath = remember { Path() }
    val popupPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isFakeBoldText = true
        }
    }
    val strokePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isFakeBoldText = true
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = 0xFF0B0E17.toInt()
        }
    }
    val badgePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = 0xFFFFFFFF.toInt()
        }
    }

    val bgRes = when (biome) {
        BiomeType.MOSSGROVE -> R.drawable.img_wilds_mossgrove
        BiomeType.CRYSTAL_CAVERNS -> R.drawable.img_wilds_caverns
        BiomeType.OBSIDIAN_CALDERA -> R.drawable.img_wilds_caldera
    }

    // Reading frameTick triggers smooth redraws cleanly
    val tick = frameTick
    val t = engine.elapsedTime
    val shakeX = if (engine.shakeIntensity > 0.2f) sin(t * 95f) * engine.shakeIntensity else 0f
    val shakeY = if (engine.shakeIntensity > 0.2f) cos(t * 115f) * engine.shakeIntensity * 0.65f else 0f
    val parallaxOffset = -(engine.cameraX * 0.20f)

    Box(modifier = modifier.fillMaxSize()) {
        // Parallax anime cel-shaded biome backdrop
        Image(
            painter = painterResource(id = bgRes),
            contentDescription = "${biome.displayName} landscape background",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.45f
                    scaleY = 1.06f
                    translationX = parallaxOffset.coerceIn(-280f, 280f) + shakeX * 0.35f
                    translationY = shakeY * 0.3f
                },
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            // Keep Canvas subscribed to frame updates
            if (tick < 0L) return@Canvas
            val w = size.width
            val h = size.height
            engine.viewportWidth = w
            val camX = engine.cameraX

            translate(left = shakeX, top = shakeY) {
                // Ground lane depth tint + parallax stone/grass markers for strong motion feel
                val laneTop = h * (WildsEngine.LANE_MIN_Y - 0.05f)
                drawRect(
                    color = biome.horizonColor.copy(alpha = 0.22f),
                    topLeft = Offset(0f, laneTop),
                    size = Size(w, h - laneTop),
                )
                val markerSpacing = 220f
                val firstMarker = (camX / markerSpacing).toInt() - 1
                for (i in firstMarker..(firstMarker + (w / markerSpacing).toInt() + 2)) {
                    val sx = i * markerSpacing - camX
                    drawOval(
                        color = InkBlack.copy(alpha = 0.16f),
                        topLeft = Offset(sx, h * 0.67f),
                        size = Size(48f, 10f),
                    )
                    drawOval(
                        color = biome.accentColor.copy(alpha = 0.18f),
                        topLeft = Offset(sx + 90f, h * 0.83f),
                        size = Size(30f, 7f),
                    )
                }

                // Draw telegraph ground meteor/flame hazards under characters
                for (hz in engine.hazards) {
                    if (!hz.active) continue
                    val sx = hz.x - camX
                    val sy = hz.y * h
                    if (sx < -hz.radius || sx > w + hz.radius) continue
                    if (!hz.erupted) {
                        val progress = 1f - (hz.timer / hz.maxTimer).coerceIn(0f, 1f)
                        drawOval(
                            color = ForgeRed.copy(alpha = 0.18f + progress * 0.24f),
                            topLeft = Offset(sx - hz.radius, sy - hz.radius * 0.36f),
                            size = Size(hz.radius * 2f, hz.radius * 0.72f),
                        )
                        drawOval(
                            color = EmberGold,
                            topLeft = Offset(sx - hz.radius * progress, sy - hz.radius * 0.36f * progress),
                            size = Size(hz.radius * 2f * progress, hz.radius * 0.72f * progress),
                            style = Stroke(width = 4f),
                        )
                    } else {
                        // Flame pillar eruption!
                        drawOval(
                            color = EmberGold.copy(alpha = 0.85f),
                            topLeft = Offset(sx - hz.radius, sy - hz.radius * 0.42f),
                            size = Size(hz.radius * 2f, hz.radius * 0.84f),
                        )
                        drawRoundRect(
                            color = MoltenOrange.copy(alpha = 0.82f),
                            topLeft = Offset(sx - hz.radius * 0.55f, sy - h * 0.38f),
                            size = Size(hz.radius * 1.1f, h * 0.40f),
                            cornerRadius = CornerRadius(30f),
                        )
                    }
                }

                // Ore nodes & depth-sorted world entities
                val nearestNode = engine.nearestMineableNode()
                for (node in engine.oreNodes) {
                    val sx = node.x - camX
                    if (sx < -120f || sx > w + 120f) continue
                    drawOreNode(
                        node = node,
                        sx = sx,
                        sy = node.y * h,
                        timeSec = t,
                        highlighted = nearestNode?.uid == node.uid,
                        scratchPath = scratchPath,
                    )
                }

                // Draw enemies sorted lightly by y behind or in front of hero
                for (enemy in engine.enemies) {
                    if (enemy.y <= engine.heroYNorm) {
                        val sx = enemy.x - camX
                        if (sx >= -180f && sx <= w + 180f) {
                            drawEnemy(enemy, sx, enemy.y * h, t, scratchPath, badgePaint)
                        }
                    }
                }

                // Hero with distinct Idle/Walk/3-Hit Attack/Mine/Dash animations + live weapon aura
                drawHero(
                    engine = engine,
                    weapon = weapon,
                    sx = engine.heroX - camX,
                    sy = engine.heroYNorm * h,
                    timeSec = t,
                    scratchPath = scratchPath,
                )

                // Enemies in front lane of hero
                for (enemy in engine.enemies) {
                    if (enemy.y > engine.heroYNorm) {
                        val sx = enemy.x - camX
                        if (sx >= -180f && sx <= w + 180f) {
                            drawEnemy(enemy, sx, enemy.y * h, t, scratchPath, badgePaint)
                        }
                    }
                }

                // Crimson Dragon Ranged Fireballs
                for (proj in engine.projectiles) {
                    if (!proj.active) continue
                    val sx = proj.x - camX
                    val sy = proj.y * h
                    if (sx < -80f || sx > w + 80f) continue
                    drawCircle(
                        color = MoltenOrange.copy(alpha = 0.42f),
                        radius = proj.radius * 1.55f,
                        center = Offset(sx, sy),
                    )
                    drawCircle(
                        color = Color(proj.colorArgb),
                        radius = proj.radius,
                        center = Offset(sx, sy),
                    )
                    drawCircle(
                        color = EmberGold,
                        radius = proj.radius * 0.52f,
                        center = Offset(sx, sy),
                    )
                    drawCircle(
                        color = InkBlack,
                        radius = proj.radius,
                        center = Offset(sx, sy),
                        style = Stroke(3.5f),
                    )
                }

                // Pooled particles
                for (p in engine.particles) {
                    if (!p.active) continue
                    val sx = p.x - camX
                    if (sx < -40f || sx > w + 40f) continue
                    val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
                    drawCircle(
                        color = Color(p.colorArgb).copy(alpha = alpha),
                        radius = p.size * (0.35f + alpha * 0.65f),
                        center = Offset(sx, p.y * h),
                    )
                }

                // Floating damage / loot / status reaction popups
                for (pop in engine.popups) {
                    if (!pop.active) continue
                    val sx = pop.x - camX
                    val sy = pop.y * h
                    val alpha = ((pop.life / pop.maxLife).coerceIn(0f, 1f) * 255).toInt()
                    val textSize = if (pop.isBig) 34f else 24f
                    strokePaint.textSize = textSize
                    strokePaint.alpha = alpha
                    popupPaint.textSize = textSize
                    popupPaint.color = pop.colorArgb
                    popupPaint.alpha = alpha
                    drawContext.canvas.nativeCanvas.drawText(pop.text, sx, sy, strokePaint)
                    drawContext.canvas.nativeCanvas.drawText(pop.text, sx, sy, popupPaint)
                }
            }
        }
    }
}

private fun DrawScope.drawOreNode(
    node: OreNodeEntity,
    sx: Float,
    sy: Float,
    timeSec: Float,
    highlighted: Boolean,
    scratchPath: Path,
) {
    // Shadow
    drawOval(
        color = InkBlack.copy(alpha = 0.36f),
        topLeft = Offset(sx - 44f, sy + 12f),
        size = Size(88f, 20f),
    )

    if (node.isDepleted) {
        drawOval(
            color = Color(0xFF394256).copy(alpha = 0.55f),
            topLeft = Offset(sx - 28f, sy - 4f),
            size = Size(56f, 24f),
        )
        return
    }

    val pulse = 0.85f + 0.15f * sin(timeSec * 4.5f + node.uid)
    // Highlight ring when hero is in mining range!
    if (highlighted) {
        drawOval(
            color = EmberGold.copy(alpha = 0.72f * pulse),
            topLeft = Offset(sx - 56f, sy + 2f),
            size = Size(112f, 32f),
            style = Stroke(width = 5f),
        )
    }

    // Glowing mineral halo
    drawCircle(
        color = node.oreTier.tint.copy(alpha = (0.24f + (if (highlighted) 0.22f else 0f)) * pulse),
        radius = 56f * pulse,
        center = Offset(sx, sy - 18f),
    )

    val mainColor = if (node.hitFlash > 0f) Color.White else node.oreTier.tint
    // Faceted crystal cluster
    scratchPath.reset()
    scratchPath.moveTo(sx - 30f, sy + 14f)
    scratchPath.lineTo(sx - 24f, sy - 26f)
    scratchPath.lineTo(sx - 8f, sy - 48f)
    scratchPath.lineTo(sx + 6f, sy - 20f)
    scratchPath.lineTo(sx + 18f, sy - 40f)
    scratchPath.lineTo(sx + 34f, sy - 12f)
    scratchPath.lineTo(sx + 28f, sy + 16f)
    scratchPath.close()
    drawPath(scratchPath, color = mainColor)
    drawLine(
        color = node.oreTier.edgeTint,
        start = Offset(sx - 8f, sy - 44f),
        end = Offset(sx - 12f, sy + 8f),
        strokeWidth = 4f,
        cap = StrokeCap.Round,
    )
    drawPath(scratchPath, color = InkBlack, style = Stroke(4.5f))

    // Crack lines as node gets mined!
    val hitsTaken = node.maxHits - node.remainingHits
    if (hitsTaken >= 1) {
        drawLine(InkBlack, Offset(sx - 10f, sy - 24f), Offset(sx + 6f, sy - 6f), strokeWidth = 3.5f)
    }
    if (hitsTaken >= 2) {
        drawLine(InkBlack, Offset(sx + 12f, sy - 28f), Offset(sx - 4f, sy + 8f), strokeWidth = 3.5f)
    }
}

private fun DrawScope.drawHero(
    engine: WildsEngine,
    weapon: WeaponData,
    sx: Float,
    sy: Float,
    timeSec: Float,
    scratchPath: Path,
) {
    val walkBob = if (engine.heroAnim == HeroAnimState.WALK) sin(engine.heroAnimTime * 15f) * 6f else sin(timeSec * 3.2f) * 2.5f
    val lean = when (engine.heroAnim) {
        HeroAnimState.DASH -> 18f
        HeroAnimState.ATTACK_1, HeroAnimState.ATTACK_2, HeroAnimState.ATTACK_3 -> 10f
        HeroAnimState.MINE -> 12f
        HeroAnimState.WALK -> 5f
        HeroAnimState.IDLE -> 0f
    }
    val flash = engine.heroHitFlash > 0f
    val isDashing = engine.heroAnim == HeroAnimState.DASH

    // Shadow
    drawOval(
        color = InkBlack.copy(alpha = 0.42f),
        topLeft = Offset(sx - 34f, sy + 14f),
        size = Size(68f, 18f),
    )

    // Dash afterimages
    if (isDashing) {
        drawCircle(
            color = AdventureCerulean.copy(alpha = 0.28f),
            radius = 30f,
            center = Offset(sx - engine.heroFacing * 36f, sy - 28f),
        )
        drawCircle(
            color = AdventureCerulean.copy(alpha = 0.16f),
            radius = 24f,
            center = Offset(sx - engine.heroFacing * 68f, sy - 28f),
        )
    }

    scale(scaleX = engine.heroFacing, scaleY = 1f, pivot = Offset(sx, sy)) {
        rotate(degrees = lean, pivot = Offset(sx, sy)) {
            // Flowing scarf / cape
            val capeWave = sin(timeSec * 10f) * (if (isDashing || engine.heroAnim == HeroAnimState.WALK) 14f else 5f)
            scratchPath.reset()
            scratchPath.moveTo(sx - 12f, sy - 46f + walkBob)
            scratchPath.lineTo(sx - 44f, sy - 28f + capeWave + walkBob)
            scratchPath.lineTo(sx - 36f, sy - 8f + capeWave + walkBob)
            scratchPath.lineTo(sx - 10f, sy - 20f + walkBob)
            scratchPath.close()
            drawPath(scratchPath, color = if (flash) Color.White else MoltenOrange)
            drawPath(scratchPath, color = InkBlack, style = Stroke(3.5f))

            // Boots / stride animation
            val stride = if (engine.heroAnim == HeroAnimState.WALK) sin(engine.heroAnimTime * 15f) * 14f else 0f
            drawRoundRect(
                color = Color(0xFF2F384E),
                topLeft = Offset(sx - 14f - stride, sy - 10f),
                size = Size(14f, 24f),
                cornerRadius = CornerRadius(6f),
            )
            drawRoundRect(
                color = Color(0xFF2F384E),
                topLeft = Offset(sx + 2f + stride, sy - 10f),
                size = Size(14f, 24f),
                cornerRadius = CornerRadius(6f),
            )

            // Tunic / torso
            drawRoundRect(
                color = if (flash) Color.White else Color(0xFF314C7A),
                topLeft = Offset(sx - 20f, sy - 48f + walkBob),
                size = Size(40f, 44f),
                cornerRadius = CornerRadius(12f),
            )
            drawRoundRect(
                color = InkBlack,
                topLeft = Offset(sx - 20f, sy - 48f + walkBob),
                size = Size(40f, 44f),
                cornerRadius = CornerRadius(12f),
                style = Stroke(4.2f),
            )

            // Anime head + hair spikes + bright eye
            drawCircle(
                color = if (flash) Color.White else Color(0xFFFFE0BD),
                radius = 19f,
                center = Offset(sx + 2f, sy - 66f + walkBob),
            )
            drawCircle(
                color = InkBlack,
                radius = 19f,
                center = Offset(sx + 2f, sy - 66f + walkBob),
                style = Stroke(4f),
            )
            // Hair silhouette
            scratchPath.reset()
            scratchPath.moveTo(sx - 18f, sy - 68f + walkBob)
            scratchPath.lineTo(sx - 24f, sy - 86f + walkBob)
            scratchPath.lineTo(sx - 4f, sy - 82f + walkBob)
            scratchPath.lineTo(sx + 6f, sy - 96f + walkBob)
            scratchPath.lineTo(sx + 16f, sy - 82f + walkBob)
            scratchPath.lineTo(sx + 24f, sy - 76f + walkBob)
            scratchPath.lineTo(sx + 18f, sy - 62f + walkBob)
            scratchPath.lineTo(sx - 16f, sy - 62f + walkBob)
            scratchPath.close()
            drawPath(scratchPath, color = Color(0xFF1F273B))
            drawPath(scratchPath, color = InkBlack, style = Stroke(3.2f))
            // Determined amber eye
            drawCircle(EmberGold, radius = 3.8f, center = Offset(sx + 10f, sy - 65f + walkBob))

            // Weapon rotation per animation state (Idle / Walk / 3-Hit Combo / Mine / Dash)
            val weaponRot = when (engine.heroAnim) {
                HeroAnimState.IDLE -> -22f + sin(timeSec * 3.5f) * 6f
                HeroAnimState.WALK -> -30f + sin(engine.heroAnimTime * 15f) * 14f
                HeroAnimState.ATTACK_1 -> -70f + (1f - engine.attackTimer / 0.24f).coerceIn(0f, 1f) * 135f
                HeroAnimState.ATTACK_2 -> 68f - (1f - engine.attackTimer / 0.24f).coerceIn(0f, 1f) * 135f
                HeroAnimState.ATTACK_3 -> -92f + (1f - engine.attackTimer / 0.28f).coerceIn(0f, 1f) * 175f
                HeroAnimState.MINE -> -85f + (1f - engine.mineTimer / 0.28f).coerceIn(0f, 1f) * 128f
                HeroAnimState.DASH -> 18f
            }
            drawStyledWeapon(
                weapon = weapon,
                origin = Offset(sx + 12f, sy - 30f + walkBob),
                scale = 1.05f,
                rotationDeg = weaponRot,
                timeSec = timeSec,
                scratchPath = scratchPath,
                drawAura = true,
            )

            // Sweeping glowing slash arc on attacks!
            if (engine.slashArcTimer > 0f) {
                val arcAlpha = (engine.slashArcTimer / 0.20f).coerceIn(0f, 1f)
                val arcRadius = weapon.blueprint.rangePx * 0.72f
                drawArc(
                    color = Color(engine.slashColorArgb).copy(alpha = arcAlpha * 0.85f),
                    startAngle = -68f,
                    sweepAngle = 136f,
                    useCenter = false,
                    topLeft = Offset(sx + 8f - arcRadius * 0.35f, sy - 32f - arcRadius * 0.7f),
                    size = Size(arcRadius * 1.45f, arcRadius * 1.4f),
                    style = Stroke(width = 18f * arcAlpha, cap = StrokeCap.Round),
                )
                drawArc(
                    color = Color.White.copy(alpha = arcAlpha),
                    startAngle = -54f,
                    sweepAngle = 108f,
                    useCenter = false,
                    topLeft = Offset(sx + 12f - arcRadius * 0.35f, sy - 32f - arcRadius * 0.64f),
                    size = Size(arcRadius * 1.38f, arcRadius * 1.28f),
                    style = Stroke(width = 6f * arcAlpha, cap = StrokeCap.Round),
                )
            }
        }
    }
}

private fun DrawScope.drawEnemy(
    e: EnemyEntity,
    sx: Float,
    sy: Float,
    timeSec: Float,
    scratchPath: Path,
    badgePaint: Paint,
) {
    val alpha = if (e.dead) e.deathFade.coerceIn(0f, 1f) else 1f
    val flash = e.hitFlashTimer > 0f
    val bob = sin(e.animTime * if (e.type == EnemyType.CRIMSON_DRAGON) 4.2f else 5.5f) * (if (e.type == EnemyType.CRIMSON_DRAGON) 14f else 4.5f)

    // Shadow
    drawOval(
        color = InkBlack.copy(alpha = 0.36f * alpha),
        topLeft = Offset(sx - e.type.radius, sy + 12f),
        size = Size(e.type.radius * 2f, 20f),
    )

    // Enemy attack telegraph warning ring!
    if (e.windupTimer > 0f && !e.dead) {
        val ratio = (1f - e.windupTimer / e.windupDuration.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
        val ringColor = if (e.windupKind >= 1) MoltenOrange else ForgeRed
        drawCircle(
            color = ringColor.copy(alpha = 0.35f + ratio * 0.45f),
            radius = e.type.radius + 18f + (1f - ratio) * 28f,
            center = Offset(sx, sy - 36f + bob),
            style = Stroke(width = 5f),
        )
    }

    scale(scaleX = e.facing, scaleY = 1f, pivot = Offset(sx, sy)) {
        when (e.type) {
            EnemyType.ASH_ZOMBIE, EnemyType.CAVE_ZOMBIE -> {
                val skin = if (flash) Color.White else if (e.type == EnemyType.CAVE_ZOMBIE) Color(0xFF7DD3FC) else Color(0xFF7CB342)
                val tunic = if (flash) Color.White else if (e.type == EnemyType.CAVE_ZOMBIE) Color(0xFF284B6E) else Color(0xFF5D4037)
                // Body
                drawRoundRect(tunic.copy(alpha = alpha), Offset(sx - 22f, sy - 50f + bob), Size(44f, 52f), CornerRadius(12f))
                drawRoundRect(InkBlack.copy(alpha = alpha), Offset(sx - 22f, sy - 50f + bob), Size(44f, 52f), CornerRadius(12f), style = Stroke(4f))
                // Outstretched Zombie arm
                drawRoundRect(skin.copy(alpha = alpha), Offset(sx + 10f, sy - 42f + bob), Size(32f, 12f), CornerRadius(5f))
                drawRoundRect(InkBlack.copy(alpha = alpha), Offset(sx + 10f, sy - 42f + bob), Size(32f, 12f), CornerRadius(5f), style = Stroke(3f))
                // Head
                drawCircle(skin.copy(alpha = alpha), 20f, Offset(sx + 2f, sy - 66f + bob))
                drawCircle(InkBlack.copy(alpha = alpha), 20f, Offset(sx + 2f, sy - 66f + bob), style = Stroke(4f))
                // Glowing zombie eye
                drawCircle(Color(0xFFFFEA00).copy(alpha = alpha), 4.5f, Offset(sx + 11f, sy - 68f + bob))
            }

            EnemyType.FOREST_SLIME -> {
                val body = if (flash) Color.White else EmeraldVitality
                scratchPath.reset()
                scratchPath.moveTo(sx - 30f, sy + 10f)
                scratchPath.quadraticTo(sx - 32f, sy - 38f + bob, sx, sy - 42f + bob)
                scratchPath.quadraticTo(sx + 32f, sy - 38f + bob, sx + 30f, sy + 10f)
                scratchPath.close()
                drawPath(scratchPath, body.copy(alpha = alpha))
                drawPath(scratchPath, InkBlack.copy(alpha = alpha), style = Stroke(4f))
                drawCircle(Color.White.copy(alpha = 0.45f * alpha), 7f, Offset(sx - 10f, sy - 24f + bob))
                drawCircle(InkBlack.copy(alpha = alpha), 3.8f, Offset(sx + 10f, sy - 14f + bob))
            }

            EnemyType.MOSS_KNIGHT, EnemyType.ICE_GOLEM -> {
                val main = if (flash) Color.White else if (e.type == EnemyType.ICE_GOLEM) Color(0xFF4FC3F7) else Color(0xFF558B2F)
                val core = if (e.type == EnemyType.ICE_GOLEM) Color(0xFFE0F7FA) else EmberGold
                drawRoundRect(main.copy(alpha = alpha), Offset(sx - 38f, sy - 86f + bob), Size(76f, 88f), CornerRadius(18f))
                drawRoundRect(InkBlack.copy(alpha = alpha), Offset(sx - 38f, sy - 86f + bob), Size(76f, 88f), CornerRadius(18f), style = Stroke(5f))
                drawRoundRect(core.copy(alpha = alpha), Offset(sx - 14f, sy - 62f + bob), Size(28f, 22f), CornerRadius(6f))
            }

            EnemyType.SHOCK_BEETLE, EnemyType.MAGMA_HOUND -> {
                val body = if (flash) Color.White else if (e.type == EnemyType.MAGMA_HOUND) Color(0xFFD84315) else Color(0xFFFBC02D)
                drawOval(body.copy(alpha = alpha), Offset(sx - 34f, sy - 42f + bob), Size(68f, 44f))
                drawOval(InkBlack.copy(alpha = alpha), Offset(sx - 34f, sy - 42f + bob), Size(68f, 44f), style = Stroke(4f))
                drawCircle(Color(0xFFFFFFFF).copy(alpha = alpha), 4.5f, Offset(sx + 20f, sy - 26f + bob))
                // Horn / spikes
                scratchPath.reset()
                scratchPath.moveTo(sx + 24f, sy - 30f + bob)
                scratchPath.lineTo(sx + 46f, sy - 44f + bob)
                scratchPath.lineTo(sx + 32f, sy - 18f + bob)
                scratchPath.close()
                drawPath(scratchPath, Color(0xFFFFD166).copy(alpha = alpha))
            }

            EnemyType.CRIMSON_DRAGON -> {
                val wingFlap = sin(e.animTime * 5.2f) * 34f
                val bodyColor = if (flash) Color.White else Color(0xFFC62828)
                val bellyColor = if (flash) Color.White else Color(0xFFFFB703)

                // Back wing
                scratchPath.reset()
                scratchPath.moveTo(sx - 14f, sy - 92f + bob)
                scratchPath.lineTo(sx - 86f, sy - 168f + bob + wingFlap)
                scratchPath.lineTo(sx - 110f, sy - 100f + bob + wingFlap * 0.5f)
                scratchPath.lineTo(sx - 32f, sy - 64f + bob)
                scratchPath.close()
                drawPath(scratchPath, bodyColor.copy(alpha = alpha))
                drawPath(scratchPath, InkBlack.copy(alpha = alpha), style = Stroke(5f))

                // Dragon torso
                drawOval(bodyColor.copy(alpha = alpha), Offset(sx - 58f, sy - 112f + bob), Size(116f, 78f))
                drawOval(bellyColor.copy(alpha = 0.85f * alpha), Offset(sx - 32f, sy - 74f + bob), Size(70f, 34f))
                drawOval(InkBlack.copy(alpha = alpha), Offset(sx - 58f, sy - 112f + bob), Size(116f, 78f), style = Stroke(5f))

                // Sweeping spiked tail
                scratchPath.reset()
                scratchPath.moveTo(sx - 50f, sy - 64f + bob)
                scratchPath.lineTo(sx - 122f, sy - 42f + bob)
                scratchPath.lineTo(sx - 108f, sy - 28f + bob)
                scratchPath.lineTo(sx - 44f, sy - 46f + bob)
                scratchPath.close()
                drawPath(scratchPath, bodyColor.copy(alpha = alpha))
                drawPath(scratchPath, InkBlack.copy(alpha = alpha), style = Stroke(4f))

                // Neck & Fierce Dragon Head
                drawRoundRect(bodyColor.copy(alpha = alpha), Offset(sx + 28f, sy - 134f + bob), Size(64f, 44f), CornerRadius(14f))
                drawRoundRect(InkBlack.copy(alpha = alpha), Offset(sx + 28f, sy - 134f + bob), Size(64f, 44f), CornerRadius(14f), style = Stroke(5f))
                // Golden horns
                scratchPath.reset()
                scratchPath.moveTo(sx + 38f, sy - 132f + bob)
                scratchPath.lineTo(sx + 18f, sy - 166f + bob)
                scratchPath.lineTo(sx + 54f, sy - 134f + bob)
                scratchPath.close()
                drawPath(scratchPath, EmberGold.copy(alpha = alpha))
                drawPath(scratchPath, InkBlack.copy(alpha = alpha), style = Stroke(3.5f))
                // Glowing dragon eye
                drawCircle(EmberGold.copy(alpha = alpha), 6.5f, Offset(sx + 68f, sy - 118f + bob))
                // Charging fire mouth glow during ranged attacks!
                if (e.windupTimer > 0f && e.windupKind >= 1) {
                    drawCircle(
                        color = MoltenOrange.copy(alpha = 0.85f),
                        radius = 24f + sin(timeSec * 25f) * 6f,
                        center = Offset(sx + 92f, sy - 106f + bob),
                    )
                    drawCircle(Color.White, 10f, Offset(sx + 92f, sy - 106f + bob))
                }
            }
        }
    }

    if (e.dead) return

    // Active status effect aura rings around enemy!
    val statuses = e.status.activeElements()
    if (statuses.isNotEmpty()) {
        for ((idx, el) in statuses.withIndex()) {
            val angle = timeSec * 4.5f + idx * 2.1f
            drawCircle(
                color = el.color.copy(alpha = 0.72f),
                radius = 9f,
                center = Offset(sx + cos(angle) * (e.type.radius + 8f), sy - 38f + sin(angle) * 20f),
            )
        }
    }

    // World-space HP Bar & status tags (non-bosses have crisp compact bar right overhead)
    val barY = if (e.type == EnemyType.CRIMSON_DRAGON) sy - 178f + bob else sy - (e.type.radius * 2.1f + 26f)
    if (!e.type.isBoss) {
        val barW = 72f
        val ratio = (e.hp.toFloat() / e.type.maxHp.toFloat()).coerceIn(0f, 1f)
        drawRoundRect(InkBlack, Offset(sx - barW / 2 - 2f, barY - 2f), Size(barW + 4f, 12f), CornerRadius(6f))
        drawRoundRect(Color(0xFF31394F), Offset(sx - barW / 2, barY), Size(barW, 8f), CornerRadius(4f))
        drawRoundRect(ForgeRed, Offset(sx - barW / 2, barY), Size(barW * ratio, 8f), CornerRadius(4f))
    }

    // Active status element short codes above HP bar
    if (statuses.isNotEmpty()) {
        val tagText = statuses.joinToString(" ") { it.shortName }
        drawContext.canvas.nativeCanvas.drawText(tagText, sx, barY - 8f, badgePaint)
    } else if (e.aggroActive && !e.type.isBoss) {
        drawContext.canvas.nativeCanvas.drawText("!", sx, barY - 8f, badgePaint)
    }
}
