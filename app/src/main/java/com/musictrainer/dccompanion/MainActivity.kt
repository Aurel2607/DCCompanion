package com.musictrainer.dccompanion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.musictrainer.dccompanion.dataroot.DataRootViewModel
import com.musictrainer.dccompanion.talents.TalentCatalogViewModel
import com.musictrainer.dccompanion.ui.Root

class MainActivity : ComponentActivity() {
    private val resolutionVm: ResolutionViewModel by viewModels()
    private val charactersVm: CharactersViewModel by viewModels {
        ViewModelFactory { CharactersViewModel((application as DCCompanionApp).characters) }
    }
    private val mapVm: MapViewModel by viewModels {
        ViewModelFactory { MapViewModel((application as DCCompanionApp).mapStore) }
    }

    private val dataRootVm: DataRootViewModel by viewModels {
        ViewModelFactory { DataRootViewModel((application as DCCompanionApp).dataRoot) }
    }

    private val talentsVm: TalentCatalogViewModel by viewModels {
        ViewModelFactory { TalentCatalogViewModel((application as DCCompanionApp).talentCatalog) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme { Root(resolutionVm, charactersVm, mapVm, dataRootVm, talentsVm) }
        }
    }

    /** A card removed or a permission revoked meanwhile: the indicator on the folder icon follows. */
    override fun onResume() {
        super.onResume()
        dataRootVm.onRefresh()
    }
}

/** Simple manual assembly of a ViewModel with the application-wide manager (no DI framework). */
private class ViewModelFactory(private val build: () -> ViewModel) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = build() as T
}
