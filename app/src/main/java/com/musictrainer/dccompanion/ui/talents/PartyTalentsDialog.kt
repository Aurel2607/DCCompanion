package com.musictrainer.dccompanion.ui.talents

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musictrainer.dccompanion.Character
import com.musictrainer.dccompanion.talents.TalentCatalogState
import com.musictrainer.dccompanion.talents.partyTalentSections
import com.musictrainer.dccompanion.talents.unavailableMessage
import com.musictrainer.dccompanion.ui.theme.Bad
import com.musictrainer.dccompanion.ui.theme.Brown
import com.musictrainer.dccompanion.ui.theme.Card
import com.musictrainer.dccompanion.ui.theme.Gold
import com.musictrainer.dccompanion.ui.theme.Ink

/**
 * Read-only view of the talents of the Chatons in play, in the order of the Partie screen ([characters] is `vm.inPlay`,
 * like the backpacks view, so it follows the collection live). Each Chaton is a heading followed by one row per talent
 * (initial then acquired, no distinction between them), each with an information icon. Nothing is managed from here.
 *
 * Everything is derived at each composition from the Chatons and the current state of the reference
 * ([partyTalentSections]); nothing is copied or kept, so the lines, the descriptions and the "unavailable" messages are
 * always the current ones. The only state is the talent whose description is open (an identifier), kept by a rotation.
 * Rows are keyed by Chaton id and talent id.
 */
@Composable
internal fun PartyTalentsDialog(characters: List<Character>, catalogState: TalentCatalogState, onDismiss: () -> Unit) {
    val catalog = (catalogState as? TalentCatalogState.Available)?.catalog
    val sections = partyTalentSections(characters, catalog)
    var infoId by rememberSaveable { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Card,
        title = { Text("Talents du groupe") },
        text = {
            if (sections.isEmpty()) {
                Text("Aucun Chaton en jeu : il n'y a aucun talent à afficher.", color = Brown, fontSize = 18.sp)
            } else {
                Column {
                    if (catalog == null) {
                        // Said once for all the rows instead of on each of them.
                        Text(
                            "${catalogState.unavailableMessage.orEmpty()} Les noms des talents ne peuvent pas être affichés.",
                            color = Bad, fontSize = 15.sp, modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                    LazyColumn(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        sections.forEach { section ->
                            item(key = "head-${section.characterId}") {
                                Text(
                                    section.name, color = Brown, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 10.dp).semantics { heading() }
                                )
                            }
                            if (section.initialToFill) {
                                item(key = "todo-${section.characterId}") {
                                    Row(
                                        Modifier.padding(start = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(Modifier.size(10.dp).background(Gold, CircleShape)) // same dot as the Talents button
                                        Text("Talents initiaux à renseigner", color = Ink.copy(alpha = 0.8f), fontSize = 17.sp)
                                    }
                                }
                            }
                            items(section.lines, key = { "talent-${section.characterId}-${it.id}" }) { line ->
                                Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("• ", color = Ink, fontSize = 17.sp)
                                    TalentLabel(line, Modifier.weight(1f), compact = true, showReason = catalog != null)
                                    TalentInfoButton(line) { infoId = line.id }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fermer") } }
    )

    infoId?.let { id -> TalentInfoDialog(id, catalog) { infoId = null } }
}
