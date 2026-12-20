package com.example.game.engine

import com.example.game.model.*

data class ActiveStatusEffect(
    val element: ElementType,
    var remainingTime: Float,
    var stacks: Int,
    var tickTimer: Float,
    val sourcePower: Int,
)

data class StatusTickEvent(
    val element: ElementType,
    val damage: Int,
    val isRupture: Boolean = false,
    val interrupted: Boolean = false,
)

data class StatusApplicationResult(
    val triggeredStatus: ElementType? = null,
    val reaction: StatusReaction? = null,
    val reactionDamage: Int = 0,
    val interruptAttack: Boolean = false,
)

class EntityStatusContainer {
    val buildup: MutableMap<ElementType, Float> = mutableMapOf()
    val active: MutableMap<ElementType, ActiveStatusEffect> = mutableMapOf()
    var defenseShredTimer: Float = 0f

    fun clear() {
        buildup.clear()
        active.clear()
        defenseShredTimer = 0f
    }

    fun speedMultiplier(): Float = if (active.containsKey(ElementType.FREEZE)) 0.6f else 1f

    fun defenseMultiplier(): Float {
        var mult = 1f
        if (active.containsKey(ElementType.BURN)) mult -= 0.15f
        if (defenseShredTimer > 0f) mult -= 0.30f
        return mult.coerceAtLeast(0.45f)
    }

    fun activeElements(): List<ElementType> = active.keys.toList()
}

/**
 * Deterministic elemental status engine handling proc buildup, DoT ticks,
 * freeze slows, shock interrupts, bleed ruptures, WeaponModifier hooks,
 * and dual-element reactions.
 */
object StatusEngine {

    private const val PROC_THRESHOLD = 100f
    private const val DEFAULT_DURATION = 5.5f
    private const val BURN_TICK_INTERVAL = 0.8f
    private const val VENOM_TICK_INTERVAL = 0.9f
    private const val SHOCK_TICK_INTERVAL = 1.15f

    fun findReaction(a: ElementType, b: ElementType): StatusReaction? {
        if (a == ElementType.NONE || b == ElementType.NONE || a == b) return null
        return StatusReaction.entries.firstOrNull {
            (it.first == a && it.second == b) || (it.first == b && it.second == a)
        }
    }

    fun elementalHitMultiplier(element: ElementType, enemyType: EnemyType): Float {
        if (element == ElementType.NONE) return 1f
        return when (element) {
            enemyType.weakness -> 1.35f
            enemyType.resistance -> 0.72f
            else -> 1.0f
        }
    }

    fun applyWeaponStatuses(
        container: EntityStatusContainer,
        weapon: WeaponData,
        enemyType: EnemyType,
        buildupMultiplier: Float = 1f,
    ): List<StatusApplicationResult> {
        val results = mutableListOf<StatusApplicationResult>()
        val durationMult = if (weapon.modifier == WeaponModifier.LINGERING) 1.4f else 1f
        val reactionMult = if (weapon.modifier == WeaponModifier.CATALYST) 1.35f else 1f

        if (weapon.modifier == WeaponModifier.SUNDER) {
            container.defenseShredTimer = container.defenseShredTimer.coerceAtLeast(4.0f)
        }

        if (weapon.primaryStatus != ElementType.NONE) {
            applyElement(
                container = container,
                element = weapon.primaryStatus,
                power = weapon.effectivePrimaryPower,
                enemyType = enemyType,
                weaponAtk = weapon.effectiveAttack,
                buildupMultiplier = buildupMultiplier,
                durationMultiplier = durationMult,
                reactionDamageMultiplier = reactionMult,
            )?.let { results.add(it) }
        }
        if (weapon.secondaryStatus != ElementType.NONE) {
            applyElement(
                container = container,
                element = weapon.secondaryStatus,
                power = weapon.effectiveSecondaryPower,
                enemyType = enemyType,
                weaponAtk = weapon.effectiveAttack,
                buildupMultiplier = buildupMultiplier,
                durationMultiplier = durationMult,
                reactionDamageMultiplier = reactionMult,
            )?.let { results.add(it) }
        }
        return results
    }

