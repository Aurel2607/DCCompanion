package com.musictrainer.dccompanion.talents

import androidx.lifecycle.ViewModel

/**
 * Consumer of the application-wide [TalentCatalogManager]: it only exposes its state and forwards the refresh. It owns
 * no copy and no read, so destroying it loses nothing.
 */
class TalentCatalogViewModel(private val manager: TalentCatalogManager) : ViewModel() {
    val state: TalentCatalogState get() = manager.state
    val isLoading: Boolean get() = manager.isLoading

    /** Checks the data folder again and re-reads the catalog (the refresh icon and "Réessayer"). */
    fun onRefresh() = manager.onRefresh()
}
