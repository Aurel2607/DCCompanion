package com.musictrainer.dccompanion.ui.talents

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musictrainer.dccompanion.R
import com.musictrainer.dccompanion.talents.RootUnavailableReason
import com.musictrainer.dccompanion.talents.TalentCatalogState
import com.musictrainer.dccompanion.talents.TalentCatalogViewModel
import com.musictrainer.dccompanion.talents.TalentDefinition
import com.musictrainer.dccompanion.ui.components.BigButton
import com.musictrainer.dccompanion.ui.components.Panel
import com.musictrainer.dccompanion.ui.theme.Brown
import com.musictrainer.dccompanion.ui.theme.Card
import com.musictrainer.dccompanion.ui.theme.Ink

/**
 * The talents reference (read-only): a scrolling list of name and description. The refresh icon is always available
 * (also with a valid catalog); when the catalog cannot be shown, the panel says why and offers to retry or to open the
 * data folder configuration ([onOpenDataRoot], the window shared with the folder icon).
 */
@Composable
fun TalentsScreen(vm: TalentCatalogViewModel, onOpenDataRoot: () -> Unit) {
    val state = vm.state
    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val count = (state as? TalentCatalogState.Available)?.catalog?.talents?.size
            Text(
                if (count == null) "Talents" else "Talents ($count)",
                color = Brown, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)
            )
            IconButton(onClick = vm::onRefresh, enabled = !vm.isLoading, modifier = Modifier.size(56.dp)) {
                Image(
                    painterResource(R.drawable.ic_action_refresh), contentDescription = "Actualiser le référentiel des talents",
                    colorFilter = ColorFilter.tint(if (vm.isLoading) Brown.copy(alpha = 0.4f) else Brown),
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        when (state) {
            is TalentCatalogState.Available -> TalentList(state.catalog.talents)
            TalentCatalogState.Loading -> Text("Chargement du référentiel des talents…", color = Brown, fontSize = 18.sp, modifier = Modifier.padding(16.dp))
            else -> Problem(state, vm::onRefresh, onOpenDataRoot)
        }
    }
}

@Composable
private fun TalentList(talents: List<TalentDefinition>) {
    if (talents.isEmpty()) {
        Text("Le référentiel est vide : il ne contient aucun talent.", color = Brown, fontSize = 18.sp, modifier = Modifier.padding(16.dp))
        return
    }
    // Wider screens get several columns; the order is the order of the file.
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 340.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(talents, key = { it.id }) { talent ->
            Box(
                Modifier.fillMaxWidth().background(Card, RoundedCornerShape(14.dp))
                    .border(2.dp, Brown, RoundedCornerShape(14.dp)).padding(12.dp)
            ) { TalentDescription(talent) }
        }
    }
}

@Composable
private fun Problem(state: TalentCatalogState, onRetry: () -> Unit, onOpenDataRoot: () -> Unit) {
    when (state) {
        TalentCatalogState.RootNotConfigured -> Panel("Dossier de données non configuré") {
            Message(
                "Le référentiel des talents est lu dans « referentiels/talents.json », à l'intérieur du dossier de " +
                    "données. L'application fonctionne sans."
            )
            BigButton(CONFIGURE_LABEL, Modifier.fillMaxWidth(), onClick = onOpenDataRoot)
        }
        is TalentCatalogState.RootUnavailable -> Panel("Dossier de données inaccessible") {
            Message(
                when (state.reason) {
                    RootUnavailableReason.PermissionLost -> "L'autorisation d'accès au dossier a été perdue."
                    RootUnavailableReason.FolderUnavailable -> "Le dossier est introuvable (carte retirée ou dossier déplacé)."
                    RootUnavailableReason.ConfigurationUnreadable -> "La configuration enregistrée du dossier est illisible."
                }
            )
            Actions(onRetry, onOpenDataRoot)
        }
        TalentCatalogState.FileMissing -> Panel("Référentiel introuvable") {
            Message("Le fichier « referentiels/talents.json » n'existe pas dans le dossier de données.")
            Actions(onRetry, onOpenDataRoot)
        }
        is TalentCatalogState.Invalid -> Panel("Référentiel inutilisable") {
            Message(state.problem.message)
            Actions(onRetry, onOpenDataRoot)
        }
        // Loading and Available are handled by the caller.
        else -> Unit
    }
}

@Composable
private fun Message(text: String) = Text(text, color = Ink, fontSize = 17.sp)

@Composable
private fun Actions(onRetry: () -> Unit, onConfigure: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BigButton("Réessayer", Modifier.fillMaxWidth(), onClick = onRetry)
        BigButton(CONFIGURE_LABEL, Modifier.fillMaxWidth(), onClick = onConfigure)
    }
}

private const val CONFIGURE_LABEL = "Configurer le dossier"
