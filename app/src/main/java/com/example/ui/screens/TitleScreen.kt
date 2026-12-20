package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Hardware
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.engine.ForgeEngine
import com.example.game.model.ElementType
import com.example.game.model.OreTier
import com.example.game.model.WeaponBlueprint
import com.example.ui.components.CelButton
import com.example.ui.render.drawStyledWeapon
import com.example.ui.theme.*
import kotlin.math.sin

@Composable
fun TitleScreen(onEnterForge: () -> Unit) {
    var timeSec by remember { mutableFloatStateOf(0f) }
    val scratchPath = remember { Path() }
    val heroWeapon = remember {
        ForgeEngine.forgeWeapon(
            blueprint = WeaponBlueprint.GREATSWORD,
            oreTier = OreTier.EMBERITE,
            coreElement = ElementType.BURN,
            quality = 98,
        ).copy(enhanceLevel = 10)
    }

    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0.016f else ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                last = now
                timeSec += dt
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(InkBlack)) {
        Image(
            painter = painterResource(id = R.drawable.img_wilds_caldera),
            contentDescription = "Emberblade volcanic caldera background",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.08f
                    scaleY = 1.08f
                    translationX = sin(timeSec * 0.35f) * 18f
                },
        )
        // Moody vignette scrim for bold title pop
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            InkBlack.copy(alpha = 0.72f),
                            InkBlack.copy(alpha = 0.28f),
                            InkBlack.copy(alpha = 0.65f),
                        ),
                    ),
                ),
        )

        // Glowing floating Mythic Emberblade on right side
        Canvas(modifier = Modifier.fillMaxSize()) {
            val bob = sin(timeSec * 2.2f) * 12f
            drawStyledWeapon(
                weapon = heroWeapon,
                origin = Offset(size.width * 0.56f, size.height * 0.52f + bob),
                scale = 2.6f,
                rotationDeg = -18f,
                timeSec = timeSec,
                scratchPath = scratchPath,
                drawAura = true,
            )
            // Drifting embers
            for (i in 0 until 14) {
                val ex = ((i * 113f + timeSec * (28f + i * 3f)) % size.width)
                val ey = size.height - ((i * 77f + timeSec * (44f + i * 4f)) % size.height)
                drawCircle(
                    color = if (i % 2 == 0) EmberGold.copy(alpha = 0.75f) else MoltenOrange.copy(alpha = 0.65f),
                    radius = 3f + (i % 3) * 2.2f,
                    center = Offset(ex, ey),
                )
            }
        }

        // Left-aligned bold anime title lockup
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 48.dp, end = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .background(MoltenOrange, RoundedCornerShape(10.dp))
                    .border(2.dp, InkBlack, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "2.5D ACTION FORGE RPG",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkBlack,
                )
            }
            Text(
                text = "EMBERBLADE",
                style = MaterialTheme.typography.displayLarge,
                color = WarmCream,
            )
            Text(
                text = "Forge glowing elemental weapons.\nMine rare ores. Slay the Crimson Dragon.",
                style = MaterialTheme.typography.bodyLarge,
                color = SoftStone,
                textAlign = TextAlign.Start,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CelButton(
                    text = "ENTER FORGE",
                    accent = EmberGold,
                    testTag = "enter_forge_button",
                    onClick = onEnterForge,
                )
                Icon(
                    imageVector = Icons.Filled.Hardware,
                    contentDescription = "Forge emblem",
                    tint = MoltenOrange,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
    }
}
