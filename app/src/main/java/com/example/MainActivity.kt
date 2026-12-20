package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.model.GameTab
import com.example.ui.GameViewModel
import com.example.ui.components.TopGameBar
import com.example.ui.screens.*
import com.example.ui.theme.*

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemBarsImmersive()

        setContent {
            EmberbladeTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = DeepSlate) {
                    EmberbladeApp(viewModel)
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBarsImmersive()
        }
    }

    private fun hideSystemBarsImmersive() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}

@Composable
private fun EmberbladeApp(viewModel: GameViewModel) {
    val showTitle by viewModel.showTitle.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val activeBiome by viewModel.activeBiome.collectAsStateWithLifecycle()
    val weapons by viewModel.weapons.collectAsStateWithLifecycle()
    val materials by viewModel.materials.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val bestiary by viewModel.bestiary.collectAsStateWithLifecycle()
    val discoveredReactions by viewModel.discoveredReactions.collectAsStateWithLifecycle()
    val salvageBurstTick by viewModel.salvageBurstTick.collectAsStateWithLifecycle()
    val forgeState by viewModel.forgeState.collectAsStateWithLifecycle()
    val wildsFrameTick by viewModel.wildsFrameTick.collectAsStateWithLifecycle()
    val pixelArtMode by viewModel.pixelArtMode.collectAsStateWithLifecycle()
    val banner by viewModel.feedbackBanner.collectAsStateWithLifecycle()

    if (showTitle) {
        TitleScreen(onEnterForge = { viewModel.dismissTitle() })
        return
    }

    val equippedWeapon = weapons.firstOrNull { it.isEquipped }
        ?: weapons.firstOrNull()
        ?: viewModel.equippedWeapon

    // Re-read hero HP smoothly on Wilds ticks so top bar reflects live damage & heals
    val liveHeroHp = if (activeTab == GameTab.WILDS && wildsFrameTick >= 0L) {
        viewModel.wildsEngine.heroHp
    } else {
        progress.maxHp
    }

    Box(modifier = Modifier.fillMaxSize().background(DeepSlate)) {
        when (activeTab) {
            GameTab.FORGE -> ForgeScreen(
                forgeState = forgeState,
                equippedWeapon = equippedWeapon,
                materials = materials,
                progress = progress,
                onSelectBlueprint = viewModel::selectForgeBlueprint,
                onSelectOre = viewModel::selectForgeOre,
                onSelectCore = viewModel::selectForgeCore,
                onStartForge = viewModel::startForging,
                onPumpBellows = viewModel::pumpBellows,
                onLockHeat = viewModel::lockHeatAndHammer,
                onStrikeAnvil = viewModel::strikeAnvil,
                onQuench = viewModel::quenchBlade,
                onFinishReveal = viewModel::finishForgeReveal,
                onEnhanceEquipped = { viewModel.enhanceWeapon(equippedWeapon) },
                onGoToWilds = { viewModel.switchTab(GameTab.WILDS) },
                onStepForge = viewModel::stepForge,
            )

            GameTab.WILDS -> WildsScreen(
                engine = viewModel.wildsEngine,
                activeBiome = activeBiome,
                equippedWeapon = equippedWeapon,
                pixelArtMode = pixelArtMode,
                frameTick = wildsFrameTick,
                onSelectBiome = viewModel::selectBiome,
                onTogglePixelMode = viewModel::togglePixelArtMode,
                onMoveChanged = { mx, my ->
                    viewModel.moveX = mx
                    viewModel.moveY = my
                },
                onAttack = viewModel::onWildsAttack,
                onDash = viewModel::onWildsDash,
                onMine = viewModel::onWildsMine,
                onHeal = viewModel::onWildsHeal,
                onStep = viewModel::stepWilds,
                onReturnToForge = viewModel::returnToForgeFromDefeat,
            )

            GameTab.ARMORY -> ArmoryScreen(
                weapons = weapons,
                materials = materials,
                gold = progress.gold,
                lastForgedWeaponId = progress.lastForgedWeaponId,
                salvageBurstTick = salvageBurstTick,
                onEquip = viewModel::equipWeapon,
                onEnhance = viewModel::enhanceWeapon,
                onInfuse = viewModel::infuseElement,
                onSalvage = viewModel::salvageWeapon,
            )

            GameTab.CODEX -> CodexScreen(
                materials = materials,
                bestiary = bestiary,
                discoveredReactions = discoveredReactions,
                progress = progress,
            )
        }

        // Slim top pill navigation bar floating over full-bleed landscape world
        TopGameBar(
            activeTab = activeTab,
            progress = progress,
            heroHp = liveHeroHp,
            onSelectTab = viewModel::switchTab,
            onToggleSound = viewModel::toggleSound,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        // Subtle completion / loot / status toast pill
        AnimatedVisibility(
            visible = banner != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp),
        ) {
            Box(
                modifier = Modifier
                    .background(PanelSurfaceGlass, RoundedCornerShape(16.dp))
                    .border(2.dp, EmberGold, RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 7.dp),
            ) {
                Text(
                    text = banner.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    color = EmberGold,
                )
            }
        }
    }
}
