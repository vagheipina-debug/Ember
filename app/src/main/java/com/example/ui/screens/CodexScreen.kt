package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.game.model.*
import com.example.ui.theme.*

@Composable
fun CodexScreen(
    materials: Map<String, Int>,
    bestiary: Map<String, Int>,
    discoveredReactions: Map<String, Int>,
    progress: PlayerProgressData,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepSlate)
            .padding(top = 56.dp, start = 14.dp, end = 14.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Left: Reaction Discovery Matrix (unlock by triggering!) + Materials Pouch
        Column(
            modifier = Modifier
                .weight(0.50f)
                .fillMaxHeight()
                .background(PanelSurface, RoundedCornerShape(18.dp))
                .border(2.5.dp, InkBlack, RoundedCornerShape(18.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val foundCount = StatusReaction.entries.count { (discoveredReactions[it.name] ?: 0) > 0 }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("REACTIONS DISCOVERED", style = MaterialTheme.typography.titleMedium, color = EmberGold)
                Text("$foundCount / ${StatusReaction.entries.size}", style = MaterialTheme.typography.labelLarge, color = AdventureCerulean)
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(StatusReaction.entries) { reaction ->
                    val count = discoveredReactions[reaction.name] ?: 0
                    val unlocked = count > 0
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(InkBlack.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .border(2.dp, if (unlocked) reaction.color else MutedSlate.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (unlocked) reaction.displayName else "??? (Undiscovered)",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (unlocked) reaction.color else MutedSlate,
                            )
                            Text(
                                text = if (unlocked) "${reaction.first.shortName}+${reaction.second.shortName} • ×$count" else "${reaction.first.shortName}+${reaction.second.shortName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (unlocked) WarmCream else MutedSlate,
                            )
                        }
                        Text(
                            text = if (unlocked) reaction.summary else "Combine ${reaction.first.displayName} & ${reaction.second.displayName} in combat to unlock!",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftStone,
                        )
                    }
                }
                item {
                    Spacer(Modifier.height(4.dp))
                    Text("MATERIALS POUCH", style = MaterialTheme.typography.titleSmall, color = AdventureCerulean)
                }
                items(MaterialCatalog.ALL) { mat ->
                    val qty = materials[mat.id] ?: 0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(InkBlack.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(10.dp).background(mat.color, RoundedCornerShape(3.dp)))
                            Text(mat.name, style = MaterialTheme.typography.bodySmall, color = WarmCream)
                        }
                        Text("x$qty", style = MaterialTheme.typography.labelSmall, color = if (qty > 0) EmeraldVitality else MutedSlate)
                    }
                }
            }
        }

        // Right: Bestiary, Smith Rank & Biome Lore
        Column(
            modifier = Modifier
                .weight(0.50f)
                .fillMaxHeight()
                .background(PanelSurface, RoundedCornerShape(18.dp))
                .border(2.5.dp, InkBlack, RoundedCornerShape(18.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("BESTIARY & LORE", style = MaterialTheme.typography.titleMedium, color = EmberGold)
                Text(
                    "Smith R${progress.smithRank} • Bosses: ${progress.bossesDefeated}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SoftStone,
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(BiomeType.entries) { biome ->
                    val boss = EnemyType.entries.firstOrNull { it.biome == biome && it.isBoss }
                    val bossDefeated = boss != null && (bestiary[boss.id] ?: 0) > 0
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(InkBlack.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .border(1.5.dp, if (bossDefeated) biome.accentColor else MutedSlate.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = if (bossDefeated) "${biome.displayName} (CLEARED)" else biome.displayName,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (bossDefeated) biome.accentColor else WarmCream,
                        )
                        Text(
                            text = if (bossDefeated) biome.lore else "Defeat ${biome.bossLabel} to unlock biome lore.",
                            style = MaterialTheme.typography.labelSmall,
                            color = SoftStone,
                        )
                    }
                }
                items(EnemyType.entries) { enemy ->
                    val kills = bestiary[enemy.id] ?: 0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(InkBlack.copy(alpha = 0.38f), RoundedCornerShape(12.dp))
                            .border(2.dp, if (enemy.isBoss) ForgeRed else InkBlack, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = enemy.displayName + if (enemy.isBoss) " (BOSS)" else "",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (enemy.isBoss) ForgeRed else WarmCream,
                            )
                            Text(
                                text = "${enemy.biome.displayName} • Weak: ${enemy.weakness.shortName} • Drop: ${MaterialCatalog.get(enemy.dropMaterialId).name}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftStone,
                            )
                        }
                        Text("×$kills", style = MaterialTheme.typography.titleSmall, color = EmberGold)
                    }
                }
            }
        }
    }
}
