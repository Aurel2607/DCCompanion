package com.musictrainer.dccompanion.ui.characters

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.musictrainer.dccompanion.Backpack
import com.musictrainer.dccompanion.BackpackDraft
import com.musictrainer.dccompanion.CharactersViewModel
import com.musictrainer.dccompanion.R
import com.musictrainer.dccompanion.ui.theme.Bad
import com.musictrainer.dccompanion.ui.theme.Brown
import com.musictrainer.dccompanion.ui.theme.Card
import kotlinx.coroutines.launch

/**
 * The backpack dialog, shown once for both tabs (Partie and Chatons) while [CharactersViewModel.backpackDraft] is
 * set. The draft lives in the ViewModel, so a rotation keeps both the dialog and what was typed. If the Chaton no longer
 * exists, the dialog is dismissed.
 */
@Composable
internal fun BackpackDialogHost(vm: CharactersViewModel) {
    val draft = vm.backpackDraft ?: return
    val chaton = vm.characters.firstOrNull { it.id == draft.characterId }
    if (chaton == null) {
        LaunchedEffect(draft) { vm.onBackpackDismissed() }
        return
    }
    BackpackDialog(chaton.name, draft, onSave = vm::onBackpackSaved, onDismiss = vm::onBackpackDismissed)
}

/**
 * Edits [draft], which lives only in this dialog's owner: nothing reaches the manager before "Enregistrer", which
 * sends name, capacity and the whole content at once, including an object typed in "Nouvel objet" but not yet added
 * ([onSave] closes the dialog on Done/Unchanged; any other result keeps dialog and draft and shows the reason in
 * [BackpackDraft.error]). "Annuler" (or Back) throws the draft away; a touch outside does nothing, so a long draft is
 * not lost by accident.
 *
 * The objects are a lazy list: only the visible rows exist, whatever the capacity. Name and capacity scroll with the
 * list, so the keyboard never hides a field that cannot be scrolled to.
 */
@Composable
private fun BackpackDialog(chatonName: String, draft: BackpackDraft, onSave: () -> Unit, onDismiss: () -> Unit) {
    val listState = rememberLazyListState()
    val newItemFocus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val filled = draft.filled
    val capacity = draft.capacity
    val over = draft.isOverCapacity

    fun addNewItem() {
        if (!draft.addNewItem()) return
        scope.launch {
            listState.animateScrollToItem(draft.items.size + 1) // header (0), the objects, then the "new object" row
            runCatching { newItemFocus.requestFocus() } // keeps the keyboard open for the next object
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false),
        containerColor = Card,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Sac de $chatonName", Modifier.weight(1f))
                Text(
                    "$filled/${capacity ?: "–"}",
                    color = if (over) Bad else Brown, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = "$filled objets sur une capacité de ${capacity ?: "inconnue"}"
                    }
                )
            }
        },
        text = {
            Column {
                LazyColumn(Modifier.weight(1f, fill = false), state = listState, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item(key = "header") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                draft.name, { draft.name = it; draft.changed() }, Modifier.fillMaxWidth(),
                                label = { Text("Nom du contenant") }, singleLine = true
                            )
                            CapacityField(draft.capacityText, { draft.capacityText = it; draft.changed() }, Modifier.fillMaxWidth())
                        }
                    }
                    itemsIndexed(draft.items, key = { _, item -> item.key }) { index, item ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                item.text, { item.text = it.replace('\n', ' '); draft.changed() }, Modifier.weight(1f),
                                label = { Text("Objet ${index + 1}") }, maxLines = 6
                            )
                            IconButton(onClick = { draft.remove(item) }, modifier = Modifier.size(56.dp)) {
                                Image(
                                    painterResource(R.drawable.ic_action_delete), "Supprimer l'objet ${index + 1}",
                                    colorFilter = ColorFilter.tint(Bad), modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                    item(key = "new") {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (draft.items.isEmpty() && draft.newItem.isBlank()) {
                                Text("Sac vide", color = Brown, modifier = Modifier.padding(top = 4.dp))
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    draft.newItem, { draft.newItem = it.replace('\n', ' '); draft.changed() },
                                    Modifier.weight(1f).focusRequester(newItemFocus),
                                    label = { Text("Nouvel objet") }, maxLines = 6,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { addNewItem() })
                                )
                                TextButton(onClick = { addNewItem() }, enabled = draft.newItem.isNotBlank()) { Text("Ajouter") }
                            }
                        }
                    }
                }
                val error = draft.error
                if (over && error == null) {
                    Text("Trop d'objets pour cette capacité.", color = Bad, modifier = Modifier.padding(top = 6.dp))
                }
                error?.let { Text(it, color = Bad, modifier = Modifier.padding(top = 6.dp)) }
            }
        },
        confirmButton = { TextButton(onClick = onSave) { Text("Enregistrer") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

/** True for a text that is a strictly positive integer. */
internal fun isValidCapacityText(text: String) = text.toIntOrNull()?.let(Backpack::isValidCapacity) == true

/** Capacity as a numeric text (digits only, so it can be cleared while typing); flagged when not a positive integer. */
@Composable
internal fun CapacityField(text: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val invalid = !isValidCapacityText(text)
    OutlinedTextField(
        text, { v -> if (v.length <= 9 && v.all(Char::isDigit)) onChange(v) }, modifier,
        label = { Text("Capacité") }, singleLine = true, isError = invalid,
        supportingText = if (invalid) ({ Text("Nombre entier strictement positif") }) else null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
    )
}
