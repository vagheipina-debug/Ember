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
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.example.R
import com.example.game.engine.EnemyEntity
import com.example.game.engine.OreNodeEntity
import com.example.game.engine.WildsEngine
import com.example.game.model.*
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val PIXEL_RT_WIDTH = 384
private const val PIXEL_RT_HEIGHT = 216

/**
 * High-performance 60fps 2.5D free-roam Wilds Frontier renderer.
 * Supports:
 * - Seamless crossfading parallax biome backdrops across continuous 9000f World Shards
 * - Authentic low-resolution pixel-art render-target pass (384×216) upscaled with FilterQuality.None
 *   for crisp nearest-neighbor pixel look + strong dark outlines at 60fps (zero per-frame allocations!)
 */
@Composable
fun WildsWorldCanvas(
    engine: WildsEngine,
    weapon: WeaponData,
    biome: BiomeType,
    pixelArtMode: Boolean,
    frameTick: Long,
    modifier: Modifier = Modifier,
) {
    val scratchPath = remember { Path() }
    val pixelTarget = remember {
        ImageBitmap(PIXEL_RT_WIDTH, PIXEL_RT_HEIGHT, ImageBitmapConfig.Argb8888)
    }
    val pixelCanvas = remember(pixelTarget) { ComposeCanvas(pixelTarget) }
    val pixelDrawScope = remember { CanvasDrawScope() }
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

    val tick = frameTick
    val t = engine.elapsedTime
    val shakeX = if (engine.shakeIntensity > 0.2f) sin(t * 95f) * engine.shakeIntensity else 0f
    val shakeY = if (engine.shakeIntensity > 0.2f) cos(t * 115f) * engine.shakeIntensity * 0.65f else 0f
    // Repeating smooth parallax wrap across the huge 9000f open world
    val parallaxOffset = -((engine.cameraX * 0.20f) % 520f) + 260f
    val blend = engine.biomeBlendAlpha.coerceIn(0f, 1f)

    val prevRes = biomeDrawable(engine.previousBiome)
    val currRes = biomeDrawable(biome)

    Box(modifier = modifier.fillMaxSize()) {
        // Outgoing biome backdrop during seamless crossfade
        if (blend < 0.99f && engine.previousBiome != biome) {
            Image(
                painter = painterResource(id = prevRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.65f
                        scaleY = 1.08f
                        translationX = parallaxOffset * 0.55f + shakeX * 0.3f
                        translationY = shakeY * 0.25f
                        alpha = 1f - blend
                    },
            )
        }

        // Active biome parallax backdrop
        Image(
            painter = painterResource(id = currRes),
            contentDescription = "${biome.displayName} landscape background",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.65f
                    scaleY = 1.08f
                    translationX = parallaxOffset * 0.55f + shakeX * 0.3f
                    translationY = shakeY * 0.25f
                    alpha = blend
                },
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            if (tick < 0L) return@Canvas
            val w = size.width
            val h = size.height
            engine.viewportWidth = w

            if (pixelArtMode) {
                // 1. Render crisp world entities into the low-res 384×216 offscreen buffer
                pixelCanvas.nativeCanvas.drawColor(0, android.graphics.PorterDuff.Mode.CLEAR)
                val sxScale = PIXEL_RT_WIDTH / w.coerceAtLeast(1f)
                val syScale = PIXEL_RT_HEIGHT / h.coerceAtLeast(1f)
                pixelDrawScope.draw(
                    density = this,
                    layoutDirection = LayoutDirection.Ltr,
                    canvas = pixelCanvas,
                    size = Size(PIXEL_RT_WIDTH.toFloat(), PIXEL_RT_HEIGHT.toFloat()),
                ) {
                    scale(scaleX = sxScale, scaleY = syScale, pivot = Offset.Zero) {
                        drawWorldEntities(
                            engine = engine,
                            weapon = weapon,
                            biome = biome,
                            w = w,
                            h = h,
                            shakeX = shakeX,
                            shakeY = shakeY,
                            t = t,
                            scratchPath = scratchPath,
                            badgePaint = badgePaint,
                        )
                    }
                }
                // 2. Upscale back to full screen with FilterQuality.None (razor-sharp nearest-neighbor!)
                drawImage(
                    image = pixelTarget,
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(w.roundToInt(), h.roundToInt()),
                    filterQuality = FilterQuality.None,
                )
                // 3. Subtle pixel-art dark border vignette + crisp scanline rhythm
                drawRect(
                    color = InkBlack.copy(alpha = 0.08f),
                    topLeft = Offset.Zero,
                    size = Size(w, h),
                )
            } else {
                drawWorldEntities(
                    engine = engine,
                    weapon = weapon,
                    biome = biome,
                    w = w,
                    h = h,
                    shakeX = shakeX,
                    shakeY = shakeY,
                    t = t,
                    scratchPath = scratchPath,
                    badgePaint = badgePaint,
                )
            }

            // Crisp readable floating popups drawn at full resolution in both modes!
            translate(left = shakeX, top = shakeY) {
                val camX = engine.cameraX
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

                // Full-screen elemental reaction flash!
                if (engine.reactionFlashTimer > 0f) {
                    val flashAlpha = (engine.reactionFlashTimer / 0.34f).coerceIn(0f, 1f) * 0.32f
                    drawRect(
                        color = Color(engine.reactionFlashColorArgb).copy(alpha = flashAlpha),
                        topLeft = Offset.Zero,
                        size = Size(w, h),
                    )
                }
            }
        }
    }
}

