package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.game.model.*

@Entity(tableName = "weapons")
data class WeaponEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val blueprint: String,
    val oreTier: String,
    val rarity: String,
    val forgeQuality: Int,
    val baseAttack: Int,
    val critChance: Float,
    val enhanceLevel: Int,
    val primaryStatus: String,
    val primaryStatusPower: Int,
    val secondaryStatus: String,
    val secondaryStatusPower: Int,
    val modifier: String = WeaponModifier.NONE.name,
    val isEquipped: Boolean,
    val createdAt: Long,
) {
    fun toDomain(): WeaponData = WeaponData(
        id = id,
        name = name,
        blueprint = runCatching { WeaponBlueprint.valueOf(blueprint) }.getOrDefault(WeaponBlueprint.BLADE),
        oreTier = runCatching { OreTier.valueOf(oreTier) }.getOrDefault(OreTier.IRON),
        rarity = runCatching { Rarity.valueOf(rarity) }.getOrDefault(Rarity.COMMON),
        forgeQuality = forgeQuality,
        baseAttack = baseAttack,
        critChance = critChance,
        enhanceLevel = enhanceLevel,
        primaryStatus = runCatching { ElementType.valueOf(primaryStatus) }.getOrDefault(ElementType.NONE),
        primaryStatusPower = primaryStatusPower,
        secondaryStatus = runCatching { ElementType.valueOf(secondaryStatus) }.getOrDefault(ElementType.NONE),
        secondaryStatusPower = secondaryStatusPower,
        modifier = runCatching { WeaponModifier.valueOf(modifier) }.getOrDefault(WeaponModifier.NONE),
        isEquipped = isEquipped,
        createdAt = createdAt,
    )

    companion object {
        fun fromDomain(w: WeaponData): WeaponEntity = WeaponEntity(
            id = w.id,
            name = w.name,
            blueprint = w.blueprint.name,
            oreTier = w.oreTier.name,
            rarity = w.rarity.name,
            forgeQuality = w.forgeQuality,
            baseAttack = w.baseAttack,
            critChance = w.critChance,
            enhanceLevel = w.enhanceLevel,
            primaryStatus = w.primaryStatus.name,
            primaryStatusPower = w.primaryStatusPower,
            secondaryStatus = w.secondaryStatus.name,
            secondaryStatusPower = w.secondaryStatusPower,
            modifier = w.modifier.name,
            isEquipped = w.isEquipped,
            createdAt = w.createdAt,
        )
    }
}

@Entity(tableName = "materials")
data class MaterialStackEntity(
    @PrimaryKey val materialId: String,
    val quantity: Int,
)

@Entity(tableName = "player_progress")
data class PlayerProgressEntity(
    @PrimaryKey val id: Int = 1,
    val level: Int,
    val xp: Int,
    val gold: Int,
    val maxHp: Int,
    val totalForged: Int,
    val bossesDefeated: Int,
    val soundEnabled: Boolean,
    val smithXp: Int = 0,
    val guidedForgeDone: Boolean = false,
    val lastForgedWeaponId: Long = 0L,
) {
    fun toDomain(): PlayerProgressData = PlayerProgressData(
        level = level,
        xp = xp,
        gold = gold,
        maxHp = maxHp,
        totalForged = totalForged,
        bossesDefeated = bossesDefeated,
        soundEnabled = soundEnabled,
        smithXp = smithXp,
        guidedForgeDone = guidedForgeDone,
        lastForgedWeaponId = lastForgedWeaponId,
    )

    companion object {
        fun fromDomain(p: PlayerProgressData): PlayerProgressEntity = PlayerProgressEntity(
            id = 1,
            level = p.level,
            xp = p.xp,
            gold = p.gold,
            maxHp = p.maxHp,
            totalForged = p.totalForged,
            bossesDefeated = p.bossesDefeated,
            soundEnabled = p.soundEnabled,
            smithXp = p.smithXp,
            guidedForgeDone = p.guidedForgeDone,
            lastForgedWeaponId = p.lastForgedWeaponId,
        )
    }
}

@Entity(tableName = "bestiary")
data class BestiaryEntryEntity(
    @PrimaryKey val monsterId: String,
    val timesDefeated: Int,
) {
    fun toDomain(): BestiaryEntryData = BestiaryEntryData(monsterId, timesDefeated)
}

@Entity(tableName = "discovered_reactions")
data class DiscoveredReactionEntity(
    @PrimaryKey val reactionId: String,
    val triggerCount: Int,
)
