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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.musictrainer.dccompanion.CharacterTemplatesViewModel
import com.musictrainer.dccompanion.CharactersViewModel
import com.musictrainer.dccompanion.MapViewModel
import com.musictrainer.dccompanion.ResolutionViewModel
import com.musictrainer.dccompanion.deleteTemplate
import com.musictrainer.dccompanion.putTemplateInPlay
import com.musictrainer.dccompanion.ui.characters.CharactersScreen
import com.musictrainer.dccompanion.ui.components.Choice
import com.musictrainer.dccompanion.ui.library.LibraryScreen
import com.musictrainer.dccompanion.ui.map.MapScreen
import com.musictrainer.dccompanion.ui.resolution.ResolutionScreen
import com.musictrainer.dccompanion.ui.theme.Parchment

/**
 * Tab navigation. The ViewModels do not know each other: Root is the only place where data from one
 * (library templates, templates in play) is handed to the screen of another.
 */
@Composable
fun Root(
    resolutionVm: ResolutionViewModel,
    charactersVm: CharactersViewModel,
    templatesVm: CharacterTemplatesViewModel,
    mapVm: MapViewModel,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().background(Parchment).safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Choice("Tirage", tab == 0, Modifier.weight(1f)) { tab = 0 }
            Choice("Suivi personnages", tab == 1, Modifier.weight(1f)) { tab = 1 }
            Choice("Bibliothèque", tab == 2, Modifier.weight(1f)) { tab = 2 }
            Choice("Carte", tab == 3, Modifier.weight(1f)) { tab = 3 }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                0 -> ResolutionScreen(resolutionVm)
                1 -> CharactersScreen(
                    charactersVm, templatesVm.templates, templatesVm.loadStatus, templatesVm::onRetryLoad
                ) { id, player -> putTemplateInPlay(templatesVm, charactersVm, id, player) }
                3 -> MapScreen(mapVm)
                else -> LibraryScreen(
                    templatesVm, charactersVm.templatesInPlayForDisplay, charactersVm.templatesInPlay
                ) { deleteTemplate(templatesVm, charactersVm, it) }
            }
        }
    }
}
