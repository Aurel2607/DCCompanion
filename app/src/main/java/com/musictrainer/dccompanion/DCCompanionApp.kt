package com.musictrainer.dccompanion

import android.app.Application
import android.util.Log
import com.musictrainer.dccompanion.dataroot.DataRootManager
import com.musictrainer.dccompanion.dataroot.PrefsDataRootStore
import com.musictrainer.dccompanion.dataroot.SafDataRootAccess
import com.musictrainer.dccompanion.dataroot.SafRootFileReader
import com.musictrainer.dccompanion.talents.TalentCatalogManager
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

    /**
     * The external data folder (read-only SAF access): independent of the Chatons, so its absence blocks nothing. The
     * first check starts as soon as it is created; it never throws.
     */
    val dataRoot: DataRootManager by lazy {
        DataRootManager(
            PrefsDataRootStore(getSharedPreferences("dataroot", MODE_PRIVATE)) { Log.w("DCCompanion", it) },
            SafDataRootAccess(contentResolver, "Stockage interne"), appScope
        ).also { it.onRefresh() }
    }

    /**
     * The talents reference read from `referentiels/talents.json` under the data folder (read-only, never required): it
     * follows [dataRoot] and reads on its own dispatcher.
     */
    val talentCatalog: TalentCatalogManager by lazy {
        TalentCatalogManager(dataRoot, SafRootFileReader(contentResolver), appScope)
    }

    /** chatons.json is the source of truth; the former files are read only once, by the migration, and never modified. */
    val characters: CharacterManager by lazy {
        CharacterManager(
            JsonCharacterStore(File(filesDir, "chatons.json")), appScope, talentCatalog,
            JsonLegacyDataSource(File(filesDir, "characters.json"), File(filesDir, "characterTemplates.json"))
        )
    }
}
