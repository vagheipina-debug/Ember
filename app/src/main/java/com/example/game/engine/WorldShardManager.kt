package com.example.game.engine

import com.example.game.model.BiomeType
import com.example.game.model.EnemyType
import com.example.game.model.OreTier

/**
 * Metadata and deterministic blueprint for a single continuous World Shard (chunk).
 */
data class WorldShardDef(
    val index: Int,
    val startX: Float,
    val endX: Float,
    val biome: BiomeType,
    val label: String,
    val oreSpawns: List<ShardOreSpawn>,
    val enemySpawns: List<ShardEnemySpawn>,
) {
    val hasBoss: Boolean get() = enemySpawns.any { it.type.isBoss }
}

data class ShardOreSpawn(
    val uid: Int,
    val oreTier: OreTier,
    val x: Float,
    val yNorm: Float,
)

data class ShardEnemySpawn(
    val uid: Int,
    val type: EnemyType,
    val x: Float,
    val yNorm: Float,
    val patrolMinX: Float,
    val patrolMaxX: Float,
)

/**
 * Continuous 9000f open-world divided into 6 × 1500f World Shards across 3 biomes.
 * Only the player's current shard and its immediate neighbors are kept active in memory.
 */
object WorldShardRegistry {
    const val SHARD_WIDTH = 1500f
    const val SHARD_COUNT = 6
    const val WORLD_WIDTH = SHARD_WIDTH * SHARD_COUNT // 9000f continuous map

    val SHARDS: List<WorldShardDef> = listOf(
        // Shard 0: Mossgrove Outskirts (0..1500)
        WorldShardDef(
            index = 0,
            startX = 0f,
            endX = 1500f,
            biome = BiomeType.MOSSGROVE,
            label = "Mossgrove Outskirts",
            oreSpawns = listOf(
                ShardOreSpawn(101, OreTier.IRON, 460f, 0.67f),
                ShardOreSpawn(102, OreTier.IRON, 980f, 0.82f),
                ShardOreSpawn(103, OreTier.SUN_COPPER, 1340f, 0.69f),
            ),
            enemySpawns = listOf(
                ShardEnemySpawn(1001, EnemyType.ASH_ZOMBIE, 660f, 0.73f, 520f, 880f),
                ShardEnemySpawn(1002, EnemyType.FOREST_SLIME, 920f, 0.82f, 780f, 1120f),
                ShardEnemySpawn(1003, EnemyType.ASH_ZOMBIE, 1240f, 0.71f, 1080f, 1440f),
            ),
        ),
        // Shard 1: Mossgrove Courtyard (1500..3000)
        WorldShardDef(
            index = 1,
            startX = 1500f,
            endX = 3000f,
            biome = BiomeType.MOSSGROVE,
            label = "Sunken Courtyard",
            oreSpawns = listOf(
                ShardOreSpawn(201, OreTier.IRON, 1780f, 0.80f),
                ShardOreSpawn(202, OreTier.SUN_COPPER, 2420f, 0.68f),
            ),
            enemySpawns = listOf(
                ShardEnemySpawn(2001, EnemyType.ASH_ZOMBIE, 1740f, 0.72f, 1560f, 1980f),
                ShardEnemySpawn(2002, EnemyType.FOREST_SLIME, 2120f, 0.82f, 1960f, 2320f),
                ShardEnemySpawn(2003, EnemyType.MOSS_KNIGHT, 2580f, 0.74f, 2340f, 2860f),
            ),
        ),
        // Shard 2: Crystal Caverns Tunnel (3000..4500)
        WorldShardDef(
            index = 2,
            startX = 3000f,
            endX = 4500f,
            biome = BiomeType.CRYSTAL_CAVERNS,
            label = "Frost Tunnel",
            oreSpawns = listOf(
                ShardOreSpawn(301, OreTier.FROST_QUARTZ, 3380f, 0.68f),
                ShardOreSpawn(302, OreTier.SUN_COPPER, 3920f, 0.83f),
                ShardOreSpawn(303, OreTier.FROST_QUARTZ, 4340f, 0.70f),
            ),
            enemySpawns = listOf(
                ShardEnemySpawn(3001, EnemyType.CAVE_ZOMBIE, 3440f, 0.74f, 3160f, 3720f),
                ShardEnemySpawn(3002, EnemyType.SHOCK_BEETLE, 3900f, 0.80f, 3680f, 4120f),
                ShardEnemySpawn(3003, EnemyType.CAVE_ZOMBIE, 4240f, 0.70f, 4050f, 4440f),
            ),
        ),
        // Shard 3: Crystal Glacier Hall (4500..6000)
        WorldShardDef(
            index = 3,
            startX = 4500f,
            endX = 6000f,
            biome = BiomeType.CRYSTAL_CAVERNS,
            label = "Glacier Hall",
            oreSpawns = listOf(
                ShardOreSpawn(401, OreTier.FROST_QUARTZ, 4880f, 0.81f),
                ShardOreSpawn(402, OreTier.FROST_QUARTZ, 5580f, 0.68f),
            ),
            enemySpawns = listOf(
                ShardEnemySpawn(4001, EnemyType.SHOCK_BEETLE, 4820f, 0.76f, 4600f, 5120f),
                ShardEnemySpawn(4002, EnemyType.ICE_GOLEM, 5520f, 0.73f, 5240f, 5860f),
            ),
        ),
        // Shard 4: Obsidian Ash Ridge (6000..7500)
        WorldShardDef(
            index = 4,
            startX = 6000f,
            endX = 7500f,
            biome = BiomeType.OBSIDIAN_CALDERA,
            label = "Ash Ridge",
            oreSpawns = listOf(
                ShardOreSpawn(501, OreTier.EMBERITE, 6360f, 0.68f),
                ShardOreSpawn(502, OreTier.EMBERITE, 6920f, 0.83f),
                ShardOreSpawn(503, OreTier.MYTHRIL, 7380f, 0.69f),
            ),
            enemySpawns = listOf(
                ShardEnemySpawn(5001, EnemyType.MAGMA_HOUND, 6460f, 0.74f, 6160f, 6760f),
                ShardEnemySpawn(5002, EnemyType.MAGMA_HOUND, 7040f, 0.80f, 6780f, 7360f),
            ),
        ),
        // Shard 5: Obsidian Dragon Roost (7500..9000)
        WorldShardDef(
            index = 5,
            startX = 7500f,
            endX = 9000f,
            biome = BiomeType.OBSIDIAN_CALDERA,
            label = "Dragon Roost",
            oreSpawns = listOf(
                ShardOreSpawn(601, OreTier.EMBERITE, 7820f, 0.82f),
                ShardOreSpawn(602, OreTier.MYTHRIL, 8680f, 0.68f),
            ),
            enemySpawns = listOf(
                ShardEnemySpawn(6001, EnemyType.CRIMSON_DRAGON, 8340f, 0.69f, 7820f, 8860f),
            ),
        ),
    )

    fun shardIndexAt(worldX: Float): Int {
        return (worldX / SHARD_WIDTH).toInt().coerceIn(0, SHARD_COUNT - 1)
    }

    fun shardAt(worldX: Float): WorldShardDef = SHARDS[shardIndexAt(worldX)]

    fun biomeAt(worldX: Float): BiomeType = shardAt(worldX).biome

    fun fastTravelX(biome: BiomeType): Float = when (biome) {
        BiomeType.MOSSGROVE -> 240f
        BiomeType.CRYSTAL_CAVERNS -> 3240f
        BiomeType.OBSIDIAN_CALDERA -> 7720f // Drops right outside the Crimson Dragon roost for quick boss testing!
    }
}
