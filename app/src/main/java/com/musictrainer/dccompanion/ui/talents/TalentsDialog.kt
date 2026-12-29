package com.musictrainer.dccompanion.ui.talents

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.musictrainer.dccompanion.Character
import com.musictrainer.dccompanion.CharactersViewModel
import com.musictrainer.dccompanion.R
import com.musictrainer.dccompanion.talents.TalentCatalog
import com.musictrainer.dccompanion.talents.TalentCatalogState
import com.musictrainer.dccompanion.talents.TalentCatalogViewModel
import com.musictrainer.dccompanion.talents.TalentDefinition
import com.musictrainer.dccompanion.talents.TalentLine
import com.musictrainer.dccompanion.talents.TalentsDraft
import com.musictrainer.dccompanion.talents.TalentsView
import com.musictrainer.dccompanion.talents.resolveTalentLines
import com.musictrainer.dccompanion.talents.selectableTalents
import com.musictrainer.dccompanion.talents.unavailableMessage
import com.musictrainer.dccompanion.ui.theme.Bad
import com.musictrainer.dccompanion.ui.theme.Brown
import com.musictrainer.dccompanion.ui.theme.Card
import com.musictrainer.dccompanion.ui.theme.Ink

/**
 * The talents window, shown once for the Partie and Chatons tabs while [CharactersViewModel.talentsDraft] is set. The
 * draft lives in the ViewModel, so a rotation keeps the window and the choices made; opening the data folder window
 * from here ([onConfigure]) leaves it untouched underneath. If the Chaton no longer exists, the window is dismissed.
 */
@Composable
internal fun TalentsDialogHost(vm: CharactersViewModel, catalogVm: TalentCatalogViewModel, onConfigure: () -> Unit) {
    val draft = vm.talentsDraft ?: return
    val chaton = vm.characters.firstOrNull { it.id == draft.characterId }
    if (chaton == null) {
        LaunchedEffect(draft) { vm.onTalentsDismissed() }
        return
    }
    TalentsDialog(vm, draft, chaton, catalogVm.state, onConfigure)
}

@Composable
private fun TalentsDialog(vm: CharactersViewModel, draft: TalentsDraft, c: Character, state: TalentCatalogState, onConfigure: () -> Unit) {
    val catalog = (state as? TalentCatalogState.Available)?.catalog
    val view = draft.view

    AlertDialog(
        // Back closes the innermost overlay or sub-view first; a touch outside does nothing, so no choice is lost.
        onDismissRequest = { if (!draft.back()) vm.onTalentsDismissed() },
        properties = DialogProperties(dismissOnClickOutside = false),
        containerColor = Card,
        title = {
            Text(
                when (view) {
                    TalentsView.Main -> "Talents de ${c.name}"
                    is TalentsView.PickInitial -> if (view.slot == 0) "Premier talent initial" else "Second talent initial"
                    TalentsView.PickAcquired -> "Ajouter un talent"
                }
            )
        },
        text = {
            when (view) {
                TalentsView.Main -> MainView(draft, c, state, catalog, onConfigure)
                is TalentsView.PickInitial -> Picker(
                    catalog, state, selectableTalents(catalog ?: EMPTY, c.talents, draft.excludedFor(view.slot))
                ) { draft.choose(view.slot, it) }
                TalentsView.PickAcquired -> Picker(catalog, state, selectableTalents(catalog ?: EMPTY, c.talents)) {
                    vm.onTalentAcquired(it)
                }
            }
        },
        confirmButton = {
            if (view == TalentsView.Main) TextButton(onClick = vm::onTalentsDismissed) { Text("Fermer") }
        },
        dismissButton = {
            if (view != TalentsView.Main) TextButton(onClick = { draft.back() }) { Text("Retour") }
        }
    )

    draft.infoId?.let { id -> InfoDialog(resolveTalentLines(listOf(id), catalog).single(), draft::hideInfo) }
    if (draft.confirmingInitial) {
        val names = listOf(draft.first, draft.second).map { id -> id?.let { catalog?.get(it)?.name ?: it }.orEmpty() }
        AlertDialog(
            onDismissRequest = draft::cancelAttribution,
            containerColor = Card,
            title = { Text("Attribuer les talents initiaux ?") },
            text = {
                Text(
                    "« ${names[0]} » et « ${names[1]} » deviendront les talents initiaux de ${c.name}.\n\n" +
                        "Ils ne pourront plus être modifiés ni supprimés."
                )
            },
            confirmButton = { TextButton(onClick = vm::onInitialTalentsConfirmed) { Text("Confirmer") } },
            dismissButton = { TextButton(onClick = draft::cancelAttribution) { Text("Annuler") } }
        )
    }
    draft.confirmingRemoval?.let { id ->
        val label = catalog?.get(id)?.name ?: id
        AlertDialog(
            onDismissRequest = draft::cancelRemoval,
            containerColor = Card,
            title = { Text("Retirer ce talent ?") },
            text = { Text("« $label » ne fera plus partie des talents acquis de ${c.name}.") },
            confirmButton = { TextButton(onClick = vm::onTalentRemovalConfirmed) { Text("Retirer") } },
            dismissButton = { TextButton(onClick = draft::cancelRemoval) { Text("Annuler") } }
        )
    }
}