    fun applyElement(
        container: EntityStatusContainer,
        element: ElementType,
        power: Int,
        enemyType: EnemyType,
        weaponAtk: Int,
        buildupMultiplier: Float = 1f,
        durationMultiplier: Float = 1f,
        reactionDamageMultiplier: Float = 1f,
    ): StatusApplicationResult? {
        if (element == ElementType.NONE || power <= 0) return null

        val resistFactor = when (element) {
            enemyType.weakness -> 1.45f
            enemyType.resistance -> 0.6f
            else -> 1.0f
        }
        val current = (container.buildup[element] ?: 0f) + power * resistFactor * buildupMultiplier
        if (current < PROC_THRESHOLD) {
            container.buildup[element] = current
            return null
        }

        container.buildup[element] = 0f

        for (existingElement in container.active.keys.toList()) {
            val reaction = findReaction(existingElement, element)
            if (reaction != null) {
                container.active.remove(existingElement)
                if (reaction == StatusReaction.SUPERCONDUCT) {
                    container.defenseShredTimer = 6.0f * durationMultiplier
                }
                val bonusDamage = (weaponAtk * reaction.bonusDamageMult * reactionDamageMultiplier)
                    .toInt()
                    .coerceAtLeast(18)
                return StatusApplicationResult(
                    triggeredStatus = element,
                    reaction = reaction,
                    reactionDamage = bonusDamage,
                    interruptAttack = reaction == StatusReaction.BLAST_BLOOM || element == ElementType.SHOCK,
                )
            }
        }

        val existing = container.active[element]
        val nextStacks = when (element) {
            ElementType.VENOM -> ((existing?.stacks ?: 0) + 1).coerceAtMost(5)
            ElementType.BLEED -> ((existing?.stacks ?: 0) + 1).coerceAtMost(3)
            else -> 1
        }
        val tickInterval = when (element) {
            ElementType.BURN -> BURN_TICK_INTERVAL
            ElementType.VENOM -> VENOM_TICK_INTERVAL
            ElementType.SHOCK -> SHOCK_TICK_INTERVAL
            else -> 999f
        }
        container.active[element] = ActiveStatusEffect(
            element = element,
            remainingTime = DEFAULT_DURATION * durationMultiplier,
            stacks = nextStacks,
            tickTimer = tickInterval,
            sourcePower = (weaponAtk + power) / 2,
        )

        return StatusApplicationResult(
            triggeredStatus = element,
            interruptAttack = element == ElementType.SHOCK,
        )
    }

    fun tick(container: EntityStatusContainer, dt: Float): List<StatusTickEvent> {
        if (container.defenseShredTimer > 0f) {
            container.defenseShredTimer = (container.defenseShredTimer - dt).coerceAtLeast(0f)
        }
        if (container.active.isEmpty()) return emptyList()

        val events = mutableListOf<StatusTickEvent>()
        val expired = mutableListOf<ElementType>()

        for ((element, effect) in container.active) {
            effect.remainingTime -= dt
            when (element) {
                ElementType.BURN -> {
                    effect.tickTimer -= dt
                    if (effect.tickTimer <= 0f) {
                        effect.tickTimer += BURN_TICK_INTERVAL
                        val dmg = (effect.sourcePower * 0.28f).toInt().coerceAtLeast(6)
                        events.add(StatusTickEvent(ElementType.BURN, dmg))
                    }
                }
                ElementType.VENOM -> {
                    effect.tickTimer -= dt
                    if (effect.tickTimer <= 0f) {
                        effect.tickTimer += VENOM_TICK_INTERVAL
                        val dmg = (effect.sourcePower * 0.16f * effect.stacks).toInt().coerceAtLeast(5)
                        events.add(StatusTickEvent(ElementType.VENOM, dmg))
                    }
                }
                ElementType.SHOCK -> {
                    effect.tickTimer -= dt
                    if (effect.tickTimer <= 0f) {
                        effect.tickTimer += SHOCK_TICK_INTERVAL
                        val dmg = (effect.sourcePower * 0.24f).toInt().coerceAtLeast(7)
                        events.add(StatusTickEvent(ElementType.SHOCK, dmg, interrupted = true))
                    }
                }
                ElementType.BLEED -> {
                    if (effect.stacks >= 3) {
                        val dmg = (effect.sourcePower * 1.45f).toInt().coerceAtLeast(24)
                        events.add(StatusTickEvent(ElementType.BLEED, dmg, isRupture = true))
                        expired.add(element)
                    }
                }
                ElementType.FREEZE, ElementType.NONE -> Unit
            }

            if (effect.remainingTime <= 0f && !expired.contains(element)) {
                expired.add(element)
            }
        }

        for (el in expired) {
            container.active.remove(el)
        }
        return events
    }

    fun calculateFinalHitDamage(
        weapon: WeaponData,
        enemyType: EnemyType,
        container: EntityStatusContainer,
        comboStep: Int,
        isCrit: Boolean,
        isBurst: Boolean = false,
    ): Int {
        val comboMult = when (comboStep) {
            2 -> 1.18f
            3 -> 1.45f
            else -> 1.0f
        }
        val burstMult = if (isBurst) 2.35f else 1.0f
        val critMult = if (isCrit) 1.65f else 1.0f
        val primaryMult = elementalHitMultiplier(weapon.primaryStatus, enemyType)
        val defMult = container.defenseMultiplier()
        val raw = weapon.effectiveAttack * comboMult * burstMult * critMult * primaryMult / defMult
        return raw.toInt().coerceAtLeast(4)
    }
}
