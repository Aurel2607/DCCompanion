package com.musictrainer.dccompanion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.musictrainer.dccompanion.persistence.ICharacterStore
import com.musictrainer.dccompanion.persistence.JsonCharacterStore
import com.musictrainer.dccompanion.ui.Root
import java.io.File

class MainActivity : ComponentActivity() {
    private val resolutionVm: ResolutionViewModel by viewModels()
    private val charactersVm: CharactersViewModel by viewModels {
        CharactersViewModelFactory(JsonCharacterStore(File(filesDir, "characters.json")))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme { Root(resolutionVm, charactersVm) }
        }
    }
}

/** Simple manual assembly of [CharactersViewModel] with its store (no DI framework). */
private class CharactersViewModelFactory(private val store: ICharacterStore) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = CharactersViewModel(store) as T
}
