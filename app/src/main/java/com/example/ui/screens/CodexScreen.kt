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
    progress: PlayerProgressData,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepSlate)
            .padding(top = 56.dp, start = 14.dp, end = 14.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Left: Status Reaction Matrix + Core Effects
        Column(
            modifier = Modifier
                .weight(0.50f)
                .fillMaxHeight()
                .background(PanelSurface, RoundedCornerShape(18.dp))
                .border(2.5.dp, InkBlack, RoundedCornerShape(18.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("STATUS REACTION ENGINE", style = MaterialTheme.typography.titleMedium, color = EmberGold)
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(StatusReaction.entries) { reaction ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(InkBlack.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .border(2.dp, reaction.color, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(reaction.displayName, style = MaterialTheme.typography.titleSmall, color = reaction.color)
                            Text(
                                "${reaction.first.shortName} + ${reaction.second.shortName} • ×${reaction.bonusDamageMult}",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmCream,
                            )
                        }
                        Text(reaction.summary, style = MaterialTheme.typography.bodySmall, color = SoftStone)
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

        // Right: Bestiary & Player Milestones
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
                Text("BESTIARY", style = MaterialTheme.typography.titleMedium, color = EmberGold)
                Text(
                    "Forged: ${progress.totalForged} • Bosses: ${progress.bossesDefeated}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SoftStone,
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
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