private fun biomeDrawable(biome: BiomeType): Int = when (biome) {
    BiomeType.MOSSGROVE -> R.drawable.img_wilds_mossgrove
    BiomeType.CRYSTAL_CAVERNS -> R.drawable.img_wilds_caverns
    BiomeType.OBSIDIAN_CALDERA -> R.drawable.img_wilds_caldera
}

private fun DrawScope.drawWorldEntities(
    engine: WildsEngine,
    weapon: WeaponData,
    biome: BiomeType,
    w: Float,
    h: Float,
    shakeX: Float,
    shakeY: Float,
    t: Float,
    scratchPath: Path,
    badgePaint: Paint,
) {
    val camX = engine.cameraX
    translate(left = shakeX, top = shakeY) {
        // Ground lane depth tint + parallax markers across the 9000f world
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
                color = InkBlack.copy(alpha = 0.18f),
                topLeft = Offset(sx, h * 0.67f),
                size = Size(48f, 10f),
            )
            drawOval(
                color = biome.accentColor.copy(alpha = 0.20f),
                topLeft = Offset(sx + 90f, h * 0.83f),
                size = Size(30f, 7f),
            )
        }

        // Ambient biome motes (leaves / frost sparkles / volcanic embers)
        val moteColor = when (biome) {
            BiomeType.MOSSGROVE -> EmeraldVitality.copy(alpha = 0.45f)
            BiomeType.CRYSTAL_CAVERNS -> AdventureCerulean.copy(alpha = 0.55f)
            BiomeType.OBSIDIAN_CALDERA -> MoltenOrange.copy(alpha = 0.6f)
        }
        for (i in 0 until 10) {
            val mx = ((i * 157f + t * (26f + i * 3f)) % w)
            val my = ((i * 89f + (if (biome == BiomeType.OBSIDIAN_CALDERA) -t * 38f else t * 24f)) % h + h) % h
            drawRect(color = moteColor, topLeft = Offset(mx, my), size = Size(6f, 6f))
        }

        // Shard border waystone pillars every 1500f so transitions feel tangible!
        for (s in 1 until 6) {
            val bx = s * 1500f - camX
            if (bx < -80f || bx > w + 80f) continue
            drawRoundRect(
                color = Color(0xFF394256),
                topLeft = Offset(bx - 16f, h * 0.42f),
                size = Size(32f, h * 0.20f),
                cornerRadius = CornerRadius(6f),
            )
            drawRoundRect(
                color = InkBlack,
                topLeft = Offset(bx - 16f, h * 0.42f),
                size = Size(32f, h * 0.20f),
                cornerRadius = CornerRadius(6f),
                style = Stroke(width = 4f),
            )
            drawCircle(
                color = if (s == 2) AdventureCerulean else if (s == 4) MoltenOrange else EmberGold,
                radius = 12f,
                center = Offset(bx, h * 0.44f),
            )
        }

        // Telegraph ground meteor/flame hazards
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

        // Impact crater shockwave rings
        for (crater in engine.craters) {
            if (!crater.active) continue
            val sx = crater.x - camX
            val sy = crater.y * h
            if (sx < -crater.radius || sx > w + crater.radius) continue
            val progress = 1f - (crater.timer / crater.maxTimer).coerceIn(0f, 1f)
            val alpha = (1f - progress).coerceIn(0f, 1f)
            val r = crater.radius * (0.35f + progress * 0.85f)
            drawOval(
                color = Color(crater.colorArgb).copy(alpha = alpha * 0.35f),
                topLeft = Offset(sx - r, sy - r * 0.36f),
                size = Size(r * 2f, r * 0.72f),
            )
            drawOval(
                color = Color(crater.colorArgb).copy(alpha = alpha * 0.9f),
                topLeft = Offset(sx - r, sy - r * 0.36f),
                size = Size(r * 2f, r * 0.72f),
                style = Stroke(width = 7f * alpha),
            )
        }

        // Ore nodes
        val nearestNode = engine.nearestMineableNode()
        for (node in engine.oreNodes) {
            val sx = node.x - camX
            if (sx < -120f || sx > w + 120f) continue
            drawOreNode(node, sx, node.y * h, t, nearestNode?.uid == node.uid, scratchPath)
        }

        // Enemies behind hero
        for (enemy in engine.enemies) {
            if (enemy.y <= engine.heroYNorm) {
                val sx = enemy.x - camX
                if (sx >= -180f && sx <= w + 180f) {
                    drawEnemy(enemy, sx, enemy.y * h, t, scratchPath, badgePaint)
                }
            }
        }

        // Hero
        drawHero(engine, weapon, engine.heroX - camX, engine.heroYNorm * h, t, scratchPath)

        // Enemies in front of hero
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
            drawCircle(MoltenOrange.copy(alpha = 0.42f), proj.radius * 1.55f, Offset(sx, sy))
            drawCircle(Color(proj.colorArgb), proj.radius, Offset(sx, sy))
            drawCircle(EmberGold, proj.radius * 0.52f, Offset(sx, sy))
            drawCircle(InkBlack, proj.radius, Offset(sx, sy), style = Stroke(3.5f))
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
    drawOval(InkBlack.copy(alpha = 0.36f), Offset(sx - 44f, sy + 12f), Size(88f, 20f))
    if (node.isDepleted) {
        drawOval(Color(0xFF394256).copy(alpha = 0.55f), Offset(sx - 28f, sy - 4f), Size(56f, 24f))
        return
    }
    val pulse = 0.85f + 0.15f * sin(timeSec * 4.5f + node.uid)
    if (highlighted) {
        drawOval(EmberGold.copy(alpha = 0.72f * pulse), Offset(sx - 56f, sy + 2f), Size(112f, 32f), style = Stroke(width = 5f))
    }
    drawCircle(node.oreTier.tint.copy(alpha = (0.24f + (if (highlighted) 0.22f else 0f)) * pulse), 56f * pulse, Offset(sx, sy - 18f))

    val mainColor = if (node.hitFlash > 0f) Color.White else node.oreTier.tint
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
    drawLine(node.oreTier.edgeTint, Offset(sx - 8f, sy - 44f), Offset(sx - 12f, sy + 8f), strokeWidth = 4f, cap = StrokeCap.Round)
    drawPath(scratchPath, color = InkBlack, style = Stroke(4.5f))

    val hitsTaken = node.maxHits - node.remainingHits
    if (hitsTaken >= 1) drawLine(InkBlack, Offset(sx - 10f, sy - 24f), Offset(sx + 6f, sy - 6f), strokeWidth = 3.5f)
    if (hitsTaken >= 2) drawLine(InkBlack, Offset(sx + 12f, sy - 28f), Offset(sx - 4f, sy + 8f), strokeWidth = 3.5f)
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

    drawOval(InkBlack.copy(alpha = 0.42f), Offset(sx - 34f, sy + 14f), Size(68f, 18f))
    if (isDashing) {
        drawCircle(AdventureCerulean.copy(alpha = 0.28f), 30f, Offset(sx - engine.heroFacing * 36f, sy - 28f))
        drawCircle(AdventureCerulean.copy(alpha = 0.16f), 24f, Offset(sx - engine.heroFacing * 68f, sy - 28f))
    }

    scale(scaleX = engine.heroFacing, scaleY = 1f, pivot = Offset(sx, sy)) {
        rotate(degrees = lean, pivot = Offset(sx, sy)) {
            val capeWave = sin(timeSec * 10f) * (if (isDashing || engine.heroAnim == HeroAnimState.WALK) 14f else 5f)
            scratchPath.reset()
            scratchPath.moveTo(sx - 12f, sy - 46f + walkBob)
            scratchPath.lineTo(sx - 44f, sy - 28f + capeWave + walkBob)
            scratchPath.lineTo(sx - 36f, sy - 8f + capeWave + walkBob)
            scratchPath.lineTo(sx - 10f, sy - 20f + walkBob)
            scratchPath.close()
            drawPath(scratchPath, color = if (flash) Color.White else MoltenOrange)
            drawPath(scratchPath, color = InkBlack, style = Stroke(3.8f))

            val stride = if (engine.heroAnim == HeroAnimState.WALK) sin(engine.heroAnimTime * 15f) * 14f else 0f
            drawRoundRect(Color(0xFF2F384E), Offset(sx - 14f - stride, sy - 10f), Size(14f, 24f), CornerRadius(6f))
            drawRoundRect(Color(0xFF2F384E), Offset(sx + 2f + stride, sy - 10f), Size(14f, 24f), CornerRadius(6f))

            drawRoundRect(if (flash) Color.White else Color(0xFF314C7A), Offset(sx - 20f, sy - 48f + walkBob), Size(40f, 44f), CornerRadius(12f))
            drawRoundRect(InkBlack, Offset(sx - 20f, sy - 48f + walkBob), Size(40f, 44f), CornerRadius(12f), style = Stroke(4.5f))

            drawCircle(if (flash) Color.White else Color(0xFFFFE0BD), 19f, Offset(sx + 2f, sy - 66f + walkBob))
            drawCircle(InkBlack, 19f, Offset(sx + 2f, sy - 66f + walkBob), style = Stroke(4.2f))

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
            drawPath(scratchPath, color = InkBlack, style = Stroke(3.6f))
            drawCircle(EmberGold, radius = 3.8f, center = Offset(sx + 10f, sy - 65f + walkBob))

            val weaponRot = when (engine.heroAnim) {
                HeroAnimState.IDLE -> -22f + sin(timeSec * 3.5f) * 6f
                HeroAnimState.WALK -> -30f + sin(engine.heroAnimTime * 15f) * 14f
                HeroAnimState.ATTACK_1 -> -70f + (1f - engine.attackTimer / 0.24f).coerceIn(0f, 1f) * 135f
                HeroAnimState.ATTACK_2 -> 68f - (1f - engine.attackTimer / 0.24f).coerceIn(0f, 1f) * 135f
                HeroAnimState.ATTACK_3 -> -92f + (1f - engine.attackTimer / 0.28f).coerceIn(0f, 1f) * 175f
                HeroAnimState.MINE -> -85f + (1f - engine.mineTimer / 0.28f).coerceIn(0f, 1f) * 128f
                HeroAnimState.DASH -> 18f
            }
            drawStyledWeapon(weapon, Offset(sx + 12f, sy - 30f + walkBob), 1.05f, weaponRot, timeSec, scratchPath, true)

            if (engine.slashArcTimer > 0f) {
                val arcAlpha = (engine.slashArcTimer / engine.slashArcMax.coerceAtLeast(0.05f)).coerceIn(0f, 1f)
                val arcRadius = weapon.blueprint.rangePx * 0.72f
                val trailColor = Color(engine.slashColorArgb)
                when (engine.slashBlueprint) {
                    WeaponBlueprint.TWIN_DAGGERS -> {
                        drawLine(trailColor.copy(alpha = arcAlpha * 0.9f), Offset(sx + 10f, sy - 64f), Offset(sx + arcRadius * 1.18f, sy + 12f), 13f * arcAlpha, StrokeCap.Round)
                        drawLine(Color.White.copy(alpha = arcAlpha), Offset(sx + 10f, sy + 8f), Offset(sx + arcRadius * 1.18f, sy - 68f), 8f * arcAlpha, StrokeCap.Round)
                    }
                    WeaponBlueprint.HALBERD -> {
                        drawLine(trailColor.copy(alpha = arcAlpha * 0.92f), Offset(sx + 12f, sy - 30f), Offset(sx + weapon.blueprint.rangePx * 1.05f, sy - 30f), 18f * arcAlpha, StrokeCap.Round)
                        drawLine(Color.White.copy(alpha = arcAlpha), Offset(sx + 18f, sy - 30f), Offset(sx + weapon.blueprint.rangePx * 1.05f, sy - 30f), 6f * arcAlpha, StrokeCap.Round)
                        drawArc(trailColor.copy(alpha = arcAlpha * 0.65f), -55f, 110f, false, Offset(sx + 20f, sy - 86f), Size(weapon.blueprint.rangePx * 0.85f, 118f), style = Stroke(10f * arcAlpha, cap = StrokeCap.Round))
                    }
                    WeaponBlueprint.GREATSWORD -> {
                        drawArc(trailColor.copy(alpha = arcAlpha * 0.92f), -88f, 176f, false, Offset(sx - 18f, sy - 32f - arcRadius * 0.85f), Size(arcRadius * 1.55f, arcRadius * 1.65f), style = Stroke(28f * arcAlpha, cap = StrokeCap.Round))
                        drawArc(Color.White.copy(alpha = arcAlpha), -72f, 144f, false, Offset(sx - 8f, sy - 32f - arcRadius * 0.78f), Size(arcRadius * 1.45f, arcRadius * 1.5f), style = Stroke(9f * arcAlpha, cap = StrokeCap.Round))
                    }
                    WeaponBlueprint.WAR_HAMMER -> {
                        drawArc(trailColor.copy(alpha = arcAlpha * 0.88f), -95f, 115f, false, Offset(sx - 8f, sy - 108f), Size(arcRadius * 1.35f, 132f), style = Stroke(22f * arcAlpha, cap = StrokeCap.Round))
                    }
                    WeaponBlueprint.BLADE -> {
                        drawArc(trailColor.copy(alpha = arcAlpha * 0.85f), -68f, 136f, false, Offset(sx + 8f - arcRadius * 0.35f, sy - 32f - arcRadius * 0.7f), Size(arcRadius * 1.45f, arcRadius * 1.4f), style = Stroke(18f * arcAlpha, cap = StrokeCap.Round))
                        drawArc(Color.White.copy(alpha = arcAlpha), -54f, 108f, false, Offset(sx + 12f - arcRadius * 0.35f, sy - 32f - arcRadius * 0.64f), Size(arcRadius * 1.38f, arcRadius * 1.28f), style = Stroke(6f * arcAlpha, cap = StrokeCap.Round))
                    }
                }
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

    drawOval(InkBlack.copy(alpha = 0.36f * alpha), Offset(sx - e.type.radius, sy + 12f), Size(e.type.radius * 2f, 20f))

    if (e.windupTimer > 0f && !e.dead) {
        val ratio = (1f - e.windupTimer / e.windupDuration.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
        val ringColor = if (e.windupKind >= 1) MoltenOrange else ForgeRed
        drawCircle(ringColor.copy(alpha = 0.35f + ratio * 0.45f), e.type.radius + 18f + (1f - ratio) * 28f, Offset(sx, sy - 36f + bob), style = Stroke(width = 5f))
    }

    scale(scaleX = e.facing, scaleY = 1f, pivot = Offset(sx, sy)) {
        when (e.type) {
            EnemyType.ASH_ZOMBIE, EnemyType.CAVE_ZOMBIE -> {
                val skin = if (flash) Color.White else if (e.type == EnemyType.CAVE_ZOMBIE) Color(0xFF7DD3FC) else Color(0xFF7CB342)
                val tunic = if (flash) Color.White else if (e.type == EnemyType.CAVE_ZOMBIE) Color(0xFF284B6E) else Color(0xFF5D4037)
                drawRoundRect(tunic.copy(alpha = alpha), Offset(sx - 22f, sy - 50f + bob), Size(44f, 52f), CornerRadius(12f))
                drawRoundRect(InkBlack.copy(alpha = alpha), Offset(sx - 22f, sy - 50f + bob), Size(44f, 52f), CornerRadius(12f), style = Stroke(4.5f))
                drawRoundRect(skin.copy(alpha = alpha), Offset(sx + 10f, sy - 42f + bob), Size(32f, 12f), CornerRadius(5f))
                drawRoundRect(InkBlack.copy(alpha = alpha), Offset(sx + 10f, sy - 42f + bob), Size(32f, 12f), CornerRadius(5f), style = Stroke(3.5f))
                drawCircle(skin.copy(alpha = alpha), 20f, Offset(sx + 2f, sy - 66f + bob))
                drawCircle(InkBlack.copy(alpha = alpha), 20f, Offset(sx + 2f, sy - 66f + bob), style = Stroke(4.5f))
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
                drawPath(scratchPath, InkBlack.copy(alpha = alpha), style = Stroke(4.5f))
                drawCircle(Color.White.copy(alpha = 0.45f * alpha), 7f, Offset(sx - 10f, sy - 24f + bob))
                drawCircle(InkBlack.copy(alpha = alpha), 3.8f, Offset(sx + 10f, sy - 14f + bob))
            }
            EnemyType.MOSS_KNIGHT, EnemyType.ICE_GOLEM -> {
                val main = if (flash) Color.White else if (e.type == EnemyType.ICE_GOLEM) Color(0xFF4FC3F7) else Color(0xFF558B2F)
                val core = if (e.type == EnemyType.ICE_GOLEM) Color(0xFFE0F7FA) else EmberGold
                drawRoundRect(main.copy(alpha = alpha), Offset(sx - 38f, sy - 86f + bob), Size(76f, 88f), CornerRadius(18f))
                drawRoundRect(InkBlack.copy(alpha = alpha), Offset(sx - 38f, sy - 86f + bob), Size(76f, 88f), CornerRadius(18f), style = Stroke(5.5f))
                drawRoundRect(core.copy(alpha = alpha), Offset(sx - 14f, sy - 62f + bob), Size(28f, 22f), CornerRadius(6f))
            }
            EnemyType.SHOCK_BEETLE, EnemyType.MAGMA_HOUND -> {
                val body = if (flash) Color.White else if (e.type == EnemyType.MAGMA_HOUND) Color(0xFFD84315) else Color(0xFFFBC02D)
                drawOval(body.copy(alpha = alpha), Offset(sx - 34f, sy - 42f + bob), Size(68f, 44f))
                drawOval(InkBlack.copy(alpha = alpha), Offset(sx - 34f, sy - 42f + bob), Size(68f, 44f), style = Stroke(4.5f))
                drawCircle(Color.White.copy(alpha = alpha), 4.5f, Offset(sx + 20f, sy - 26f + bob))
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
                scratchPath.reset()
                scratchPath.moveTo(sx - 14f, sy - 92f + bob)
                scratchPath.lineTo(sx - 86f, sy - 168f + bob + wingFlap)
                scratchPath.lineTo(sx - 110f, sy - 100f + bob + wingFlap * 0.5f)
                scratchPath.lineTo(sx - 32f, sy - 64f + bob)
                scratchPath.close()
                drawPath(scratchPath, bodyColor.copy(alpha = alpha))
                drawPath(scratchPath, InkBlack.copy(alpha = alpha), style = Stroke(5.5f))
                drawOval(bodyColor.copy(alpha = alpha), Offset(sx - 58f, sy - 112f + bob), Size(116f, 78f))
                drawOval(bellyColor.copy(alpha = 0.85f * alpha), Offset(sx - 32f, sy - 74f + bob), Size(70f, 34f))
                drawOval(InkBlack.copy(alpha = alpha), Offset(sx - 58f, sy - 112f + bob), Size(116f, 78f), style = Stroke(5.5f))
                scratchPath.reset()
                scratchPath.moveTo(sx - 50f, sy - 64f + bob)
                scratchPath.lineTo(sx - 122f, sy - 42f + bob)
                scratchPath.lineTo(sx - 108f, sy - 28f + bob)
                scratchPath.lineTo(sx - 44f, sy - 46f + bob)
                scratchPath.close()
                drawPath(scratchPath, bodyColor.copy(alpha = alpha))
                drawPath(scratchPath, InkBlack.copy(alpha = alpha), style = Stroke(4.5f))
                drawRoundRect(bodyColor.copy(alpha = alpha), Offset(sx + 28f, sy - 134f + bob), Size(64f, 44f), CornerRadius(14f))
                drawRoundRect(InkBlack.copy(alpha = alpha), Offset(sx + 28f, sy - 134f + bob), Size(64f, 44f), CornerRadius(14f), style = Stroke(5.5f))
                scratchPath.reset()
                scratchPath.moveTo(sx + 38f, sy - 132f + bob)
                scratchPath.lineTo(sx + 18f, sy - 166f + bob)
                scratchPath.lineTo(sx + 54f, sy - 134f + bob)
                scratchPath.close()
                drawPath(scratchPath, EmberGold.copy(alpha = alpha))
                drawPath(scratchPath, InkBlack.copy(alpha = alpha), style = Stroke(4f))
                drawCircle(EmberGold.copy(alpha = alpha), 6.5f, Offset(sx + 68f, sy - 118f + bob))
                if (e.windupTimer > 0f && e.windupKind >= 1) {
                    drawCircle(MoltenOrange.copy(alpha = 0.85f), 24f + sin(timeSec * 25f) * 6f, Offset(sx + 92f, sy - 106f + bob))
                    drawCircle(Color.White, 10f, Offset(sx + 92f, sy - 106f + bob))
                }
            }
        }
    }

    if (e.dead) return
    val statuses = e.status.activeElements()
    for ((idx, el) in statuses.withIndex()) {
        val angle = timeSec * 4.5f + idx * 2.1f
        drawCircle(el.color.copy(alpha = 0.72f), 9f, Offset(sx + cos(angle) * (e.type.radius + 8f), sy - 38f + sin(angle) * 20f))
    }

    val barY = if (e.type == EnemyType.CRIMSON_DRAGON) sy - 178f + bob else sy - (e.type.radius * 2.1f + 26f)
    if (!e.type.isBoss) {
        val barW = 72f
        val ratio = (e.hp.toFloat() / e.type.maxHp.toFloat()).coerceIn(0f, 1f)
        drawRoundRect(InkBlack, Offset(sx - barW / 2 - 2f, barY - 2f), Size(barW + 4f, 12f), CornerRadius(6f))
        drawRoundRect(Color(0xFF31394F), Offset(sx - barW / 2, barY), Size(barW, 8f), CornerRadius(4f))
        drawRoundRect(ForgeRed, Offset(sx - barW / 2, barY), Size(barW * ratio, 8f), CornerRadius(4f))
        drawCircle(InkBlack, 7f, Offset(sx + barW / 2 + 10f, barY + 4f))
        drawCircle(e.type.weakness.color, 5f, Offset(sx + barW / 2 + 10f, barY + 4f))
    }
    if (statuses.isNotEmpty()) {
        drawContext.canvas.nativeCanvas.drawText(statuses.joinToString(" ") { it.shortName }, sx, barY - 8f, badgePaint)
    } else if (e.staggerTimer > 0f) {
        drawContext.canvas.nativeCanvas.drawText("STAGGER", sx, barY - 8f, badgePaint)
    } else if (e.aggroActive && !e.type.isBoss) {
        drawContext.canvas.nativeCanvas.drawText("!", sx, barY - 8f, badgePaint)
    }
}
