package com.musictrainer.dccompanion.ui.chatons

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musictrainer.dccompanion.Character
import com.musictrainer.dccompanion.CharactersViewModel
import com.musictrainer.dccompanion.LoadStatus
import com.musictrainer.dccompanion.R
import com.musictrainer.dccompanion.ui.components.CardAction
import com.musictrainer.dccompanion.playerKey
import com.musictrainer.dccompanion.ui.characters.CharacterDialog
import com.musictrainer.dccompanion.ui.characters.PlayerNameDialog
import com.musictrainer.dccompanion.ui.components.Banner
import com.musictrainer.dccompanion.ui.components.BigButton
import com.musictrainer.dccompanion.ui.components.CardActions
import com.musictrainer.dccompanion.ui.components.deleteAction
import com.musictrainer.dccompanion.ui.components.LoadProblem
import com.musictrainer.dccompanion.ui.components.QualitiesRow
import com.musictrainer.dccompanion.ui.components.StatValue
import com.musictrainer.dccompanion.ui.theme.Bad
import com.musictrainer.dccompanion.ui.theme.Brown
import com.musictrainer.dccompanion.ui.theme.Card
import com.musictrainer.dccompanion.ui.theme.Gold
import com.musictrainer.dccompanion.ui.theme.Ink

/**
 * "Chatons" screen: every Chaton, in two sections. "Disponibles" = no player yet (can be assigned, edited, deleted);
 * "Attribués" = associated with a player, whether in play or not (flagged "EN JEU" when in play); one that is
 * not in play can be unassigned (back to available, data kept).
 * Creating a Chaton makes it available; assigning it to a player is a separate action.
 */
@Composable
fun ChatonsScreen(vm: CharactersViewModel) {
    var notice by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Character?>(null) }
    var assigning by remember { mutableStateOf<Character?>(null) }
    var deleting by remember { mutableStateOf<Character?>(null) }
    var unassigning by remember { mutableStateOf<Character?>(null) }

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
            BigButton("+ Créer un Chaton", Modifier.fillMaxWidth()) { creating = true }
            val available = vm.available
            val assigned = vm.assigned
            if (available.isEmpty() && assigned.isEmpty()) {
                Text(
                    "Aucun Chaton. Créez-en un, puis attribuez-le à une joueuse pour le mettre en jeu.",
                    color = Brown, fontSize = 18.sp, modifier = Modifier.padding(16.dp)
                )
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(if (landscape) 2 else 1),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "header-available", span = { GridItemSpan(maxLineSpan) }) { SectionHeader("Disponibles", available.size) }
                items(available, key = { it.id.toString() }) { c ->
                    ChatonCard(c, onEdit = { editing = c }, onDelete = { deleting = c }, onAssign = { assigning = c }, onUnassign = {})
                }
                item(key = "header-assigned", span = { GridItemSpan(maxLineSpan) }) { SectionHeader("Attribués", assigned.size) }
                items(assigned, key = { it.id.toString() }) { c ->
                    ChatonCard(c, onEdit = { editing = c }, onDelete = {}, onAssign = {}, onUnassign = { unassigning = c })
                }
            }
        }
    }

    if (creating) {
        CharacterDialog("Nouveau Chaton", onDismiss = { creating = false }) { name, s, m, c, _ ->
            vm.onCharacterCreated(name, s, m, c)
            creating = false
        }
    }
    editing?.let { target ->
        CharacterDialog(
            "Modifier le Chaton", onDismiss = { editing = null },
            initialName = target.name, initialStrong = target.strong,
            initialSmart = target.smart, initialCute = target.cute,
            initialPlayerName = target.playerName // null (available) hides the player field
        ) { name, s, m, c, player ->
            val taken = player.isNotBlank() &&
                vm.characters.any { it.id != target.id && it.playerName?.let { p -> playerKey(p) } == playerKey(player) }
            if (taken) notice = "Modification refusée : une joueuse ne peut être associée qu'à un seul Chaton."
            else vm.onCharacterEdited(target.id, name, s, m, c, player)
            editing = null
        }
    }
    assigning?.let { target ->
        PlayerNameDialog(
            target.name, onDismiss = { assigning = null },
            onConfirm = { player -> notice = vm.onCharacterAssigned(target.id, player).message; assigning = null }
        )
    }
    notice?.let { message ->
        AlertDialog(
            onDismissRequest = { notice = null },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { notice = null }) { Text("OK") } }
        )
    }
    // Annuler (ou toucher à côté) ne déclenche aucune mutation ni sauvegarde.
    unassigning?.let { target ->
        AlertDialog(
            onDismissRequest = { unassigning = null },
            title = { Text("Désattribuer ?") },
            text = {
                Text(
                    "Désattribuer « ${target.name} » ? Il redevient disponible et ses données sont conservées ; " +
                        "la joueuse « ${target.playerName.orEmpty()} » n'est plus associée à ce Chaton."
                )
            },
            confirmButton = {
                TextButton(onClick = { notice = vm.onCharacterUnassigned(target.id).message; unassigning = null }) {
                    Text("Désattribuer", color = Bad)
                }
            },
            dismissButton = { TextButton(onClick = { unassigning = null }) { Text("Annuler") } }
        )
    }
    deleting?.let { target ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Supprimer ?") },
            text = { Text("Supprimer le Chaton « ${target.name} » ?") },
            confirmButton = {
                TextButton(onClick = { vm.onCharacterDeleted(target.id); deleting = null }) { Text("Supprimer", color = Bad) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Annuler") } }
        )
    }
}

