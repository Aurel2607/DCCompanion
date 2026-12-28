package com.musictrainer.dccompanion.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.musictrainer.dccompanion.CharactersViewModel
import com.musictrainer.dccompanion.ResolutionViewModel
import com.musictrainer.dccompanion.ui.characters.CharactersScreen
import com.musictrainer.dccompanion.ui.components.Choice
import com.musictrainer.dccompanion.ui.resolution.ResolutionScreen
import com.musictrainer.dccompanion.ui.theme.Parchment

@Composable
fun Root(resolutionVm: ResolutionViewModel, charactersVm: CharactersViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().background(Parchment).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Choice("Tirage", tab == 0, Modifier.weight(1f)) { tab = 0 }
            Choice("Suivi personnages", tab == 1, Modifier.weight(1f)) { tab = 1 }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (tab == 0) ResolutionScreen(resolutionVm) else CharactersScreen(charactersVm)
        }
    }
}
