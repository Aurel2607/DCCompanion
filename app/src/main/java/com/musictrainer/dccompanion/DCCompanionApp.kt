package com.musictrainer.dccompanion

import android.app.Application
import com.musictrainer.dccompanion.persistence.IMapStore
import com.musictrainer.dccompanion.persistence.JsonCharacterStore
import com.musictrainer.dccompanion.persistence.JsonLegacyDataSource
import com.musictrainer.dccompanion.persistence.PrefsMapStore
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Manual assembly (no DI framework): exactly one manager, hence one state, one load and one writer, for the whole
 * process. The scope lives as long as the process, so a save is never cancelled by an Activity/ViewModel ending.
 */
class DCCompanionApp : Application() {
    val mapStore: IMapStore by lazy { PrefsMapStore(this) }
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** chatons.json is the source of truth; the former files are read only once, by the migration, and never modified. */
    val characters: CharacterManager by lazy {
        CharacterManager(
            JsonCharacterStore(File(filesDir, "chatons.json")), appScope,
            JsonLegacyDataSource(File(filesDir, "characters.json"), File(filesDir, "characterTemplates.json"))
        )
    }
}