@Composable
private fun SectionHeader(title: String, count: Int) {
    Text("$title ($count)", color = Brown, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
}

/**
 * Same visual language as the Partie card (header, Qualities, points). Available: Modifier, Attribuer (link) and
 * Supprimer, all as icons in the header. Assigned: Modifier, plus the "unlink" icon (Désattribuer) when not in play (no deletion); "EN JEU" badge when in play.
 */
@Composable
private fun ChatonCard(c: Character, onEdit: () -> Unit, onDelete: () -> Unit, onAssign: () -> Unit, onUnassign: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(Card, RoundedCornerShape(14.dp))
            .border(2.dp, Brown, RoundedCornerShape(14.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Le nom (poids) cède la place au badge et aux boutons, mesurés en premier ; noms longs tronqués après 2 lignes.
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Brown)) { append(c.name) }
                    c.playerName?.let {
                        withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = Ink.copy(alpha = 0.6f))) { append(" ($it)") }
                    }
                },
                fontSize = 20.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
            )
            if (c.isInPlay) {
                Box(
                    Modifier.padding(horizontal = 4.dp)
                        .background(Gold, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("EN JEU", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            when {
                // Disponible : Modifier, Attribuer (link), Supprimer (poubelle).
                c.isAvailable -> CardActions(
                    c.name, onEdit,
                    CardAction(R.drawable.ic_action_link, "Attribuer ${c.name} à une joueuse", Brown, onClick = onAssign),
                    deleteAction(c.name, onClick = onDelete)
                )
                // Attribué : jamais de poubelle. En jeu, la désattribution n'est pas autorisée (il faut d'abord retirer
                // le Chaton du jeu) : même icône, désactivée et grisée.
                else -> CardActions(
                    c.name, onEdit,
                    CardAction(
                        R.drawable.ic_action_unlink, "Désattribuer ${c.name}", Brown,
                        enabled = !c.isInPlay, onClick = onUnassign
                    )
                )
            }
        }
        QualitiesRow(c.strong, c.smart, c.cute, Ink, 24.sp, 28.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            // Points actuels / maximum, en lecture seule : ce sont les données conservées (jamais réinitialisées ici).
            StatValue(true, Bad, "${c.heart}/${c.heartMax}", "Points de cœur : ${c.heart} sur ${c.heartMax}", Brown, 14.sp, 18.dp)
            StatValue(
                false, Gold, "${c.friendship}/${c.friendshipMax}", "Points d'amitié : ${c.friendship} sur ${c.friendshipMax}",
                Brown, 14.sp, 18.dp
            )
        }
    }
}
