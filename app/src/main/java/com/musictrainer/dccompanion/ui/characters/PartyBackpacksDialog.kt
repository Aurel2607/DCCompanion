package com.musictrainer.dccompanion.ui.characters

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musictrainer.dccompanion.Character
import com.musictrainer.dccompanion.ui.theme.Brown
import com.musictrainer.dccompanion.ui.theme.Card
import com.musictrainer.dccompanion.ui.theme.Ink

/**
 * Read-only view of the backpacks of the Chatons in play, in the order of the Partie screen ([characters] is
 * `vm.inPlay`, so it follows the collection live). Each Chaton is a heading (its name, then the name of its container),
 * followed by one row per object, or "Sac vide". No occupancy counter and no editing here.
 *
 * Everything is one flat lazy list, with one item per object: even a single backpack with a very large number of
 * objects only composes the rows on screen. Keys are built from the Chaton id and the position, so duplicate objects
 * are fine.
 */
@Composable
internal fun PartyBackpacksDialog(characters: List<Character>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Card,
        title = { Text("Inventaire du groupe") },
        text = {
            if (characters.isEmpty()) {
                Text("Aucun Chaton en jeu : il n'y a aucun sac à afficher.", color = Brown, fontSize = 18.sp)
            } else {
                LazyColumn(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    characters.forEach { c ->
                        item(key = "head-${c.id}") {
                            Text(
                                buildAnnotatedString {
                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Brown)) { append(c.name) }
                                    withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = Ink.copy(alpha = 0.7f))) {
                                        append(" — ${c.backpack.name}")
                                    }
                                },
                                fontSize = 20.sp,
                                modifier = Modifier.padding(top = 10.dp).semantics { heading() }
                            )
                        }
                        if (c.backpack.items.isEmpty()) {
                            item(key = "empty-${c.id}") {
                                Text("Sac vide", color = Ink.copy(alpha = 0.6f), fontSize = 17.sp, modifier = Modifier.padding(start = 12.dp))
                            }
                        } else {
                            itemsIndexed(c.backpack.items, key = { index, _ -> "item-${c.id}-$index" }) { _, text ->
                                Text("• $text", color = Ink, fontSize = 17.sp, modifier = Modifier.padding(start = 12.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fermer") } }
    )
}
