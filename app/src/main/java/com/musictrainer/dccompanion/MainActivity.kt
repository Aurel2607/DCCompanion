package com.musictrainer.dccompanion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.musictrainer.dccompanion.ui.Root

class MainActivity : ComponentActivity() {
    private val resolutionVm: ResolutionViewModel by viewModels()
    private val charactersVm: CharactersViewModel by viewModels {
        ViewModelFactory { CharactersViewModel((application as DCCompanionApp).characterGroup) }
    }
    private val templatesVm: CharacterTemplatesViewModel by viewModels {
        ViewModelFactory { CharacterTemplatesViewModel((application as DCCompanionApp).templateLibrary) }
    }
    private val mapVm: MapViewModel by viewModels {
        ViewModelFactory { MapViewModel((application as DCCompanionApp).mapStore) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme { Root(resolutionVm, charactersVm, templatesVm, mapVm) }
        }
    }
}

/** Simple manual assembly of a ViewModel with the application-wide manager (no DI framework). */
private class ViewModelFactory(private val build: () -> ViewModel) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = build() as T
}
