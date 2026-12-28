package com.musictrainer.dccompanion.ui.characters

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musictrainer.dccompanion.Character
import com.musictrainer.dccompanion.CharactersViewModel
import com.musictrainer.dccompanion.LoadStatus
import com.musictrainer.dccompanion.ui.components.BigButton
import com.musictrainer.dccompanion.ui.theme.Bad
import com.musictrainer.dccompanion.ui.theme.Brown

@Composable
fun CharactersScreen(vm: CharactersViewModel) {
    val characters = vm.characters
    var editing by remember { mutableStateOf<Character?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Character?>(null) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
            val status = vm.loadStatus
            if (status != LoadStatus.Ready) {
                LoadProblem(status) { vm.onRetryLoad() }
                return@Column
            }
            if (vm.saveFailed) {
                Banner("Sauvegarde impossible : les données restent en mémoire.", "Réessayer") { vm.onRetrySave() }
            }
            BigButton("+ Ajouter un personnage", Modifier.fillMaxWidth()) { creating = true }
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

    if (creating) {
        CharacterDialog(null, onDismiss = { creating = false }) { name, s, m, c ->
            vm.onCharacterAdded(name, s, m, c)
            creating = false
        }
    }
    editing?.let { target ->
        CharacterDialog(target, onDismiss = { editing = null }) { name, s, m, c ->
            vm.onCharacterEdited(target.id, name, s, m, c)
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

@Composable
private fun LoadProblem(status: LoadStatus, onRetry: () -> Unit) {
    when (status) {
        LoadStatus.Loading -> Text(
            "Chargement des personnages…", color = Brown, fontSize = 18.sp, modifier = Modifier.padding(16.dp)
        )
        is LoadStatus.Failed -> Banner(
            "Impossible de lire les personnages enregistrés. Le fichier est préservé et rien n'est modifié.",
            "Réessayer", onRetry
        )
        LoadStatus.Ready -> Unit
    }
}

@Composable
private fun Banner(message: String, action: String, onAction: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).background(Bad, RoundedCornerShape(10.dp)).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(message, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
        TextButton(onClick = onAction) { Text(action, color = Color.White, fontWeight = FontWeight.Bold) }
    }
}
