package com.musictrainer.dccompanion

import androidx.lifecycle.ViewModel
import java.util.UUID

/**
 * Consumer of the application-wide [TemplateLibraryManager] for the library screen: it only exposes its state and
 * forwards events. It owns no copy and no save, so destroying it loses nothing.
 */
class CharacterTemplatesViewModel(private val library: TemplateLibraryManager) : ViewModel() {
    val templates: List<CharacterTemplate> get() = library.templates
    val loadStatus: LoadStatus get() = library.loadStatus
    val saveFailed: Boolean get() = library.saveFailed
    val isConfirmedOnDisk: Boolean get() = library.isConfirmedOnDisk

    fun onRetryLoad() = library.onRetryLoad()
    fun onRetrySave() = library.onRetrySave()
    fun onTemplateAdded(name: String, strong: Int, smart: Int, cute: Int) = library.onTemplateAdded(name, strong, smart, cute)
    fun onTemplateEdited(id: UUID, name: String, strong: Int, smart: Int, cute: Int) =
        library.onTemplateEdited(id, name, strong, smart, cute)
    fun onTemplateDeleted(id: UUID, inPlay: TemplatesInPlay): Boolean = library.onTemplateDeleted(id, inPlay)
    fun templateForPlay(id: UUID): CharacterTemplate? = library.templateForPlay(id)
}
