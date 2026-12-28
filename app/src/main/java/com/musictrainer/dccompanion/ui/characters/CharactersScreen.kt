package com.musictrainer.dccompanion.ui.characters

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musictrainer.dccompanion.Character
import com.musictrainer.dccompanion.CharacterTemplate
import com.musictrainer.dccompanion.CharactersViewModel
import com.musictrainer.dccompanion.LoadStatus
import com.musictrainer.dccompanion.PutInPlayResult
import java.util.UUID
import com.musictrainer.dccompanion.ui.components.Banner
import com.musictrainer.dccompanion.ui.components.BigButton
import com.musictrainer.dccompanion.ui.components.LoadProblem
import com.musictrainer.dccompanion.ui.theme.Bad
import com.musictrainer.dccompanion.ui.theme.Brown

/**
 * [templates] is the library content, supplied by the caller (this screen does not know the library ViewModel).
 * [onPutInPlay] re-checks everything when the user picks a sheet and says why it was refused, if it was.
 */
@Composable
fun CharactersScreen(
    vm: CharactersViewModel,
    templates: List<CharacterTemplate>,
    templatesStatus: LoadStatus,
    onRetryTemplates: () -> Unit,
    onPutInPlay: (UUID, String) -> PutInPlayResult,
) {
    var notice by remember { mutableStateOf<String?>(null) }
    val characters = vm.characters
    var editing by remember { mutableStateOf<Character?>(null) }
    var adding by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var pickedTemplate by remember { mutableStateOf<CharacterTemplate?>(null) }
    var deleting by remember { mutableStateOf<Character?>(null) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
            val status = vm.loadStatus
            if (status != LoadStatus.Ready) {
                LoadProblem(
                    status,
                    loadingText = "Chargement des personnages…",
                    failedText = "Impossible de lire les personnages enregistrés. Le fichier est préservé et rien n'est modifié.",
                ) { vm.onRetryLoad() }
                return@Column
            }
            if (vm.saveFailed) {
                Banner("Sauvegarde impossible : les données restent en mémoire.", "Réessayer") { vm.onRetrySave() }
            }
            BigButton("+ Ajouter un personnage", Modifier.fillMaxWidth()) { adding = true }
            if (characters.isEmpty()) {
                Text(
                    "Aucun personnage. Ajoutez-en un pour commencer.",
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
                        onDelete = { deleting = c }
                    )
                }
            }
        }
    }

    if (adding) {
        AddCharacterDialog(
            onManual = { adding = false; creating = true },
            onFromTemplate = { adding = false; picking = true },
            onDismiss = { adding = false }
        )
    }
    if (picking) {
        TemplatePickerDialog(
            pickerStateOf(templatesStatus, templates), vm.templateIdsInPlay, onRetryTemplates,
            onPick = { pickedTemplate = it; picking = false },
            onDismiss = { picking = false }
        )
    }
    pickedTemplate?.let { template ->
        PlayerNameDialog(
            template.name, onDismiss = { pickedTemplate = null },
            onConfirm = { player -> notice = onPutInPlay(template.id, player).message; pickedTemplate = null }
        )
    }
    notice?.let { message ->
        AlertDialog(
            onDismissRequest = { notice = null },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { notice = null }) { Text("OK") } }
        )
    }
    if (creating) {
        CharacterDialog(
            "Nouveau personnage", onDismiss = { creating = false }, initialPlayerName = ""
        ) { name, s, m, c, player ->
            vm.onCharacterAdded(name, s, m, c, player)
            creating = false
        }
    }
    editing?.let { target ->
        CharacterDialog(
            "Modifier le personnage", onDismiss = { editing = null },
            initialName = target.name, initialStrong = target.strong,
            initialSmart = target.smart, initialCute = target.cute, initialPlayerName = target.playerName
        ) { name, s, m, c, player ->
            vm.onCharacterEdited(target.id, name, s, m, c, player)
            editing = null
        }
    }
    deleting?.let { target ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Supprimer ?") },
            text = { Text("Supprimer le personnage « ${target.name} » ?") },
            confirmButton = {
                TextButton(onClick = { vm.onCharacterDeleted(target.id); deleting = null }) {
                    Text("Supprimer", color = Bad)
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Annuler") } }
        )
    }
}