private val EMPTY = TalentCatalog(TalentCatalog.SUPPORTED_VERSION, emptyList())

@Composable
private fun Picker(catalog: TalentCatalog?, state: TalentCatalogState, options: List<TalentDefinition>, onPick: (String) -> Unit) {
    if (catalog == null) {
        Text(state.unavailableMessage.orEmpty(), color = Ink, fontSize = 17.sp)
        return
    }
    TalentPickerList(options, { onPick(it.id) })
}

@Composable
private fun MainView(
    draft: TalentsDraft, c: Character, state: TalentCatalogState, catalog: TalentCatalog?, onConfigure: () -> Unit,
) {
    val initial = resolveTalentLines(c.talents.initial, catalog)
    val acquired = resolveTalentLines(c.talents.acquired, catalog)
    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (catalog == null) {
            item(key = "unavailable") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(state.unavailableMessage.orEmpty(), color = Bad, fontSize = 16.sp)
                    Text(
                        "Les talents du Chaton restent consultables et les talents acquis retirables ; " +
                            "l'attribution de nouveaux talents attend le référentiel.",
                        color = Ink, fontSize = 15.sp
                    )
                    TextButton(onClick = onConfigure) { Text("Configurer le dossier") }
                }
            }
        }
        item(key = "initial-title") { SectionTitle("Talents initiaux") }
        if (c.talents.hasInitialTalents) {
            item(key = "initial-note") {
                Text("Ces talents ne peuvent plus être modifiés ni supprimés.", color = Ink, fontSize = 15.sp)
            }
            items(initial.size, key = { "initial-${initial[it].id}" }) { i ->
                TalentRow(initial[i], onInfo = { draft.showInfo(initial[i].id) })
            }
        } else {
            item(key = "initial-todo") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "À renseigner : choisissez deux talents. Une fois attribués, ils ne pourront plus être modifiés ni supprimés.",
                        color = Ink, fontSize = 16.sp
                    )
                    listOf("premier", "second").forEachIndexed { slot, rank ->
                        val chosen = draft.choice(slot)
                        OutlinedButton(
                            onClick = { draft.openPickInitial(slot) }, enabled = catalog != null, modifier = Modifier.fillMaxWidth()
                        ) { Text(chosen?.let { catalog?.get(it)?.name ?: it } ?: "Choisir le $rank talent") }
                    }
                    TextButton(onClick = draft::askAttribution, enabled = catalog != null && draft.canAttribute) {
                        Text("Attribuer ces deux talents")
                    }
                }
            }
        }
        item(key = "acquired-title") { SectionTitle("Talents acquis") }
        if (acquired.isEmpty()) {
            item(key = "acquired-empty") { Text("Aucun talent acquis.", color = Brown, fontSize = 16.sp) }
        }
        items(acquired.size, key = { "acquired-${acquired[it].id}" }) { i ->
            val line = acquired[i]
            TalentRow(line, onInfo = { draft.showInfo(line.id) }) {
                IconButton(onClick = { draft.askRemoval(line.id) }, modifier = Modifier.size(48.dp)) {
                    Image(
                        painterResource(R.drawable.ic_action_delete), "Retirer le talent ${label(line)}",
                        colorFilter = ColorFilter.tint(Bad), modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
        item(key = "acquired-add") {
            TextButton(onClick = draft::openPickAcquired, enabled = catalog != null) { Text("Ajouter un talent") }
        }
        draft.message?.let { message -> item(key = "message") { Text(message, color = Bad, modifier = Modifier.padding(top = 4.dp)) } }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = Brown, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
}

private fun label(line: TalentLine) = when (line) {
    is TalentLine.Defined -> line.definition.name
    is TalentLine.Unresolved -> line.id
}

/** One held talent: its name, or its bare identifier and why it has no definition; an information icon; optional action. */
@Composable
private fun TalentRow(line: TalentLine, onInfo: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            when (line) {
                is TalentLine.Defined -> Text(line.definition.name, color = Brown, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                is TalentLine.Unresolved -> {
                    Text("Identifiant : ${line.id}", color = Ink, fontSize = 17.sp, fontFamily = FontFamily.Monospace)
                    Text(line.reason.message, color = Bad, fontSize = 14.sp)
                }
            }
        }
        IconButton(onClick = onInfo, modifier = Modifier.size(48.dp)) {
            Image(
                painterResource(R.drawable.ic_action_info), "Description du talent ${label(line)}",
                colorFilter = ColorFilter.tint(Brown), modifier = Modifier.size(26.dp)
            )
        }
        trailing()
    }
}

@Composable
private fun InfoDialog(line: TalentLine, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Card,
        text = {
            when (line) {
                is TalentLine.Defined -> TalentDescription(line.definition)
                is TalentLine.Unresolved -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Identifiant : ${line.id}", color = Brown, fontSize = 18.sp, fontFamily = FontFamily.Monospace)
                    Text(line.reason.message, color = Ink, fontSize = 17.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fermer") } }
    )
}
