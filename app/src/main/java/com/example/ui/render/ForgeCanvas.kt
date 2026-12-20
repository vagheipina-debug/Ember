package com.example.ui.render

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.game.engine.PooledParticle
import com.example.game.model.ForgePhase
import com.example.game.model.WeaponData
import com.example.ui.ForgeUiState
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Interactive 2.5D Sunspire Forge stage with parallax backdrop breathing,
 * molten ingot color transition, swinging hammer, rhythm rings, quench steam,
 * camera shake, and pooled spark particles (zero allocations in draw loop).
 */
@Composable
fun ForgeStageCanvas(
    state: ForgeUiState,
    previewWeapon: WeaponData,
    modifier: Modifier = Modifier,
    onAnvilTap: () -> Unit,
) {
    val scratchPath = remember { Path() }
    val particles = remember { Array(64) { PooledParticle() } }
    var cursor by remember { mutableIntStateOf(0) }
    var timeSec by remember { mutableFloatStateOf(0f) }

    // Burst sparks on hammer strikes and enhancements
    LaunchedEffect(state.forgeSparkTick, state.enhanceSparkTick) {
        if (state.forgeSparkTick == 0 && state.enhanceSparkTick == 0) return@LaunchedEffect
        val colorArgb = if (state.enhanceSparkTick > 0 && state.phase == ForgePhase.SELECT) {
            0xFFFFD166.toInt()
        } else {
            0xFFFFAB40.toInt()
        }
        repeat(22) {
            val p = particles[cursor]
            cursor = (cursor + 1) % particles.size
            val angle = Random.nextFloat() * 2f * PI.toFloat()
            val spd = 90f + Random.nextFloat() * 240f
            p.active = true
            p.x = 0.50f
            p.y = 0.62f
            p.vx = cos(angle) * spd
            p.vy = sin(angle) * spd - 140f
            p.size = 4f + Random.nextFloat() * 6f
            p.maxLife = 0.45f + Random.nextFloat() * 0.45f
            p.life = p.maxLife
            p.colorArgb = if (it % 3 == 0) 0xFFFFFFFF.toInt() else colorArgb
            p.gravity = 360f
        }
    }

    // Continuous 60fps ambient animation tick
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0.016f else ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                last = now
                timeSec += dt
                // Ambient furnace ember drift
                if (Random.nextFloat() < 0.25f) {
                    val p = particles[cursor]
                    cursor = (cursor + 1) % particles.size
                    p.active = true
                    p.x = 0.68f + (Random.nextFloat() - 0.5f) * 0.14f
                    p.y = 0.52f
                    p.vx = (Random.nextFloat() - 0.5f) * 35f
                    p.vy = -(55f + Random.nextFloat() * 75f)
                    p.size = 3f + Random.nextFloat() * 4f
                    p.maxLife = 1.2f + Random.nextFloat() * 0.8f
                    p.life = p.maxLife
                    p.colorArgb = if (Random.nextFloat() < 0.5f) 0xFFFF6B1A.toInt() else 0xFFFFD166.toInt()
                    p.gravity = -18f
                }
                for (p in particles) {
                    if (!p.active) continue
                    p.life -= dt
                    if (p.life <= 0f) {
                        p.active = false
                        continue
                    }
                    p.x += (p.vx * dt) / 900f
                    p.y += (p.vy * dt) / 500f
                    p.vy += p.gravity * dt
                }
            }
        }
    }

    val breathShift = sin(timeSec * 0.8f) * 10f
    val shakeX = if (state.anvilShake > 0.2f) sin(timeSec * 90f) * state.anvilShake else 0f
    val shakeY = if (state.anvilShake > 0.2f) cos(timeSec * 110f) * state.anvilShake * 0.65f else 0f

    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onAnvilTap,
            ),
    ) {
        // Parallax anime forge workshop backdrop
        Image(
            painter = painterResource(id = R.drawable.img_forge_bg),
            contentDescription = "Sunspire Forge workshop interior",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.08f
                    scaleY = 1.08f
                    translationX = breathShift + shakeX * 0.35f
                    translationY = shakeY * 0.35f
                },
        )

        // Live 2.5D foreground anvil, molten ingot, hammer, rhythm rings & weapon aura
        Canvas(modifier = Modifier.fillMaxSize()) {
            translate(left = shakeX, top = shakeY) {
                val w = size.width
                val h = size.height
                val anvilX = w * 0.50f
                val anvilY = h * 0.68f

                // Warm furnace radial glow responding to heat
                val glowStrength = (0.14f + state.heatLevel * 0.24f + sin(timeSec * 5f) * 0.04f).coerceIn(0.1f, 0.45f)
                drawCircle(
                    color = MoltenOrange.copy(alpha = glowStrength),
                    radius = h * 0.46f,
                    center = Offset(w * 0.72f, h * 0.48f),
                )

                // Floor shadow under anvil stump
                drawOval(
                    color = InkBlack.copy(alpha = 0.48f),
                    topLeft = Offset(anvilX - 108f, anvilY + 70f),
                    size = Size(216f, 40f),
                )

                // Wooden anvil block
                drawRoundRect(
                    color = Color(0xFF543627),
                    topLeft = Offset(anvilX - 70f, anvilY + 12f),
                    size = Size(140f, 76f),
                    cornerRadius = CornerRadius(10f),
                )
                drawRoundRect(
                    color = InkBlack,
                    topLeft = Offset(anvilX - 70f, anvilY + 12f),
                    size = Size(140f, 76f),
                    cornerRadius = CornerRadius(10f),
                    style = Stroke(width = 5f),
                )

                // Cel-shaded steel anvil body
                scratchPath.reset()
                scratchPath.moveTo(anvilX - 118f, anvilY - 26f)
                scratchPath.lineTo(anvilX + 94f, anvilY - 26f)
                scratchPath.lineTo(anvilX + 94f, anvilY + 4f)
                scratchPath.lineTo(anvilX + 62f, anvilY + 16f)
                scratchPath.lineTo(anvilX + 62f, anvilY + 34f)
                scratchPath.lineTo(anvilX - 62f, anvilY + 34f)
                scratchPath.lineTo(anvilX - 62f, anvilY + 16f)
                scratchPath.lineTo(anvilX - 88f, anvilY - 2f)
                scratchPath.close()
                drawPath(scratchPath, color = Color(0xFF475066))
                // Top specular bevel
                drawRoundRect(
                    color = Color(0xFF7D89A8),
                    topLeft = Offset(anvilX - 102f, anvilY - 26f),
                    size = Size(192f, 12f),
                    cornerRadius = CornerRadius(4f),
                )
                drawPath(scratchPath, color = InkBlack, style = Stroke(width = 5f))

                // Draw molten ingot OR finished glowing weapon preview above anvil!
                when (state.phase) {
                    ForgePhase.HEAT, ForgePhase.HAMMER, ForgePhase.QUENCH -> {
                        val heatColor = lerpColor(Color(0xFF5A332D), Color(0xFFFFD166), state.heatLevel.coerceIn(0f, 1f))
                        drawCircle(
                            color = MoltenOrange.copy(alpha = 0.28f + state.heatLevel * 0.35f),
                            radius = 90f,
                            center = Offset(anvilX, anvilY - 40f),
                        )
                        drawRoundRect(
                            color = heatColor,
                            topLeft = Offset(anvilX - 64f, anvilY - 52f),
                            size = Size(128f, 26f),
                            cornerRadius = CornerRadius(9f),
                        )
                        drawRoundRect(
                            color = InkBlack,
                            topLeft = Offset(anvilX - 64f, anvilY - 52f),
                            size = Size(128f, 26f),
                            cornerRadius = CornerRadius(9f),
                            style = Stroke(width = 4.5f),
                        )
                        // Highlight core
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.25f + state.heatLevel * 0.45f),
                            topLeft = Offset(anvilX - 46f, anvilY - 46f),
                            size = Size(92f, 8f),
                            cornerRadius = CornerRadius(4f),
                        )
                    }
                    ForgePhase.SELECT, ForgePhase.REVEAL -> {
                        val display = state.revealWeapon ?: previewWeapon
                        val hoverY = sin(timeSec * 2.5f) * 8f
                        drawStyledWeapon(
                            weapon = display,
                            origin = Offset(anvilX - 74f, anvilY - 98f + hoverY),
                            scale = 2.0f,
                            rotationDeg = -14f,
                            timeSec = timeSec,
                            scratchPath = scratchPath,
                            drawAura = true,
                        )
                    }
                }

                // Contracting rhythm ring during HAMMER mini-game
                if (state.phase == ForgePhase.HAMMER) {
                    val nodeOffsets = arrayOf(-38f, 0f, 38f)
                    val targetX = anvilX + nodeOffsets[state.targetNodeIndex.coerceIn(0, 2)]
                    val targetY = anvilY - 39f
                    // Sweet-spot inner ring
                    drawCircle(
                        color = EmberGold,
                        radius = 32f,
                        center = Offset(targetX, targetY),
                        style = Stroke(width = 5f),
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.35f),
                        radius = 12f,
                        center = Offset(targetX, targetY),
                    )
                    // Contracting outer energy ring
                    val ringRadius = (118f - state.ringProgress * 86f).coerceAtLeast(14f)
                    val inSweet = kotlin.math.abs(1f - state.ringProgress) <= 0.14f
                    drawCircle(
                        color = if (inSweet) Color(0xFF2ECC71) else MoltenOrange,
                        radius = ringRadius,
                        center = Offset(targetX, targetY),
                        style = Stroke(width = if (inSweet) 8f else 5.5f),
                    )
                }

                // Animated blacksmith hammer swinging onto the anvil
                val swingT = (state.hammerSwingTimer / 0.24f).coerceIn(0f, 1f)
                val hammerAngle = if (swingT > 0f) -18f - sin(swingT * PI.toFloat()) * 46f else -52f + sin(timeSec * 2.2f) * 4f
                val hammerPivot = Offset(anvilX + 112f, anvilY - 58f)
                rotate(degrees = hammerAngle, pivot = hammerPivot) {
                    // Handle
                    drawRoundRect(
                        color = Color(0xFF6B4226),
                        topLeft = Offset(hammerPivot.x - 108f, hammerPivot.y - 7f),
                        size = Size(122f, 14f),
                        cornerRadius = CornerRadius(5f),
                    )
                    drawRoundRect(
                        color = InkBlack,
                        topLeft = Offset(hammerPivot.x - 108f, hammerPivot.y - 7f),
                        size = Size(122f, 14f),
                        cornerRadius = CornerRadius(5f),
                        style = Stroke(3.5f),
                    )
                    // Hammer head
                    drawRoundRect(
                        color = Color(0xFF8C97B3),
                        topLeft = Offset(hammerPivot.x - 118f, hammerPivot.y - 30f),
                        size = Size(44f, 60f),
                        cornerRadius = CornerRadius(8f),
                    )
                    drawRoundRect(
                        color = InkBlack,
                        topLeft = Offset(hammerPivot.x - 118f, hammerPivot.y - 30f),
                        size = Size(44f, 60f),
                        cornerRadius = CornerRadius(8f),
                        style = Stroke(4.5f),
                    )
                }

                // Quench steam plume burst
                if (state.steamTimer > 0f) {
                    val steamAlpha = (state.steamTimer / 1.4f).coerceIn(0f, 1f) * 0.55f
                    for (i in 0 until 6) {
                        val rise = (1.4f - state.steamTimer) * (75f + i * 18f)
                        drawCircle(
                            color = Color(0xFFE0F7FA).copy(alpha = steamAlpha),
                            radius = 38f + i * 10f,
                            center = Offset(anvilX + (i - 2.5f) * 32f, anvilY - 30f - rise),
                        )
                    }
                }

                // Pooled sparks & furnace embers
                for (p in particles) {
                    if (!p.active) continue
                    val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
                    drawCircle(
                        color = Color(p.colorArgb).copy(alpha = alpha),
                        radius = p.size * (0.4f + alpha * 0.6f),
                        center = Offset(p.x * w, p.y * h),
                    )
                }
            }
        }
    }
}

private fun lerpColor(a: Color, b: Color, t: Float): Color {
    return Color(
        red = a.red + (b.red - a.red) * t,
        green = a.green + (b.green - a.green) * t,
        blue = a.blue + (b.blue - a.blue) * t,
        alpha = a.alpha + (b.alpha - a.alpha) * t,
    )
}
