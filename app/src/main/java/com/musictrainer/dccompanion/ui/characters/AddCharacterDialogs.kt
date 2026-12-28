package com.musictrainer.dccompanion.ui.characters

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musictrainer.dccompanion.CharacterTemplate
import com.musictrainer.dccompanion.ui.components.BigButton
import com.musictrainer.dccompanion.ui.components.Choice
import com.musictrainer.dccompanion.ui.theme.Brown
import com.musictrainer.dccompanion.ui.theme.Card
import com.musictrainer.dccompanion.ui.theme.Idle
import java.util.UUID

/** First step of adding a character: manual creation or choice of a library template. */
@Composable
internal fun AddCharacterDialog(onManual: () -> Unit, onFromTemplate: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Card,
        title = { Text("Ajouter un personnage") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BigButton("Créer manuellement", Modifier.fillMaxWidth(), onClick = onManual)
                BigButton("Choisir une fiche de la bibliothèque", Modifier.fillMaxWidth(), onClick = onFromTemplate)
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

/** Lists library templates; those already in play are shown as unavailable. */
@Composable
internal fun TemplatePickerDialog(
    templates: List<CharacterTemplate>,
    inPlayIds: Set<UUID>,
    onPick: (CharacterTemplate) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Card,
        title = { Text("Choisir une fiche") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (templates.isEmpty()) {
                    Text("Aucune fiche dans la bibliothèque.", color = Brown, fontSize = 16.sp)
                }
                templates.forEach { t ->
                    val label = "${t.name} — Costaud ${t.strong} · Malin ${t.smart} · Mignon ${t.cute}"
                    if (t.id in inPlayIds) {
                        Box(
                            Modifier.fillMaxWidth().heightIn(min = 52.dp)
                                .background(Idle, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "$label (en jeu, indisponible)", color = Brown.copy(alpha = 0.6f), fontSize = 15.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        Choice(label, false, Modifier.fillMaxWidth()) { onPick(t) }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}
