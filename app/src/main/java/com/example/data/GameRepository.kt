package com.example.data

import com.example.game.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class GameRepository(private val dao: GameDao) {

    val weapons: Flow<List<WeaponData>> = dao.observeWeapons().map { list ->
        list.map { it.toDomain() }
    }

    val materials: Flow<Map<String, Int>> = dao.observeMaterials().map { list ->
        list.associate { it.materialId to it.quantity }
    }

    val progress: Flow<PlayerProgressData> = dao.observeProgress().map { entity ->
        entity?.toDomain() ?: PlayerProgressData()
    }

    val bestiary: Flow<Map<String, Int>> = dao.observeBestiary().map { list ->
        list.associate { it.monsterId to it.timesDefeated }
    }

    val discoveredReactions: Flow<Map<String, Int>> = dao.observeDiscoveredReactions().map { list ->
        list.associate { it.reactionId to it.triggerCount }
    }

    suspend fun ensureSeeded() {
        if (dao.getProgress() == null) {
            dao.upsertProgress(
                PlayerProgressEntity(
                    id = 1,
                    level = 1,
                    xp = 0,
                    gold = 260,
                    maxHp = 200,
                    totalForged = 2,
                    bossesDefeated = 0,
                    soundEnabled = true,
                    smithXp = 0,
                    guidedForgeDone = false,
                    lastForgedWeaponId = 0L,
                ),
            )
            // Generous starter materials so players can test forging, enhancing & reactions immediately
            val starters = mapOf(
                "iron_ore" to 16,
                "sun_copper" to 10,
                "frost_quartz" to 6,
                "emberite" to 4,
                "mythril_core" to 2,
                "ember_core" to 3,
                "frost_core" to 3,
                "volt_core" to 2,
                "venom_core" to 2,
                "blood_core" to 2,
                "zombie_essence" to 2,
                "crystal_shard" to 1,
            )
            starters.forEach { (id, qty) ->
                dao.upsertMaterial(MaterialStackEntity(id, qty))
            }
        }
        if (dao.weaponCount() == 0) {
            val starterId = dao.insertWeapon(
                WeaponEntity(
                    name = "Sun Copper Ember Blade",
                    blueprint = WeaponBlueprint.BLADE.name,
                    oreTier = OreTier.SUN_COPPER.name,
                    rarity = Rarity.RARE.name,
                    forgeQuality = 78,
                    baseAttack = 44,
                    critChance = 0.16f,
                    enhanceLevel = 1,
                    primaryStatus = ElementType.BURN.name,
                    primaryStatusPower = 54,
                    secondaryStatus = ElementType.FREEZE.name,
                    secondaryStatusPower = 42,
                    modifier = WeaponModifier.CATALYST.name,
                    isEquipped = true,
                    createdAt = System.currentTimeMillis(),
                ),
            )
            dao.insertWeapon(
                WeaponEntity(
                    name = "Iron Hammer of the Bastion",
                    blueprint = WeaponBlueprint.WAR_HAMMER.name,
                    oreTier = OreTier.IRON.name,
                    rarity = Rarity.COMMON.name,
                    forgeQuality = 62,
                    baseAttack = 36,
                    critChance = 0.08f,
                    enhanceLevel = 0,
                    primaryStatus = ElementType.NONE.name,
                    primaryStatusPower = 0,
                    secondaryStatus = ElementType.NONE.name,
                    secondaryStatusPower = 0,
                    modifier = WeaponModifier.NONE.name,
                    isEquipped = false,
                    createdAt = System.currentTimeMillis() - 1000L,
                ),
            )
            val p = dao.getProgress()?.toDomain() ?: PlayerProgressData()
            dao.upsertProgress(PlayerProgressEntity.fromDomain(p.copy(lastForgedWeaponId = starterId)))
        }
    }

    suspend fun addMaterial(materialId: String, delta: Int) {
        val current = dao.getMaterialQty(materialId) ?: 0
        val next = (current + delta).coerceAtLeast(0)
        dao.upsertMaterial(MaterialStackEntity(materialId, next))
    }

    suspend fun saveNewWeapon(
        weapon: WeaponData,
        equipImmediately: Boolean = true,
        smithXpGain: Int = 35,
        markGuidedDone: Boolean = false,
    ): Long {
        if (equipImmediately) dao.unequipAll()
        val id = dao.insertWeapon(WeaponEntity.fromDomain(weapon.copy(isEquipped = equipImmediately)))
        val p = dao.getProgress()?.toDomain() ?: PlayerProgressData()
        dao.upsertProgress(
            PlayerProgressEntity.fromDomain(
                p.copy(
                    totalForged = p.totalForged + 1,
                    smithXp = p.smithXp + smithXpGain,
                    guidedForgeDone = p.guidedForgeDone || markGuidedDone,
                    lastForgedWeaponId = id,
                ),
            ),
        )
        return id
    }

    suspend fun awardSmithXp(delta: Int) {
        val p = dao.getProgress()?.toDomain() ?: PlayerProgressData()
        dao.upsertProgress(PlayerProgressEntity.fromDomain(p.copy(smithXp = p.smithXp + delta)))
    }

    suspend fun equipWeapon(weaponId: Long) {
        dao.unequipAll()
        dao.equipById(weaponId)
    }

    suspend fun updateWeapon(weapon: WeaponData) {
        dao.updateWeapon(WeaponEntity.fromDomain(weapon))
    }

    suspend fun deleteWeapon(weaponId: Long) {
        dao.deleteWeaponById(weaponId)
    }

    suspend fun addGold(delta: Int) {
        val p = dao.getProgress()?.toDomain() ?: PlayerProgressData()
        dao.upsertProgress(PlayerProgressEntity.fromDomain(p.copy(gold = (p.gold + delta).coerceAtLeast(0))))
    }

    suspend fun awardXpAndGold(xpDelta: Int, goldDelta: Int, isBoss: Boolean = false) {
        var p = dao.getProgress()?.toDomain() ?: PlayerProgressData()
        var xp = p.xp + xpDelta
        var level = p.level
        var maxHp = p.maxHp
        while (xp >= 80 + level * 45) {
            xp -= 80 + level * 45
            level += 1
            maxHp += 20
        }
        p = p.copy(
            level = level,
            xp = xp,
            gold = (p.gold + goldDelta).coerceAtLeast(0),
            maxHp = maxHp,
            bossesDefeated = p.bossesDefeated + if (isBoss) 1 else 0,
        )
        dao.upsertProgress(PlayerProgressEntity.fromDomain(p))
    }

    suspend fun recordMonsterKill(monsterId: String) {
        val current = dao.getMonsterKills(monsterId) ?: 0
        dao.upsertBestiary(BestiaryEntryEntity(monsterId, current + 1))
    }

    suspend fun recordReactionDiscovered(reactionId: String) {
        val current = dao.getReactionCount(reactionId) ?: 0
        dao.upsertDiscoveredReaction(DiscoveredReactionEntity(reactionId, current + 1))
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        val p = dao.getProgress()?.toDomain() ?: PlayerProgressData()
        dao.upsertProgress(PlayerProgressEntity.fromDomain(p.copy(soundEnabled = enabled)))
    }
}
