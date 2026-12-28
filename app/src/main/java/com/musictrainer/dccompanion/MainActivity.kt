package com.musictrainer.dccompanion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.musictrainer.dccompanion.persistence.JsonCharacterStore
import com.musictrainer.dccompanion.persistence.JsonCharacterTemplateStore
import com.musictrainer.dccompanion.ui.Root
import java.io.File

class MainActivity : ComponentActivity() {
    private val resolutionVm: ResolutionViewModel by viewModels()
    private val charactersVm: CharactersViewModel by viewModels {
        ViewModelFactory { CharactersViewModel(JsonCharacterStore(File(filesDir, "characters.json"))) }
    }
    private val templatesVm: CharacterTemplatesViewModel by viewModels {
        ViewModelFactory { CharacterTemplatesViewModel(JsonCharacterTemplateStore(File(filesDir, "characterTemplates.json"))) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme { Root(resolutionVm, charactersVm, templatesVm) }
        }
    }
}

/** Simple manual assembly of a ViewModel with its store (no DI framework). */
private class ViewModelFactory(private val build: () -> ViewModel) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = build() as T
}
