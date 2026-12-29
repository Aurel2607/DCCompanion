package com.musictrainer.dccompanion.ui.dataroot

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.musictrainer.dccompanion.R
import com.musictrainer.dccompanion.dataroot.DataRootState
import com.musictrainer.dccompanion.dataroot.DataRootViewModel
import com.musictrainer.dccompanion.dataroot.InaccessibleReason
import com.musictrainer.dccompanion.ui.components.BigButton
import com.musictrainer.dccompanion.ui.theme.Bad
import com.musictrainer.dccompanion.ui.theme.Brown
import com.musictrainer.dccompanion.ui.theme.Card
import com.musictrainer.dccompanion.ui.theme.Good
import com.musictrainer.dccompanion.ui.theme.Ink
import com.musictrainer.dccompanion.ui.theme.Parchment

/**
 * Entry point of the external data folder configuration, at the end of the tab row. A dot marks a folder that needs
 * attention (inaccessible, unreadable configuration or degraded storage); "not configured" is a normal state, no dot.
 * The label read by TalkBack carries the same information.
 */
@Composable
internal fun DataRootButton(vm: DataRootViewModel, onClick: () -> Unit) {
    val attention = vm.needsAttention
    IconButton(onClick = onClick, modifier = Modifier.size(52.dp)) {
        Box(Modifier.size(34.dp)) {
            Image(
                painterResource(R.drawable.ic_action_folder),
                contentDescription = if (attention) "Dossier de données : à vérifier" else "Dossier de données",
                colorFilter = ColorFilter.tint(Brown),
                modifier = Modifier.size(28.dp).align(Alignment.Center)
            )
            if (attention) {
                Box(Modifier.size(13.dp).align(Alignment.TopEnd).background(Bad, CircleShape).border(2.dp, Parchment, CircleShape))
            }
        }
    }
}

/**
 * Configuration window of the external data folder: state, choice or change of the folder, retry. Shared by every
 * screen that needs the folder (the Talents tab will open it too). The picker only returns a read-only, persistable
 * grant for the chosen tree; cancelling it changes nothing.
 */
@Composable
internal fun DataRootDialog(vm: DataRootViewModel, onDismiss: () -> Unit) {
    LaunchedEffect(Unit) { vm.onDialogOpened() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        vm.onRootPicked(uri?.toString())
    }
    val state = vm.state
    val currentUri = when (state) {
        is DataRootState.Accessible -> state.directoryUri
        is DataRootState.Inaccessible -> state.directoryUri
        else -> null
    }
    val choose = { picker.launch(currentUri?.toUri()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Card,
        title = { Text("Dossier de données") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StateInfo(state)
                if (vm.isStorageUncertain) {
                    Text(
                        "État dégradé : la configuration enregistrée n'a pas pu être confirmée. Les autorisations d'accès " +
                            "sont conservées. Réessayez ; tant que ce n'est pas confirmé, le changement de dossier est refusé.",
                        color = Bad, fontSize = 17.sp, fontWeight = FontWeight.Bold
                    )
                }
                vm.lastOutcome?.message?.let { Text(it, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
                val canRetry = state is DataRootState.Inaccessible || vm.isStorageUncertain
                if (canRetry) BigButton("Réessayer", Modifier.fillMaxWidth(), onClick = vm::onRefresh)
                val chooseLabel = when (state) {
                    is DataRootState.Accessible, is DataRootState.Inaccessible -> "Changer de dossier"
                    else -> "Choisir le dossier"
                }
                BigButton(chooseLabel, Modifier.fillMaxWidth(), onClick = { choose() })
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fermer") } }
    )
}

@Composable
private fun StateInfo(state: DataRootState) {
    when (state) {
        DataRootState.Loading -> Info("Vérification de l'accès…", Brown)
        DataRootState.NotConfigured -> Info(
            "Aucun dossier configuré. Les référentiels de jeu seront lus depuis ce dossier ; " +
                "l'application fonctionne sans.", Ink
        )
        is DataRootState.Accessible -> Folder("Dossier accessible", Good, state.name, state.location)
        is DataRootState.Inaccessible -> {
            Folder(
                when (state.reason) {
                    InaccessibleReason.PermissionLost -> "Dossier inaccessible : l'autorisation d'accès a été perdue."
                    InaccessibleReason.FolderUnavailable -> "Dossier inaccessible : introuvable (carte retirée ou dossier déplacé)."
                },
                Bad, state.name, state.location
            )
            Info(
                when (state.reason) {
                    InaccessibleReason.PermissionLost -> "Choisissez de nouveau le même dossier pour rétablir l'accès."
                    InaccessibleReason.FolderUnavailable -> "Réessayez après avoir remis la carte, ou choisissez un autre dossier."
                },
                Ink
            )
        }
        DataRootState.Unreadable -> Info(
            "La configuration enregistrée est illisible. Choisissez de nouveau le dossier ; rien n'a été modifié.", Bad
        )
    }
}

@Composable
private fun Folder(title: String, color: Color, name: String?, location: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, color = color, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        if (name != null) Text(name, color = Ink, fontSize = 17.sp)
        if (location != null) Text(location, color = Ink.copy(alpha = 0.7f), fontSize = 15.sp)
    }
}

@Composable
private fun Info(text: String, color: Color) = Text(text, color = color, fontSize = 17.sp, modifier = Modifier.padding(top = 2.dp))
