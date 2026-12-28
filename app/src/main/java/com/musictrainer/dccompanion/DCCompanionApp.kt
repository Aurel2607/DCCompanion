package com.musictrainer.dccompanion

import android.app.Application
import com.musictrainer.dccompanion.persistence.JsonCharacterStore
import com.musictrainer.dccompanion.persistence.JsonCharacterTemplateStore
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Manual assembly (no DI framework): exactly one manager, hence one state, one load and one writer, per file for the
 * whole process. The scope lives as long as the process, so a save is never cancelled by an Activity/ViewModel ending.
 */
class DCCompanionApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val characterGroup: CharacterGroupManager by lazy {
        CharacterGroupManager(JsonCharacterStore(File(filesDir, "characters.json")), appScope)
    }
    val templateLibrary: TemplateLibraryManager by lazy {
        TemplateLibraryManager(JsonCharacterTemplateStore(File(filesDir, "characterTemplates.json")), appScope)
    }
}
