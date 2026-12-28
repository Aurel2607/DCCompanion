package com.musictrainer.dccompanion.ui.characters

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musictrainer.dccompanion.Character
import com.musictrainer.dccompanion.ui.components.Choice
import com.musictrainer.dccompanion.ui.theme.Brown
import com.musictrainer.dccompanion.ui.theme.Card

/** Assigning an available Chaton: who is the player. Blank = automatic "JoueuseN". */
@Composable
internal fun PlayerNameDialog(chatonName: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var player by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Card,
        title = { Text("Attribuer « $chatonName »") },
        text = { PlayerNameField(player) { player = it } },
        confirmButton = { TextButton(onClick = { onConfirm(player.trim()) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

/** Lists the assigned Chatons that are not in play yet; picking one puts that very Chaton in play (no copy). */
@Composable
internal fun PutInPlayPickerDialog(candidates: List<Character>, onPick: (Character) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Card,
        title = { Text("Mettre un Chaton en jeu") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (candidates.isEmpty()) {
                    Text(
                        "Aucun Chaton attribué n'est disponible pour la partie. Attribuez un Chaton à une joueuse dans l'onglet Chatons.",
                        color = Brown, fontSize = 16.sp
                    )
                }
                candidates.forEach { c ->
                    Choice(
                        "${c.name} (${c.playerName.orEmpty()}) — Costaud ${c.strong} · Malin ${c.smart} · Mignon ${c.cute}",
                        false, Modifier.fillMaxWidth()
                    ) { onPick(c) }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}
