package com.musictrainer.dccompanion.dataroot

import android.content.SharedPreferences

private const val KEY_URI = "directoryUri"
private const val KEY_NAME = "displayName"
private const val KEY_LOCATION = "displayLocation"
private val KEYS = listOf(KEY_URI, KEY_NAME, KEY_LOCATION)

/**
 * Stores the configured folder in its own SharedPreferences file ("dataroot"): the URI (mandatory when configured) and
 * two display caches. No URI key = never configured. Writes are synchronous (`commit`), so the caller knows the result
 * before it releases any permission; never call it on the main thread.
 *
 * Android applies an edit in memory before writing the file and does NOT undo it when the write fails. After a failed
 * commit the previous values are therefore put back, so memory and file agree again. If that rollback cannot be
 * written either, what the file holds is UNKNOWN: [save] answers [DataRootSaveStatus.UNCERTAIN], nothing else is
 * written (the pending rollback is retried first by every [load]), and [load] reports the uncertainty with the last
 * consistent values it can see. A load never writes anything else and never rewrites an unreadable configuration.
 *
 * [logWarning] gets fixed texts only (no URI, no path).
 */
class PrefsDataRootStore(
    private val preferences: SharedPreferences,
    private val logWarning: (String) -> Unit = {},
) : IDataRootStore {

    // Rollback that could not be written. Process lifetime only: after a restart the memory is read from the file again.
    private var pendingRollback: Map<String, String?>? = null

    override fun load(): DataRootLoadResult {
        val pending = pendingRollback
        if (pending != null) {
            if (!commit(pending)) {
                logWarning("DataRoot - rollback still not written; stored configuration uncertain")
                return read(uncertain = true)
            }
            pendingRollback = null
            logWarning("DataRoot - rollback written; stored configuration consistent again")
        }
        return read(uncertain = false)
    }

    override fun save(root: StoredDataRoot): DataRootSaveStatus {
        // Strict when producing: never write what the next load would reject.
        if (!isValidDirectoryUri(root.directoryUri)) {
            logWarning("DataRoot - save refused: invalid directoryUri")
            return DataRootSaveStatus.NOT_SAVED
        }
        if (pendingRollback != null) {
            logWarning("DataRoot - save refused: stored configuration uncertain")
            return DataRootSaveStatus.UNCERTAIN
        }
        val previous = snapshot()
        val values = mapOf(KEY_URI to root.directoryUri, KEY_NAME to root.displayName, KEY_LOCATION to root.displayLocation)
        if (commit(values)) return DataRootSaveStatus.SAVED
        logWarning("DataRoot - save failed; rolling back")
        if (commit(previous)) return DataRootSaveStatus.NOT_SAVED
        logWarning("DataRoot - rollback failed; stored configuration uncertain")
        pendingRollback = previous
        return DataRootSaveStatus.UNCERTAIN
    }

    private fun read(uncertain: Boolean): DataRootLoadResult {
        if (!preferences.contains(KEY_URI)) {
            // Display caches without a URI do not describe a configuration: unreadable, never read as an absence.
            if (KEYS.any { preferences.contains(it) }) return invalid(uncertain)
            return DataRootLoadResult(succeeded = true, isStorageUncertain = uncertain, root = null)
        }
        return try {
            val uri = preferences.getString(KEY_URI, null)
            if (uri == null || !isValidDirectoryUri(uri)) return invalid(uncertain)
            DataRootLoadResult(
                succeeded = true, isStorageUncertain = uncertain,
                root = StoredDataRoot(uri, preferences.getString(KEY_NAME, null), preferences.getString(KEY_LOCATION, null))
            )
        } catch (e: ClassCastException) { // a value of another type: corrupted file
            invalid(uncertain)
        }
    }

    private fun invalid(uncertain: Boolean): DataRootLoadResult {
        logWarning("DataRoot - stored configuration is invalid; nothing is rewritten")
        return DataRootLoadResult(succeeded = false, isStorageUncertain = uncertain, root = null)
    }

    /** Current raw values (null = absent or of another type), to put them back after a failed write. */
    private fun snapshot(): Map<String, String?> = KEYS.associateWith {
        try {
            preferences.getString(it, null)
        } catch (e: ClassCastException) {
            null
        }
    }

    /** One commit for all the keys; a null value removes the key. */
    private fun commit(values: Map<String, String?>): Boolean {
        val editor = preferences.edit()
        values.forEach { (key, value) -> if (value == null) editor.remove(key) else editor.putString(key, value) }
        return editor.commit()
    }
}
