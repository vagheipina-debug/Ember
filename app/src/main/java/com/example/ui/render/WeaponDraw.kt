package com.example.ui.render

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.game.engine.ForgeEngine
import com.example.game.model.WeaponBlueprint
import com.example.game.model.WeaponData
import com.example.ui.theme.InkBlack
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Reusable cel-shaded weapon renderer with progressive +0..+10 glowing auras.
 * Accepts a reusable Path to avoid allocations inside 60fps Canvas draw loops.
 */
fun DrawScope.drawStyledWeapon(
    weapon: WeaponData,
    origin: Offset,
    scale: Float,
    rotationDeg: Float,
    timeSec: Float,
    scratchPath: Path,
    drawAura: Boolean = true,
) {
    val tier = ForgeEngine.auraTier(weapon.enhanceLevel)
    val intensity = weapon.auraIntensity
    val auraColor = weapon.auraColor
    val secondaryColor = weapon.secondaryAuraColor
    val pulse = 0.85f + 0.15f * sin(timeSec * (3.2f + tier * 0.9f))

    rotate(degrees = rotationDeg, pivot = origin) {
        // Progressive enhancement glow aura driven by Quality + Enhance + Rarity
        if (drawAura && (tier >= 1 || intensity >= 0.30f)) {
            val baseRadius = (36f + tier * 8f + intensity * 24f) * scale * pulse
            val alphaOuter = (0.14f + intensity * 0.38f).coerceAtMost(0.58f)
            drawCircle(
                color = auraColor.copy(alpha = alphaOuter),
                radius = baseRadius,
                center = Offset(origin.x + 28f * scale, origin.y),
            )
            if (tier >= 2 || intensity >= 0.45f) {
                drawCircle(
                    color = secondaryColor.copy(alpha = (0.18f + intensity * 0.18f) * pulse),
                    radius = baseRadius * 0.68f,
                    center = Offset(origin.x + 36f * scale, origin.y),
                )
            }
            if (tier >= 4 || intensity >= 0.72f) {
                // Radiant energy ring halo for high-tier weapons
                drawCircle(
                    color = auraColor.copy(alpha = 0.35f + intensity * 0.25f),
                    radius = baseRadius * 0.92f,
                    center = Offset(origin.x + 28f * scale, origin.y),
                    style = Stroke(width = (2.2f + intensity * 3.8f) * scale),
                )
            }
            if (tier >= 3 || intensity >= 0.58f) {
                // Orbiting energy motes
                val moteCount = if (tier >= 5 || intensity >= 0.88f) 6 else if (tier >= 4) 4 else 3
                for (i in 0 until moteCount) {
                    val angle = timeSec * (2.6f + i * 0.25f) + (i * (2f * PI.toFloat() / moteCount))
                    val mx = origin.x + 34f * scale + cos(angle) * (36f + tier * 4f) * scale
                    val my = origin.y + sin(angle) * (18f + tier * 3f) * scale
                    drawCircle(
                        color = if (i % 2 == 0) Color.White else auraColor,
                        radius = (2.5f + intensity * 3.2f) * scale,
                        center = Offset(mx, my),
                    )
                }
            }
        }

        val bladeColor = weapon.oreTier.tint
        val edgeColor = weapon.oreTier.edgeTint
        val strokeW = 2.6f * scale

        when (weapon.blueprint) {
            WeaponBlueprint.BLADE -> {
                // Handle & pommel
                drawRoundRect(
                    color = Color(0xFF4B322A),
                    topLeft = Offset(origin.x - 18f * scale, origin.y - 3.5f * scale),
                    size = Size(20f * scale, 7f * scale),
                    cornerRadius = CornerRadius(2f * scale),
                )
                drawRoundRect(
                    color = InkBlack,
                    topLeft = Offset(origin.x - 18f * scale, origin.y - 3.5f * scale),
                    size = Size(20f * scale, 7f * scale),
                    cornerRadius = CornerRadius(2f * scale),
                    style = Stroke(strokeW * 0.8f),
                )
                // Guard
                drawRoundRect(
                    color = weapon.rarity.color,
                    topLeft = Offset(origin.x - 1f * scale, origin.y - 11f * scale),
                    size = Size(6.5f * scale, 22f * scale),
                    cornerRadius = CornerRadius(3f * scale),
                )
                // Blade
                scratchPath.reset()
                scratchPath.moveTo(origin.x + 5f * scale, origin.y - 6.5f * scale)
                scratchPath.lineTo(origin.x + 62f * scale, origin.y - 5.5f * scale)
                scratchPath.lineTo(origin.x + 79f * scale, origin.y)
                scratchPath.lineTo(origin.x + 62f * scale, origin.y + 5.5f * scale)
                scratchPath.lineTo(origin.x + 5f * scale, origin.y + 6.5f * scale)
                scratchPath.close()
                drawPath(scratchPath, color = bladeColor)
                drawLine(
                    color = edgeColor,
                    start = Offset(origin.x + 8f * scale, origin.y - 2f * scale),
                    end = Offset(origin.x + 68f * scale, origin.y - 1f * scale),
                    strokeWidth = 2.4f * scale,
                    cap = StrokeCap.Round,
                )
                drawPath(scratchPath, color = if (tier >= 5) Color.White else InkBlack, style = Stroke(strokeW))
            }

            WeaponBlueprint.GREATSWORD -> {
                drawRoundRect(
                    color = Color(0xFF422820),
                    topLeft = Offset(origin.x - 24f * scale, origin.y - 4.5f * scale),
                    size = Size(26f * scale, 9f * scale),
                    cornerRadius = CornerRadius(3f * scale),
                )
                drawRoundRect(
                    color = weapon.rarity.color,
                    topLeft = Offset(origin.x - 1f * scale, origin.y - 16f * scale),
                    size = Size(9f * scale, 32f * scale),
                    cornerRadius = CornerRadius(3f * scale),
                )
                scratchPath.reset()
                scratchPath.moveTo(origin.x + 7f * scale, origin.y - 11f * scale)
                scratchPath.lineTo(origin.x + 76f * scale, origin.y - 8.5f * scale)
                scratchPath.lineTo(origin.x + 98f * scale, origin.y)
                scratchPath.lineTo(origin.x + 76f * scale, origin.y + 8.5f * scale)
                scratchPath.lineTo(origin.x + 7f * scale, origin.y + 11f * scale)
                scratchPath.close()
                drawPath(scratchPath, color = bladeColor)
                // Glowing fuller rune stripe
                drawLine(
                    color = if (tier >= 1) auraColor else edgeColor,
                    start = Offset(origin.x + 14f * scale, origin.y),
                    end = Offset(origin.x + 74f * scale, origin.y),
                    strokeWidth = 3.5f * scale,
                    cap = StrokeCap.Round,
                )
                drawPath(scratchPath, color = InkBlack, style = Stroke(strokeW))
            }

            WeaponBlueprint.TWIN_DAGGERS -> {
                for (offsetY in listOf(-8f, 8f)) {
                    scratchPath.reset()
                    scratchPath.moveTo(origin.x + 2f * scale, origin.y + (offsetY - 4f) * scale)
                    scratchPath.lineTo(origin.x + 48f * scale, origin.y + (offsetY - 1.5f) * scale)
                    scratchPath.lineTo(origin.x + 60f * scale, origin.y + offsetY * scale)
                    scratchPath.lineTo(origin.x + 42f * scale, origin.y + (offsetY + 4f) * scale)
                    scratchPath.lineTo(origin.x + 2f * scale, origin.y + (offsetY + 4f) * scale)
                    scratchPath.close()
                    drawPath(scratchPath, color = bladeColor)
                    drawLine(
                        color = if (tier >= 1) auraColor else edgeColor,
                        start = Offset(origin.x + 6f * scale, origin.y + offsetY * scale),
                        end = Offset(origin.x + 48f * scale, origin.y + offsetY * scale),
                        strokeWidth = 2f * scale,
                    )
                    drawPath(scratchPath, color = InkBlack, style = Stroke(strokeW * 0.85f))
                }
            }

            WeaponBlueprint.WAR_HAMMER -> {
                drawRoundRect(
                    color = Color(0xFF5D4037),
                    topLeft = Offset(origin.x - 18f * scale, origin.y - 4f * scale),
                    size = Size(72f * scale, 8f * scale),
                    cornerRadius = CornerRadius(3f * scale),
                )
                drawRoundRect(
                    color = bladeColor,
                    topLeft = Offset(origin.x + 42f * scale, origin.y - 24f * scale),
                    size = Size(28f * scale, 48f * scale),
                    cornerRadius = CornerRadius(6f * scale),
                )
                drawRoundRect(
                    color = if (tier >= 1) auraColor else weapon.rarity.color,
                    topLeft = Offset(origin.x + 47f * scale, origin.y - 18f * scale),
                    size = Size(18f * scale, 36f * scale),
                    cornerRadius = CornerRadius(4f * scale),
                    style = Stroke(2.6f * scale),
                )
                drawRoundRect(
                    color = InkBlack,
                    topLeft = Offset(origin.x + 42f * scale, origin.y - 24f * scale),
                    size = Size(28f * scale, 48f * scale),
                    cornerRadius = CornerRadius(6f * scale),
                    style = Stroke(strokeW),
                )
            }

            WeaponBlueprint.HALBERD -> {
                drawRoundRect(
                    color = Color(0xFF5B3E31),
                    topLeft = Offset(origin.x - 28f * scale, origin.y - 3.5f * scale),
                    size = Size(92f * scale, 7f * scale),
                    cornerRadius = CornerRadius(3f * scale),
                )
                // Axe head
                scratchPath.reset()
                scratchPath.moveTo(origin.x + 48f * scale, origin.y - 2f * scale)
                scratchPath.lineTo(origin.x + 70f * scale, origin.y - 26f * scale)
                scratchPath.lineTo(origin.x + 84f * scale, origin.y - 12f * scale)
                scratchPath.lineTo(origin.x + 76f * scale, origin.y + 4f * scale)
                scratchPath.lineTo(origin.x + 48f * scale, origin.y + 2f * scale)
                scratchPath.close()
                drawPath(scratchPath, color = bladeColor)
                drawPath(scratchPath, color = InkBlack, style = Stroke(strokeW))
                // Spear tip
                scratchPath.reset()
                scratchPath.moveTo(origin.x + 62f * scale, origin.y - 5f * scale)
                scratchPath.lineTo(origin.x + 102f * scale, origin.y)
                scratchPath.lineTo(origin.x + 62f * scale, origin.y + 5f * scale)
                scratchPath.close()
                drawPath(scratchPath, color = if (tier >= 1) auraColor else edgeColor)
                drawPath(scratchPath, color = InkBlack, style = Stroke(strokeW * 0.85f))
            }
        }
    }
}
