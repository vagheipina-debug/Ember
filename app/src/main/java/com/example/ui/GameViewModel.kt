package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.GameRepository
import com.example.game.audio.SynthAudioEngine
import com.example.game.engine.*
import com.example.game.model.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.random.Random

data class ForgeUiState(
    val phase: ForgePhase = ForgePhase.SELECT,
    val selectedBlueprint: WeaponBlueprint = WeaponBlueprint.BLADE,
    val selectedOre: OreTier = OreTier.IRON,
    val selectedCore: ElementType = ElementType.BURN,
    val heatLevel: Float = 0.15f,
    val heatLockedInSweet: Boolean = false,
    val strikesDone: Int = 0,
    val ringProgress: Float = 0f,
    val targetNodeIndex: Int = 0,
    val strikeScores: List<Int> = emptyList(),
    val lastJudgment: StrikeJudgment? = null,
    val judgmentTick: Int = 0,
    val quenchMarker: Float = 0.1f,
    val quenchDir: Float = 1f,
    val quenchBonus: Float = 0f,
    val revealWeapon: WeaponData? = null,
    val hammerSwingTimer: Float = 0f,
    val anvilShake: Float = 0f,
    val steamTimer: Float = 0f,
    val forgeSparkTick: Int = 0,
    val enhanceSparkTick: Int = 0,
    val isGuidedRun: Boolean = false,
)

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = GameRepository(AppDatabase.getInstance(application).gameDao())
    val audio = SynthAudioEngine()

    val weapons: StateFlow<List<WeaponData>> = repository.weapons
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val materials: StateFlow<Map<String, Int>> = repository.materials
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val progress: StateFlow<PlayerProgressData> = repository.progress
        .stateIn(viewModelScope, SharingStarted.Eagerly, PlayerProgressData())

    val bestiary: StateFlow<Map<String, Int>> = repository.bestiary
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val discoveredReactions: StateFlow<Map<String, Int>> = repository.discoveredReactions
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private val _showTitle = MutableStateFlow(true)
    val showTitle: StateFlow<Boolean> = _showTitle.asStateFlow()

    private val _activeTab = MutableStateFlow(GameTab.FORGE)
    val activeTab: StateFlow<GameTab> = _activeTab.asStateFlow()

    private val _activeBiome = MutableStateFlow(BiomeType.MOSSGROVE)
    val activeBiome: StateFlow<BiomeType> = _activeBiome.asStateFlow()

    private val _forgeState = MutableStateFlow(ForgeUiState())
    val forgeState: StateFlow<ForgeUiState> = _forgeState.asStateFlow()

    private val _salvageBurstTick = MutableStateFlow(0)
    val salvageBurstTick: StateFlow<Int> = _salvageBurstTick.asStateFlow()

    private val _feedbackBanner = MutableStateFlow<String?>(null)
    val feedbackBanner: StateFlow<String?> = _feedbackBanner.asStateFlow()

    private val _pixelArtMode = MutableStateFlow(true)
    val pixelArtMode: StateFlow<Boolean> = _pixelArtMode.asStateFlow()

    val wildsEngine = WildsEngine(BiomeType.MOSSGROVE, maxHp = 200)
    private val _wildsFrameTick = MutableStateFlow(0L)
    val wildsFrameTick: StateFlow<Long> = _wildsFrameTick.asStateFlow()

    @Volatile
    var moveX: Float = 0f

    @Volatile
    var moveY: Float = 0f

    val equippedWeapon: WeaponData
        get() = weapons.value.firstOrNull { it.isEquipped }
            ?: weapons.value.firstOrNull()
            ?: ForgeEngine.forgeWeapon(WeaponBlueprint.BLADE, OreTier.IRON, ElementType.NONE, 60)

    init {
        viewModelScope.launch { repository.ensureSeeded() }
        viewModelScope.launch {
            progress.collect { p ->
                audio.enabled = p.soundEnabled
                wildsEngine.heroMaxHp = p.maxHp
                if (_activeTab.value == GameTab.FORGE && wildsEngine.heroHp < p.maxHp) {
                    wildsEngine.heroHp = p.maxHp
                }
            }
        }
    }

    fun dismissTitle() {
        _showTitle.value = false
        audio.play("enhance")
    }

    fun switchTab(tab: GameTab) {
        _activeTab.value = tab
        if (tab == GameTab.FORGE) {
            wildsEngine.heroHp = progress.value.maxHp
            wildsEngine.defeated = false
            wildsEngine.healCooldown = 0f
            showBanner("Rested at Sunspire Forge • HP Restored!")
        } else if (tab == GameTab.WILDS) {
            wildsEngine.heroMaxHp = progress.value.maxHp
            if (wildsEngine.heroHp <= 0 || wildsEngine.defeated) {
                wildsEngine.loadBiome(_activeBiome.value, progress.value.maxHp, healToFull = true)
            }
        }
    }

    fun returnToForgeFromDefeat() {
        wildsEngine.heroHp = progress.value.maxHp
        wildsEngine.defeated = false
        wildsEngine.healCooldown = 0f
        _activeTab.value = GameTab.FORGE
        showBanner("Recovered at Forge — all ores & XP kept!")
        audio.play("heal")
    }

    fun selectBiome(biome: BiomeType) {
        _activeBiome.value = biome
        if (wildsEngine.defeated || wildsEngine.heroHp <= 0) {
            wildsEngine.loadBiome(biome, progress.value.maxHp, healToFull = true)
        } else {
            wildsEngine.fastTravelTo(biome)
        }
        val events = wildsEngine.drainEvents()
        if (events.isNotEmpty()) handleWildsEvents(events)
        _wildsFrameTick.value += 1
    }

    fun togglePixelArtMode() {
        val next = !_pixelArtMode.value
        _pixelArtMode.value = next
        showBanner(if (next) "Pixel-Art Mode: ON (Crisp Nearest-Neighbor)" else "Pixel-Art Mode: OFF (Smooth Cel)")
    }

    fun toggleSound() {
        viewModelScope.launch { repository.setSoundEnabled(!progress.value.soundEnabled) }
    }

    fun showBanner(message: String) {
        _feedbackBanner.value = message
        viewModelScope.launch {
            delay(2300)
            if (_feedbackBanner.value == message) _feedbackBanner.value = null
        }
    }

    // ---- Wilds Controls & Tick ----
    fun stepWilds(dt: Float) {
        wildsEngine.step(dt, moveX, moveY)
        val events = wildsEngine.drainEvents()
        if (events.isNotEmpty()) handleWildsEvents(events)
        _wildsFrameTick.value += 1
    }

    fun onWildsAttack(isBurst: Boolean = false) {
        wildsEngine.triggerAttack(equippedWeapon, isBurst)
        val events = wildsEngine.drainEvents()
        if (events.isNotEmpty()) handleWildsEvents(events)
    }

    fun onWildsDash() {
        wildsEngine.triggerDash(moveX, moveY)
        val events = wildsEngine.drainEvents()
        if (events.isNotEmpty()) handleWildsEvents(events)
    }

    fun onWildsMine() {
        wildsEngine.triggerMine()
        val events = wildsEngine.drainEvents()
        if (events.isNotEmpty()) handleWildsEvents(events)
    }

    fun onWildsHeal() {
        wildsEngine.triggerHeal()
        val events = wildsEngine.drainEvents()
        if (events.isNotEmpty()) handleWildsEvents(events)
    }

    private fun handleWildsEvents(events: List<WildsEvent>) {
        for (ev in events) {
            when (ev) {
                is WildsEvent.Sfx -> audio.play(ev.name)
                is WildsEvent.OreMined -> {
                    viewModelScope.launch {
                        repository.addMaterial(ev.oreId, ev.qty)
                        repository.awardXpAndGold(ev.xp, 0, isBoss = false)
                    }
                }
                is WildsEvent.ReactionTriggered -> {
                    viewModelScope.launch {
                        val isNew = (discoveredReactions.value[ev.reaction.name] ?: 0) == 0
                        repository.recordReactionDiscovered(ev.reaction.name)
                        if (isNew) {
                            showBanner("CODEX UNLOCKED: ${ev.reaction.displayName}")
                        }
                    }
                }
                is WildsEvent.EnemyDefeated -> {
                    viewModelScope.launch {
                        repository.addMaterial(ev.dropMaterialId, if (ev.type.isBoss) 2 else 1)
                        repository.awardXpAndGold(ev.xp, ev.gold, isBoss = ev.type.isBoss)
                        repository.recordMonsterKill(ev.type.id)
                        if (ev.type == EnemyType.CRIMSON_DRAGON) {
                            showBanner("CRIMSON DRAGON SLAIN! +2 Dragon Scale")
                        }
                    }
                }
                is WildsEvent.BiomeChanged -> {
                    _activeBiome.value = ev.biome
                    showBanner("ENTERING ${ev.biome.displayName.uppercase()} — ${ev.shardLabel}")
                }
                WildsEvent.HeroDefeated -> showBanner("Defeated — ores & XP preserved!")
            }
        }
    }

    // ---- Forge Mini-Game (with Guided First Forge!) ----
    fun selectForgeBlueprint(bp: WeaponBlueprint) {
        _forgeState.update { it.copy(selectedBlueprint = bp) }
    }

    fun selectForgeOre(ore: OreTier) {
        _forgeState.update { it.copy(selectedOre = ore) }
    }

    fun selectForgeCore(el: ElementType) {
        _forgeState.update { it.copy(selectedCore = el) }
    }

    fun canAffordForge(state: ForgeUiState = _forgeState.value): Boolean {
        val core = if (!progress.value.guidedForgeDone && state.selectedCore == ElementType.NONE) ElementType.BURN else state.selectedCore
        val cost = ForgeEngine.forgeCost(state.selectedBlueprint, state.selectedOre, core)
        val mats = materials.value
        val hasOre = (mats[cost.oreId] ?: 0) >= cost.oreQty
        val hasCore = cost.coreId == null || (mats[cost.coreId] ?: 0) >= 1
        return hasOre && hasCore && progress.value.gold >= cost.gold
    }

    fun startForging() {
        val guided = !progress.value.guidedForgeDone
        val st = _forgeState.value
        val chosenCore = if (guided && st.selectedCore == ElementType.NONE) ElementType.BURN else st.selectedCore
        val adjusted = st.copy(selectedCore = chosenCore)
        if (!canAffordForge(adjusted)) {
            showBanner("Need more ore, core, or gold!")
            return
        }
        val cost = ForgeEngine.forgeCost(adjusted.selectedBlueprint, adjusted.selectedOre, chosenCore)
        viewModelScope.launch {
            repository.addMaterial(cost.oreId, -cost.oreQty)
            cost.coreId?.let { repository.addMaterial(it, -1) }
            repository.addGold(-cost.gold)
        }
        audio.play("bellows")
        _forgeState.update {
            it.copy(
                selectedCore = chosenCore,
                phase = ForgePhase.HEAT,
                heatLevel = 0.24f,
                heatLockedInSweet = false,
                strikesDone = 0,
                ringProgress = 0f,
                targetNodeIndex = 0,
                strikeScores = emptyList(),
                lastJudgment = null,
                quenchMarker = 0.12f,
                quenchDir = 1f,
                quenchBonus = 0f,
                revealWeapon = null,
                steamTimer = 0f,
                isGuidedRun = guided,
            )
        }
    }

    fun pumpBellows() {
        audio.play("bellows")
        _forgeState.update {
            it.copy(
                heatLevel = (it.heatLevel + 0.19f).coerceAtMost(1.0f),
                anvilShake = max(it.anvilShake, 3f),
            )
        }
    }

    fun lockHeatAndHammer() {
        val st = _forgeState.value
        val inSweet = st.heatLevel in ForgeEngine.SWEET_MIN..ForgeEngine.SWEET_MAX || st.isGuidedRun
        audio.play(if (inSweet) "hammer_perfect" else "hammer_good")
        _forgeState.update {
            it.copy(
                heatLockedInSweet = inSweet,
                phase = ForgePhase.HAMMER,
                ringProgress = 0.05f,
                targetNodeIndex = Random.nextInt(3),
                strikesDone = 0,
                strikeScores = emptyList(),
            )
        }
    }

    fun strikeAnvil() {
        val st = _forgeState.value
        if (st.phase != ForgePhase.HAMMER) return
        // Guided first forge ensures generous Perfect window for the first 2 strikes!
        val assist = st.isGuidedRun && st.strikesDone < 2
        val judgment = ForgeEngine.judgeRhythmStrike(st.ringProgress, guidedAssist = assist)
        audio.play(
            when (judgment) {
                StrikeJudgment.PERFECT -> "hammer_perfect"
                StrikeJudgment.GOOD -> "hammer_good"
                StrikeJudgment.MISS -> "hammer_miss"
            },
        )
        val scores = st.strikeScores + judgment.score
        val done = st.strikesDone + 1
        val nextPhase = if (done >= ForgeEngine.TOTAL_STRIKES) ForgePhase.QUENCH else ForgePhase.HAMMER
        _forgeState.update {
            it.copy(
                strikesDone = done,
                strikeScores = scores,
                lastJudgment = judgment,
                judgmentTick = it.judgmentTick + 1,
                ringProgress = 0.02f,
                targetNodeIndex = (it.targetNodeIndex + 1 + Random.nextInt(2)) % 3,
                phase = nextPhase,
                hammerSwingTimer = 0.24f,
                anvilShake = when (judgment) {
                    StrikeJudgment.PERFECT -> 13f
                    StrikeJudgment.GOOD -> 8f
                    StrikeJudgment.MISS -> 5f
                },
                forgeSparkTick = it.forgeSparkTick + 1,
            )
        }
    }

    fun quenchBlade() {
        val st = _forgeState.value
        if (st.phase != ForgePhase.QUENCH) return
        val bonus = if (st.isGuidedRun) 15f else ForgeEngine.judgeQuench(st.quenchMarker)
        val rank = progress.value.smithRank
        val quality = ForgeEngine.calculateQuality(st.heatLockedInSweet, st.strikeScores, bonus, smithRank = rank)
        val forged = ForgeEngine.forgeWeapon(
            blueprint = st.selectedBlueprint,
            oreTier = st.selectedOre,
            coreElement = st.selectedCore,
            quality = quality,
            smithRank = rank,
            guidedFirstForge = st.isGuidedRun,
        )
        audio.play("quench")
        viewModelScope.launch {
            val smithXpGain = 35 + quality / 4
            val id = repository.saveNewWeapon(
                weapon = forged,
                equipImmediately = true,
                smithXpGain = smithXpGain,
                markGuidedDone = st.isGuidedRun,
            )
            val saved = forged.copy(id = id)
            wildsEngine.armFirstSwing(saved)
            _forgeState.update {
                it.copy(
                    phase = ForgePhase.REVEAL,
                    quenchBonus = bonus,
                    revealWeapon = saved,
                    steamTimer = 1.4f,
                    anvilShake = 9f,
                    isGuidedRun = false,
                )
            }
            val msg = if (st.isGuidedRun) {
                "Dual-core unlocked! Test Meltburst in Mossgrove!"
            } else {
                "Forged ${saved.rarity.displayName} ${saved.name}! (+$smithXpGain Smith XP)"
            }
            showBanner(msg)
        }
    }

    fun finishForgeReveal() {
        _forgeState.update { it.copy(phase = ForgePhase.SELECT, revealWeapon = null) }
    }

    fun stepForge(dt: Float) {
        val clamped = dt.coerceIn(0f, 0.05f)
        _forgeState.update { st ->
            var nextHeat = st.heatLevel
            var nextRing = st.ringProgress
            var nextQuench = st.quenchMarker
            var nextDir = st.quenchDir
            var nextPhase = st.phase
            var nextStrikes = st.strikesDone
            var nextScores = st.strikeScores
            var nextJudgment = st.lastJudgment
            var nextJudgmentTick = st.judgmentTick

            if (st.phase == ForgePhase.HEAT) {
                nextHeat = (nextHeat - clamped * 0.16f).coerceAtLeast(0.08f)
            } else if (st.phase == ForgePhase.HAMMER) {
                nextRing += clamped * (if (st.isGuidedRun) 0.72f else 0.88f)
                if (nextRing >= 1.32f) {
                    nextRing = 0.02f
                    nextScores = nextScores + StrikeJudgment.MISS.score
                    nextStrikes += 1
                    nextJudgment = StrikeJudgment.MISS
                    nextJudgmentTick += 1
                    if (nextStrikes >= ForgeEngine.TOTAL_STRIKES) nextPhase = ForgePhase.QUENCH
                }
            } else if (st.phase == ForgePhase.QUENCH) {
                nextQuench += clamped * 1.15f * nextDir
                if (nextQuench >= 0.96f) { nextQuench = 0.96f; nextDir = -1f }
                else if (nextQuench <= 0.04f) { nextQuench = 0.04f; nextDir = 1f }
            }

            st.copy(
                heatLevel = nextHeat,
                ringProgress = nextRing,
                quenchMarker = nextQuench,
                quenchDir = nextDir,
                phase = nextPhase,
                strikesDone = nextStrikes,
                strikeScores = nextScores,
                lastJudgment = nextJudgment,
                judgmentTick = nextJudgmentTick,
                hammerSwingTimer = (st.hammerSwingTimer - clamped).coerceAtLeast(0f),
                anvilShake = (st.anvilShake - clamped * 30f).coerceAtLeast(0f),
                steamTimer = (st.steamTimer - clamped).coerceAtLeast(0f),
            )
        }
    }

    // ---- Armory: Equip, Enhance (+0..+10), Infuse Status, Salvage w/ Break Burst ----
    fun equipWeapon(weapon: WeaponData) {
        viewModelScope.launch {
            repository.equipWeapon(weapon.id)
            wildsEngine.armFirstSwing(weapon)
            showBanner("Equipped ${weapon.name} +${weapon.enhanceLevel}")
            audio.play(if (weapon.rarity >= Rarity.LEGENDARY) "first_swing" else "hammer_good")
        }
    }

    fun enhanceWeapon(weapon: WeaponData) {
        if (weapon.enhanceLevel >= ForgeEngine.MAX_ENHANCE_LEVEL) {
            showBanner("Already at MAX +10!")
            return
        }
        val cost = ForgeEngine.enhanceCost(weapon)
        val mats = materials.value
        val hasOre = (mats[cost.oreId] ?: 0) >= cost.oreQty
        val hasBonus = cost.bonusDropId == null || (mats[cost.bonusDropId] ?: 0) >= 1
        val hasGold = progress.value.gold >= cost.gold
        if (!hasOre || !hasBonus || !hasGold) {
            showBanner("Need ${cost.oreQty} ${MaterialCatalog.get(cost.oreId).name} & ${cost.gold}g")
            return
        }
        val upgraded = weapon.copy(enhanceLevel = weapon.enhanceLevel + 1)
        viewModelScope.launch {
            repository.addMaterial(cost.oreId, -cost.oreQty)
            cost.bonusDropId?.let { repository.addMaterial(it, -1) }
            repository.addGold(-cost.gold)
            repository.updateWeapon(upgraded)
            repository.awardSmithXp(20)
            _forgeState.update { it.copy(enhanceSparkTick = it.enhanceSparkTick + 1, anvilShake = 10f) }
            audio.play("enhance")
            showBanner("${upgraded.name} → +${upgraded.enhanceLevel} (${ForgeEngine.auraTierLabel(upgraded.enhanceLevel)})!")
        }
    }

    fun infuseElement(weapon: WeaponData, element: ElementType, toSecondarySlot: Boolean) {
        if (element == ElementType.NONE) return
        val coreId = element.coreMaterialId
        if ((materials.value[coreId] ?: 0) < 1) {
            showBanner("Need 1 ${MaterialCatalog.get(coreId).name}")
            return
        }
        val updated = if (toSecondarySlot) {
            weapon.copy(secondaryStatus = element, secondaryStatusPower = 38 + weapon.oreTier.tier * 8)
        } else {
            weapon.copy(primaryStatus = element, primaryStatusPower = 44 + weapon.oreTier.tier * 8)
        }
        viewModelScope.launch {
            repository.addMaterial(coreId, -1)
            repository.updateWeapon(updated)
            repository.awardSmithXp(15)
            audio.play("enhance")
            showBanner("Infused ${element.displayName} into ${weapon.name}!")
        }
    }

    fun salvageWeapon(weapon: WeaponData) {
        if (weapon.isEquipped || weapons.value.size <= 1) {
            showBanner("Unequip first before salvaging")
            return
        }
        val yield = ForgeEngine.salvageYield(weapon)
        audio.play("salvage_break")
        _salvageBurstTick.value += 1
        viewModelScope.launch {
            delay(360) // Let break shard animation burst cleanly!
            repository.deleteWeapon(weapon.id)
            repository.addGold(yield.gold)
            repository.addMaterial(yield.oreId, yield.oreQty)
            showBanner("Shattered → +${yield.gold}g, +${yield.oreQty} ${MaterialCatalog.get(yield.oreId).name}")
        }
    }
}
