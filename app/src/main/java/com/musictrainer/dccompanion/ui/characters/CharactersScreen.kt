package com.musictrainer.dccompanion.ui.characters

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musictrainer.dccompanion.Character
import com.musictrainer.dccompanion.CharactersViewModel
import com.musictrainer.dccompanion.LoadStatus
import com.musictrainer.dccompanion.playerKey
import com.musictrainer.dccompanion.ui.components.Banner
import com.musictrainer.dccompanion.ui.components.BigButton
import com.musictrainer.dccompanion.talents.TalentCatalogViewModel
import com.musictrainer.dccompanion.ui.components.GroupBackpackButton
import com.musictrainer.dccompanion.ui.components.GroupTalentsButton
import com.musictrainer.dccompanion.ui.talents.PartyTalentsDialog
import com.musictrainer.dccompanion.ui.components.LoadProblem
import com.musictrainer.dccompanion.ui.theme.Bad
import com.musictrainer.dccompanion.ui.theme.Brown

/**
 * "Partie" screen: only the Chatons in play. "Retirer du jeu" takes a Chaton out of the game without deleting it
 * (it stays assigned, with its points); it can be put back in play later from the picker.
 */
@Composable
fun CharactersScreen(vm: CharactersViewModel, talentsVm: TalentCatalogViewModel) {
    var notice by remember { mutableStateOf<String?>(null) }
    val characters = vm.inPlay
    var editing by remember { mutableStateOf<Character?>(null) }
    var picking by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<Character?>(null) }
    // Seul l'état d'ouverture est conservé à la rotation : la vue est en lecture seule, il n'y a aucune saisie à protéger.
    var groupBackpacks by rememberSaveable { mutableStateOf(false) }
    var groupTalents by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
            val status = vm.loadStatus
            if (status != LoadStatus.Ready) {
                LoadProblem(
                    status,
                    loadingText = "Chargement des Chatons…",
                    failedText = (status as? LoadStatus.Failed)?.message
                        ?: "Impossible de lire les Chatons enregistrés. Le fichier est préservé et rien n'est modifié.",
                ) { vm.onRetryLoad() }
                return@Column
            }
            if (vm.saveFailed) {
                Banner("Sauvegarde impossible : les données restent en mémoire.", "Réessayer") { vm.onRetrySave() }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BigButton("+ Mettre un Chaton en jeu", Modifier.weight(1f)) { picking = true }
                GroupTalentsButton { groupTalents = true }
                GroupBackpackButton { groupBackpacks = true }
            }
            if (characters.isEmpty()) {
                Text(
                    "Aucun Chaton en jeu. Mettez en jeu un Chaton attribué pour commencer.",
                    color = Brown, fontSize = 18.sp, modifier = Modifier.padding(16.dp)
                )
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(if (landscape) 2 else 1),
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(characters.toList(), key = { it.id }) { c ->
                    CharacterCard(
                        c,
                        onHeart = { vm.onHeartChanged(c.id, it) },
                        onFriendship = { vm.onFriendshipChanged(c.id, it) },
                        onEdit = { editing = c },
                        onRemoveFromPlay = { removing = c },
                        onBackpack = { vm.onBackpackOpened(c.id) },
                        onTalents = { vm.onTalentsOpened(c.id) }
                    )
                }
            }
        }
    }

    if (picking) {
        PutInPlayPickerDialog(
            vm.assignedOutOfPlay,
            onPick = { notice = vm.onPutInPlay(it.id).message; picking = false },
            onDismiss = { picking = false }
        )
    }
    // Annuler (ou toucher à côté) ne déclenche aucune mutation ni sauvegarde : seul « Retirer du jeu » appelle le ViewModel.
    removing?.let { target ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Retirer du jeu ?") },
            text = { Text("Retirer « ${target.name} » du jeu ? Ses données sont conservées : vous pourrez le remettre en jeu depuis l'onglet Partie.") },
            confirmButton = {
                TextButton(onClick = { vm.onRemovedFromPlay(target.id); removing = null }) {
                    Text("Retirer du jeu", color = Bad)
                }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Annuler") } }
        )
    }
    notice?.let { message ->
        AlertDialog(
            onDismissRequest = { notice = null },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { notice = null }) { Text("OK") } }
        )
    }
    if (groupBackpacks) PartyBackpacksDialog(characters, onDismiss = { groupBackpacks = false })
    // Same Chatons, same order as the backpacks; the reference is read live from its own state.
    if (groupTalents) PartyTalentsDialog(characters, talentsVm.state, onDismiss = { groupTalents = false })
    editing?.let { target ->
        CharacterDialog(
            "Modifier le Chaton", onDismiss = { editing = null },
            initialName = target.name, initialStrong = target.strong,
            initialSmart = target.smart, initialCute = target.cute, initialPlayerName = target.playerName
        ) { name, s, m, c, player, _, _ ->
            val taken = player.isNotBlank() &&
                vm.characters.any { it.id != target.id && it.playerName?.let(::playerKey) == playerKey(player) }
            if (taken) notice = "Modification refusée : une joueuse ne peut être associée qu'à un seul Chaton."
            else vm.onCharacterEdited(target.id, name, s, m, c, player)
            editing = null
        }
    }
}
