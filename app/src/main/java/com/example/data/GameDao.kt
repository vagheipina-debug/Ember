package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
    @Query("SELECT * FROM weapons ORDER BY isEquipped DESC, createdAt DESC")
    fun observeWeapons(): Flow<List<WeaponEntity>>

    @Query("SELECT COUNT(*) FROM weapons")
    suspend fun weaponCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWeapon(weapon: WeaponEntity): Long

    @Update
    suspend fun updateWeapon(weapon: WeaponEntity)

    @Query("DELETE FROM weapons WHERE id = :id")
    suspend fun deleteWeaponById(id: Long)

    @Query("UPDATE weapons SET isEquipped = 0")
    suspend fun unequipAll()

    @Query("UPDATE weapons SET isEquipped = 1 WHERE id = :id")
    suspend fun equipById(id: Long)

    @Query("SELECT * FROM materials")
    fun observeMaterials(): Flow<List<MaterialStackEntity>>

    @Query("SELECT quantity FROM materials WHERE materialId = :materialId")
    suspend fun getMaterialQty(materialId: String): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMaterial(entity: MaterialStackEntity)

    @Query("SELECT * FROM player_progress WHERE id = 1")
    fun observeProgress(): Flow<PlayerProgressEntity?>

    @Query("SELECT * FROM player_progress WHERE id = 1")
    suspend fun getProgress(): PlayerProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(progress: PlayerProgressEntity)

    @Query("SELECT * FROM bestiary")
    fun observeBestiary(): Flow<List<BestiaryEntryEntity>>

    @Query("SELECT timesDefeated FROM bestiary WHERE monsterId = :monsterId")
    suspend fun getMonsterKills(monsterId: String): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBestiary(entry: BestiaryEntryEntity)

    @Query("SELECT * FROM discovered_reactions")
    fun observeDiscoveredReactions(): Flow<List<DiscoveredReactionEntity>>

    @Query("SELECT triggerCount FROM discovered_reactions WHERE reactionId = :reactionId")
    suspend fun getReactionCount(reactionId: String): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDiscoveredReaction(entity: DiscoveredReactionEntity)
}
