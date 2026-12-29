package com.musictrainer.dccompanion.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.musictrainer.dccompanion.CharactersViewModel
import com.musictrainer.dccompanion.MapViewModel
import com.musictrainer.dccompanion.ResolutionViewModel
import com.musictrainer.dccompanion.dataroot.DataRootViewModel
import com.musictrainer.dccompanion.talents.TalentCatalogViewModel
import com.musictrainer.dccompanion.ui.characters.BackpackDialogHost
import com.musictrainer.dccompanion.ui.characters.CharactersScreen
import com.musictrainer.dccompanion.ui.chatons.ChatonsScreen
import com.musictrainer.dccompanion.ui.components.Choice
import com.musictrainer.dccompanion.ui.dataroot.DataRootButton
import com.musictrainer.dccompanion.ui.dataroot.DataRootDialog
import com.musictrainer.dccompanion.ui.map.MapScreen
import com.musictrainer.dccompanion.ui.resolution.ResolutionScreen
import com.musictrainer.dccompanion.ui.talents.TalentsDialogHost
import com.musictrainer.dccompanion.ui.talents.TalentsScreen
import com.musictrainer.dccompanion.ui.theme.Parchment

/**
 * Tab navigation. The Partie and Chatons screens share one ViewModel over the single Chaton collection. The data folder
 * window is opened from the folder icon and from the Talents tab (one window, one state).
 */
@Composable
fun Root(
    resolutionVm: ResolutionViewModel,
    charactersVm: CharactersViewModel,
    mapVm: MapViewModel,
    dataRootVm: DataRootViewModel,
    talentsVm: TalentCatalogViewModel,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var dataRootOpen by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Parchment).safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Choice("Partie", tab == 0, Modifier.weight(1f)) { tab = 0 }
            Choice("Chatons", tab == 1, Modifier.weight(1f)) { tab = 1 }
            Choice("Talents", tab == 2, Modifier.weight(1f)) { tab = 2 }
            Choice("Carte", tab == 3, Modifier.weight(1f)) { tab = 3 }
            Choice("Tirage", tab == 4, Modifier.weight(1f)) { tab = 4 }
            // Never blocks the tabs: an unavailable data folder only shows an indicator here.
            DataRootButton(dataRootVm) { dataRootOpen = true }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                0 -> CharactersScreen(charactersVm, talentsVm)
                1 -> ChatonsScreen(charactersVm, talentsVm)
                2 -> TalentsScreen(talentsVm) { dataRootOpen = true }
                3 -> MapScreen(mapVm)
                else -> ResolutionScreen(resolutionVm)
            }
        }
    }
    // One backpack dialog for the Partie and Chatons tabs; its draft lives in the ViewModel (survives a rotation).
    BackpackDialogHost(charactersVm)
    // Same for the talents window; the data folder window opens above it and leaves its draft untouched.
    TalentsDialogHost(charactersVm, talentsVm) { dataRootOpen = true }
    if (dataRootOpen) DataRootDialog(dataRootVm, onDismiss = { dataRootOpen = false })
}
