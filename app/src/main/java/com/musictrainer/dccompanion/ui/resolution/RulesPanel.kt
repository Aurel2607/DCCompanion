package com.musictrainer.dccompanion.ui.resolution

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musictrainer.dccompanion.ui.components.Panel
import com.musictrainer.dccompanion.ui.theme.Ink

private val rulesActions = listOf(
    "Un dé ≤ Qualité = 1 succès.",
    "Triple : événement positif, même en cas d'échec.",
    "Avantages et désavantages ne se cumulent pas et s'annulent.",
    "Action de groupe : majorité de réussites.",
    "Talent pertinent : avantage.",
    "Objet utile : relancer un dé.",
)
private val rulesHeart = listOf(
    "Maximum : Costaud + Malin.",
    "Repos au repas de midi : +1.",
    "Nuit de sommeil : +1.",
    "Soin : +1 avec un test de Malin réussi, une tentative par demi-journée.",
    "À zéro : hors-jeu temporairement, jamais de mort.",
)
private val rulesFriendship = listOf(
    "Maximum : Mignon.",
    "Dépenser 1 point : +1 succès pour soi ou un compagnon (total plafonné à 4).",
    "Dépenser 1 point : rendre 1 Point de cœur à un compagnon.",
    "Récupération : nuit paisible en bonne compagnie, soirée agréable entre amis ou spectacle partagé.",
)

private val THREE_COLUMNS_MIN_WIDTH = 640.dp
private val TWO_COLUMNS_MIN_WIDTH = 520.dp

@Composable
private fun RuleSection(title: String, items: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        items.forEach { Text("• $it", color = Ink, fontSize = 14.sp) }
    }
}

/** Layout adapts to the width actually available: three columns, then two, then a single stacked column. */
@Composable
internal fun RulesPanel() {
    Panel("Règles essentielles") {
        BoxWithConstraints {
            if (maxWidth >= THREE_COLUMNS_MIN_WIDTH) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(Modifier.weight(1f)) { RuleSection("Actions", rulesActions) }
                    Column(Modifier.weight(1f)) { RuleSection("Points de cœur", rulesHeart) }
                    Column(Modifier.weight(1f)) { RuleSection("Points d'amitié", rulesFriendship) }
                }
            } else if (maxWidth >= TWO_COLUMNS_MIN_WIDTH) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(Modifier.weight(1f)) { RuleSection("Actions", rulesActions) }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        RuleSection("Points de cœur", rulesHeart)
                        RuleSection("Points d'amitié", rulesFriendship)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RuleSection("Actions", rulesActions)
                    RuleSection("Points de cœur", rulesHeart)
                    RuleSection("Points d'amitié", rulesFriendship)
                }
            }
        }
    }
}
