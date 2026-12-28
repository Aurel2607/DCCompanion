package com.musictrainer.dccompanion.ui.library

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musictrainer.dccompanion.CharacterTemplate
import com.musictrainer.dccompanion.CharacterTemplatesViewModel
import com.musictrainer.dccompanion.DeleteResult
import java.util.UUID
import com.musictrainer.dccompanion.LoadStatus
import com.musictrainer.dccompanion.TemplatesInPlay
import com.musictrainer.dccompanion.ui.characters.CharacterDialog
import com.musictrainer.dccompanion.ui.components.Banner
import com.musictrainer.dccompanion.ui.components.BigButton
import com.musictrainer.dccompanion.ui.components.LoadProblem
import com.musictrainer.dccompanion.ui.components.StatValue
import com.musictrainer.dccompanion.ui.theme.Bad
import com.musictrainer.dccompanion.ui.theme.Brown
import com.musictrainer.dccompanion.ui.theme.Card
import com.musictrainer.dccompanion.ui.theme.Gold
import com.musictrainer.dccompanion.ui.theme.Ink

/**
 * Two distinct pieces of group information are supplied by the caller:
 *  - [inPlay]: templates used by the current in-memory group, only for the "EN JEU" badge;
 *  - [deletable]: the same information but [TemplatesInPlay.Unknown] unless the group is confirmed on disk,
 *    which alone decides whether the delete button is enabled.
 * [onDelete] re-checks everything at click time.
 */
@Composable
fun LibraryScreen(
    vm: CharacterTemplatesViewModel,
    inPlay: TemplatesInPlay,
    deletable: TemplatesInPlay,
    onDelete: (UUID) -> DeleteResult,
) {
    var notice by remember { mutableStateOf<String?>(null) }
    val templates = vm.templates
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<CharacterTemplate?>(null) }
    var deleting by remember { mutableStateOf<CharacterTemplate?>(null) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
            val status = vm.loadStatus
            if (status != LoadStatus.Ready) {
                LoadProblem(
                    status,
                    loadingText = "Chargement de la bibliothèque…",
                    failedText = "Impossible de lire la bibliothèque enregistrée. Le fichier est préservé et rien n'est modifié.",
                ) { vm.onRetryLoad() }
                return@Column
            }
            if (vm.saveFailed) {
                Banner("Sauvegarde impossible : les données restent en mémoire.", "Réessayer") { vm.onRetrySave() }
            }
            BigButton("+ Ajouter une fiche", Modifier.fillMaxWidth()) { creating = true }
            if (templates.isEmpty()) {
                Text(
                    "Aucune fiche. Créez-en une pour la réutiliser dans le suivi des personnages.",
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
                items(templates.toList(), key = { it.id.toString() }) { t ->
                    TemplateCard(
                        t, inPlay = inPlay is TemplatesInPlay.Known && t.id in inPlay.ids,
                        canDelete = inPlay.allowsDeletionOf(t.id) && deletable.allowsDeletionOf(t.id),
                        onEdit = { editing = t }, onDelete = { deleting = t }
                    )
                }
            }
        }
    }

    if (creating) {
        CharacterDialog("Nouvelle fiche", onDismiss = { creating = false }) { name, s, m, c, _ ->
            vm.onTemplateAdded(name, s, m, c)
            creating = false
        }
    }
    editing?.let { target ->
        CharacterDialog(
            "Modifier la fiche", onDismiss = { editing = null },
            initialName = target.name, initialStrong = target.strong,
            initialSmart = target.smart, initialCute = target.cute
        ) { name, s, m, c, _ ->
            vm.onTemplateEdited(target.id, name, s, m, c)
            editing = null
        }
    }
    notice?.let { message ->
        AlertDialog(
            onDismissRequest = { notice = null },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { notice = null }) { Text("OK") } }
        )
    }
    deleting?.let { target ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Supprimer ?") },
            text = { Text("Supprimer la fiche « ${target.name} » ?") },
            confirmButton = {
                TextButton(onClick = { notice = onDelete(target.id).message; deleting = null }) {
                    Text("Supprimer", color = Bad)
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Annuler") } }
        )
    }
}

@Composable
private fun TemplateCard(
    t: CharacterTemplate, inPlay: Boolean, canDelete: Boolean, onEdit: () -> Unit, onDelete: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().background(Card, RoundedCornerShape(14.dp))
            .border(2.dp, Brown, RoundedCornerShape(14.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Même en-tête que CharacterCard : le nom (poids) cède la place au badge et aux boutons,
            // qui sont mesurés en premier ; les noms longs sont tronqués après 2 lignes.
            Text(
                t.name, color = Brown, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
            )
            if (inPlay) {
                Box(
                    Modifier.padding(horizontal = 4.dp)
                        .background(Gold, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("EN JEU", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            TextButton(onClick = onEdit) { Text("Modifier", color = Brown) }
            TextButton(onClick = onDelete, enabled = canDelete) { Text("Supprimer", color = if (canDelete) Bad else Brown) }
        }
        Text("Costaud ${t.strong}  ·  Malin ${t.smart}  ·  Mignon ${t.cute}", color = Ink, fontSize = 15.sp)
        // Maximums : mêmes icônes et couleurs que les compteurs du suivi.
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            StatValue(
                true, Bad, "${t.heartMax}", "Cœur max ${t.heartMax}", Brown, 14.sp, 18.dp
            )
            StatValue(
                false, Gold, "${t.friendshipMax}", "Amitié max ${t.friendshipMax}", Brown, 14.sp, 18.dp
            )
        }
        // Fiche en jeu : le badge « EN JEU » et le bouton Supprimer désactivé suffisent (pas de message,
        // pour garder la même hauteur de carte). Le message d'indisponibilité ne concerne que les fiches hors jeu.
        if (!inPlay && !canDelete) {
            Text(
                "Suppression impossible pour l'instant : le groupe de personnages est indisponible ou sa sauvegarde n'est pas confirmée.",
                color = Brown, fontSize = 14.sp
            )
        }
    }
}
