package com.musictrainer.dccompanion.dataroot

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.CopyOnWriteArrayList

/**
 * The single owner of the external data folder configuration: current [state], configuration, access check, folder
 * change. Created once by the Application (like [com.musictrainer.dccompanion.CharacterManager]); knows nothing about the
 * Chatons, so an unavailable folder never blocks anything else.
 *
 * The configured folder is the source of truth in [store]; the access state is always computed by a real read, never
 * remembered. Operations run one at a time, with the blocking storage and SAF calls on [io].
 *
 * Permission rules (read permission only):
 *  - a new permission is taken BEFORE the new configuration is saved, and the previous one is released only AFTER the
 *    save succeeded: a refused, failed or cancelled change never loses the configuration or the access it had;
 *  - when the save failed and the previous configuration is confirmed back, a permission taken for this attempt is
 *    given back (unless it was already held);
 *  - when the save failed AND the previous configuration cannot be confirmed back ([DataRootSaveStatus.UNCERTAIN]), no
 *    permission is released and the state is degraded ([isStorageUncertain]): what is stored is unknown, so either
 *    folder may be the one in use after a restart. A new change is refused until the store confirms itself again.
 *
 * Nothing here throws to the caller: an unexpected failure of the storage or of the provider reads as "not usable".
 */
class DataRootManager(
    private val store: IDataRootStore,
    private val access: IDataRootAccess,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    var state by mutableStateOf<DataRootState>(DataRootState.Loading); private set

    /** The stored configuration cannot be confirmed (see the class comment): an explicit degraded state. */
    var isStorageUncertain by mutableStateOf(false); private set

    /** Result of the last folder change, until the configuration window is opened again. */
    var lastOutcome by mutableStateOf<DataRootOutcome?>(null); private set

    private val mutex = Mutex()
    private val observers = CopyOnWriteArrayList<(DataRootState) -> Unit>()

    /**
     * Lets a consumer of the folder (the talents catalog) react to every state this manager computes, in the order they
     * are computed. [observer] is called immediately with the current state (so the first computation is never missed),
     * then after each check; the same state can come again, it is up to the observer to ignore it. It runs on the
     * caller's context of [refresh]/[select]: it must be quick and must not block.
     */
    fun observe(observer: (DataRootState) -> Unit) {
        observers += observer
        notify(observer, state)
    }

    private fun notify(observer: (DataRootState) -> Unit, state: DataRootState) {
        try {
            observer(state)
        } catch (e: Exception) { // a faulty observer never breaks the folder configuration
        }
    }

    /** Checks the configuration and the access again. Also the "Réessayer" of an unavailable folder. */
    fun onRefresh() { scope.launch { refresh() } }

    fun onOutcomeCleared() { lastOutcome = null }

    /** Null = the picker was cancelled: nothing changes. */
    fun onRootPicked(directoryUri: String?) {
        if (directoryUri != null) scope.launch { select(directoryUri) }
    }

    suspend fun refresh() {
        mutex.withLock { apply(withContext(io) { check() }) }
    }

    /**
     * Configures [directoryUri], replaces the current folder, or restores the access to the current one when it was
     * lost (picking the same folder again). "Already configured" is only the answer when the configuration AND the
     * access are valid.
     */
    suspend fun select(directoryUri: String): DataRootOutcome = mutex.withLock {
        val (outcome, snapshot) = withContext(io) {
            val outcome = guarded(DataRootOutcome.InvalidFolder) { pick(directoryUri) }
            outcome to check()
        }
        apply(snapshot)
        lastOutcome = outcome
        outcome
    }

    private class Snapshot(val state: DataRootState, val uncertain: Boolean)

    private fun apply(snapshot: Snapshot) {
        state = snapshot.state
        isStorageUncertain = snapshot.uncertain
        observers.forEach { notify(it, snapshot.state) }
    }

    private fun check(): Snapshot {
        val loaded = guarded(null) { store.load() } ?: return Snapshot(DataRootState.Unreadable, uncertain = false)
        val root = loaded.root
        val state = when {
            !loaded.succeeded -> DataRootState.Unreadable
            root == null -> DataRootState.NotConfigured
            else -> classify(root)
        }
        return Snapshot(state, loaded.isStorageUncertain)
    }

    private fun classify(root: StoredDataRoot): DataRootState {
        val uri = root.directoryUri
        if (!guarded(false) { access.hasReadPermission(uri) }) {
            return DataRootState.Inaccessible(InaccessibleReason.PermissionLost, uri, root.displayName, root.displayLocation)
        }
        val name = guarded(null) { access.readRootDisplayName(uri) }
            ?: return DataRootState.Inaccessible(InaccessibleReason.FolderUnavailable, uri, root.displayName, root.displayLocation)
        return DataRootState.Accessible(uri, name, guarded(null) { access.readDisplayLocation(uri) } ?: root.displayLocation)
    }

    private fun isHealthy(uri: String) = guarded(false) { access.hasReadPermission(uri) && access.readRootDisplayName(uri) != null }

    private fun pick(picked: String): DataRootOutcome {
        if (!isValidDirectoryUri(picked)) return DataRootOutcome.InvalidFolder
        val loaded = store.load() // also retries a rollback that could not be written earlier
        if (loaded.isStorageUncertain) return DataRootOutcome.StorageUncertainPending
        val previous = loaded.root // null: never configured, or an unreadable configuration (replaced on purpose)
        if (previous != null && access.isSameDirectory(previous.directoryUri, picked)) return reselect(previous, picked)
        return configure(previous, picked)
    }

    /** The same folder again: nothing to change when it works, otherwise it is the way to get the permission back. */
    private fun reselect(previous: StoredDataRoot, picked: String): DataRootOutcome {
        if (isHealthy(previous.directoryUri)) return DataRootOutcome.AlreadyConfigured
        if (!guarded(false) { access.takeReadPermission(picked) }) return DataRootOutcome.PermissionRefused
        return if (isHealthy(previous.directoryUri)) DataRootOutcome.Restored else DataRootOutcome.StillInaccessible
    }

    private fun configure(previous: StoredDataRoot?, picked: String): DataRootOutcome {
        val alreadyHeld = guarded(false) { access.hasReadPermission(picked) }
        if (!guarded(false) { access.takeReadPermission(picked) }) return DataRootOutcome.PermissionRefused
        val name = guarded(null) { access.readRootDisplayName(picked) }
        if (name == null) {
            if (!alreadyHeld) access.releaseReadPermission(picked)
            return DataRootOutcome.InvalidFolder
        }
        val record = StoredDataRoot(picked, name, guarded(null) { access.readDisplayLocation(picked) })
        return when (store.save(record)) {
            DataRootSaveStatus.SAVED -> {
                if (previous == null) return DataRootOutcome.Configured
                access.releaseReadPermission(previous.directoryUri)
                DataRootOutcome.Replaced
            }
            DataRootSaveStatus.NOT_SAVED -> {
                if (!alreadyHeld) access.releaseReadPermission(picked)
                DataRootOutcome.StorageFailed
            }
            // Unknown content: keep every permission that may be needed.
            DataRootSaveStatus.UNCERTAIN -> DataRootOutcome.StorageUncertain
        }
    }

    private inline fun <T> guarded(fallback: T, block: () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        fallback
    }
}
