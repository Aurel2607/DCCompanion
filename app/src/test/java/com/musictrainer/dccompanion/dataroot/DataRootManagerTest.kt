package com.musictrainer.dccompanion.dataroot

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Identity of a fictitious tree URI: what follows "/tree/" (the real access compares provider and tree id). */
internal fun idOf(uri: String) = uri.substringAfter("/tree/")

/** Every call that matters, in order, shared by the store and the access: "take:A", "save:B", "release:A"... */
internal class FakeAccess(private val log: MutableList<String>) : IDataRootAccess {
    val permissions = mutableSetOf<String>()       // ids with a persisted read permission
    val folders = mutableMapOf<String, String>()   // ids of existing folders -> display name
    val refused = mutableSetOf<String>()           // ids the system refuses to grant
    var failReads = false                          // the provider throws

    private fun name(uri: String) = idOf(uri).removePrefix("primary%3A")

    override fun takeReadPermission(directoryUri: String): Boolean {
        log += "take:${name(directoryUri)}"
        if (idOf(directoryUri) in refused) return false
        permissions += idOf(directoryUri)
        return true
    }

    override fun releaseReadPermission(directoryUri: String) {
        log += "release:${name(directoryUri)}"
        permissions -= idOf(directoryUri)
    }

    override fun hasReadPermission(directoryUri: String) = idOf(directoryUri) in permissions

    override fun readRootDisplayName(directoryUri: String): String? {
        if (failReads) throw IllegalStateException("provider died")
        val id = idOf(directoryUri)
        return if (id in permissions) folders[id] else null
    }

    override fun readDisplayLocation(directoryUri: String): String? = "Stockage › ${name(directoryUri)}"

    override fun isSameDirectory(firstUri: String, secondUri: String) = idOf(firstUri) == idOf(secondUri)
}

internal class FakeStore(private val log: MutableList<String>) : IDataRootStore {
    var stored: StoredDataRoot? = null
    var unreadable = false
    var uncertain = false
    var nextSave = DataRootSaveStatus.SAVED

    override fun load() = DataRootLoadResult(!unreadable, uncertain, if (unreadable) null else stored)

    override fun save(root: StoredDataRoot): DataRootSaveStatus {
        log += "save:${idOf(root.directoryUri).removePrefix("primary%3A")}"
        if (nextSave == DataRootSaveStatus.SAVED) { stored = root; unreadable = false }
        if (nextSave == DataRootSaveStatus.UNCERTAIN) uncertain = true // what the real store reports from then on
        return nextSave
    }
}

/** Fictitious folders only; no real path, URI or name. */
class DataRootManagerTest {
    private val log = mutableListOf<String>()
    private val access = FakeAccess(log)
    private val store = FakeStore(log)
    private val manager = DataRootManager(store, access, CoroutineScope(Dispatchers.Unconfined), Dispatchers.Unconfined)

    private val a = treeUri("A")
    private val b = treeUri("B")
    private val c = treeUri("C")

    /** Folder [uri] exists with a name; its permission is held when [granted]. */
    private fun folder(uri: String, granted: Boolean = true) {
        val id = idOf(uri)
        access.folders[id] = "Dossier ${id.removePrefix("primary%3A")}"
        if (granted) access.permissions += id
    }

    private fun configured(uri: String, granted: Boolean = true) {
        folder(uri, granted)
        store.stored = StoredDataRoot(uri, "Dossier ${idOf(uri).removePrefix("primary%3A")}", null)
    }

    private fun refresh() = runBlocking { manager.refresh() }
    private fun select(uri: String) = runBlocking { manager.select(uri) }

    // --- states ---

    @Test
    fun neverConfiguredIsNotConfigured() {
        refresh()
        assertEquals(DataRootState.NotConfigured, manager.state)
        assertFalse(manager.isStorageUncertain)
    }

    @Test
    fun stateIsLoadingUntilTheFirstCheck() {
        assertEquals(DataRootState.Loading, manager.state)
    }

    @Test
    fun readableFolderIsAccessible() {
        configured(a)
        refresh()
        assertEquals(DataRootState.Accessible(a, "Dossier A", "Stockage › A"), manager.state)
    }

    @Test
    fun lostPermissionIsInaccessible_andTheConfigurationIsKept() {
        configured(a, granted = false)
        refresh()
        val s = manager.state as DataRootState.Inaccessible
        assertEquals(InaccessibleReason.PermissionLost, s.reason)
        assertEquals(a, store.stored?.directoryUri)
        assertTrue(log.none { it.startsWith("save") || it.startsWith("release") })
    }

    @Test
    fun missingFolderIsInaccessible_andRetryFindsItAgain() {
        configured(a)
        access.folders.clear() // card removed
        refresh()
        assertEquals(InaccessibleReason.FolderUnavailable, (manager.state as DataRootState.Inaccessible).reason)
        folder(a) // card back
        refresh()
        assertTrue(manager.state is DataRootState.Accessible)
    }

    @Test
    fun unreadableConfigurationIsReportedAndNeverRewritten() {
        store.unreadable = true
        refresh()
        assertEquals(DataRootState.Unreadable, manager.state)
        assertTrue(log.isEmpty())
    }

    @Test
    fun aFailingProviderNeverThrows() {
        configured(a)
        access.failReads = true
        refresh()
        assertEquals(InaccessibleReason.FolderUnavailable, (manager.state as DataRootState.Inaccessible).reason)
    }

    // --- first configuration and replacement ---

    @Test
    fun firstConfigurationTakesThePermissionThenSaves() {
        folder(b, granted = false)
        assertEquals(DataRootOutcome.Configured, select(b))
        assertEquals(listOf("take:B", "save:B"), log)
        assertTrue(manager.state is DataRootState.Accessible)
        assertEquals(DataRootOutcome.Configured, manager.lastOutcome)
    }

    @Test
    fun replacementReleasesThePreviousPermissionOnlyAfterTheSave() {
        configured(a)
        folder(b, granted = false)
        assertEquals(DataRootOutcome.Replaced, select(b))
        assertEquals(listOf("take:B", "save:B", "release:A"), log)
        assertEquals(b, (manager.state as DataRootState.Accessible).directoryUri)
    }

    @Test
    fun cancellingThePickerChangesNothing() {
        configured(a)
        manager.onRootPicked(null)
        assertTrue(log.isEmpty())
        assertNull(manager.lastOutcome)
    }

    @Test
    fun refusedPermissionKeepsThePreviousConfigurationAndAccess() {
        configured(a)
        folder(b, granted = false)
        access.refused += idOf(b)
        assertEquals(DataRootOutcome.PermissionRefused, select(b))
        assertEquals(listOf("take:B"), log)
        assertEquals(a, store.stored?.directoryUri)
        assertTrue(manager.state is DataRootState.Accessible)
    }

    @Test
    fun anInvalidUriIsRefusedBeforeAnyCall() {
        configured(a)
        assertEquals(DataRootOutcome.InvalidFolder, select("file:///x"))
        assertTrue(log.isEmpty())
    }

    @Test
    fun aFolderThatCannotBeReadIsRefused_andItsNewPermissionGivenBack() {
        configured(a)
        // b has no folder behind it: the system grants the permission, the read fails
        assertEquals(DataRootOutcome.InvalidFolder, select(b))
        assertEquals(listOf("take:B", "release:B"), log)
        assertEquals(a, store.stored?.directoryUri)
    }

    @Test
    fun anUnreadableConfigurationCanBeReplacedByPickingAFolder() {
        store.unreadable = true
        folder(b, granted = false)
        // the unreadable record is replaced on purpose; there is no previous folder whose permission to release
        assertEquals(DataRootOutcome.Configured, select(b))
        assertEquals(listOf("take:B", "save:B"), log)
        assertTrue(manager.state is DataRootState.Accessible)
    }

    // --- save failures ---

    @Test
    fun failedSaveWithConfirmedRollbackKeepsTheOldFolderAndGivesTheNewPermissionBack() {
        configured(a)
        folder(b, granted = false)
        store.nextSave = DataRootSaveStatus.NOT_SAVED
        assertEquals(DataRootOutcome.StorageFailed, select(b))
        assertEquals(listOf("take:B", "save:B", "release:B"), log)
        assertTrue(idOf(a) in access.permissions)
        assertEquals(a, (manager.state as DataRootState.Accessible).directoryUri)
        assertFalse(manager.isStorageUncertain)
    }

    @Test
    fun aPermissionHeldBeforeTheAttemptIsNotReleasedByAFailedSave() {
        configured(a)
        folder(b) // already granted
        store.nextSave = DataRootSaveStatus.NOT_SAVED
        select(b)
        assertTrue(idOf(b) in access.permissions)
        assertTrue("release:B" !in log)
    }

    @Test
    fun failedSaveAndFailedRollbackIsADegradedStateThatKeepsEveryPermission() {
        configured(a)
        folder(b, granted = false)
        store.nextSave = DataRootSaveStatus.UNCERTAIN
        assertEquals(DataRootOutcome.StorageUncertain, select(b))

        assertEquals(listOf("take:B", "save:B"), log) // no release at all
        assertTrue(idOf(a) in access.permissions && idOf(b) in access.permissions)
        assertTrue(manager.isStorageUncertain) // explicit, never presented as a restored configuration
        assertNotNull(DataRootOutcome.StorageUncertain.message)
        // What is shown is only what can be seen of the stored configuration, flagged as degraded.
        assertEquals(a, (manager.state as DataRootState.Accessible).directoryUri)
    }

    @Test
    fun whileTheStorageIsUncertainAChangeIsRefusedUntilItIsConfirmedAgain() {
        configured(a)
        folder(b, granted = false)
        folder(c, granted = false)
        store.nextSave = DataRootSaveStatus.UNCERTAIN
        select(b)
        log.clear()

        assertEquals(DataRootOutcome.StorageUncertainPending, select(c))
        assertTrue(log.isEmpty()) // no permission taken, nothing saved
        assertTrue(manager.isStorageUncertain)

        store.uncertain = false // the retried rollback was finally written
        store.nextSave = DataRootSaveStatus.SAVED
        assertEquals(DataRootOutcome.Replaced, select(c))
        assertFalse(manager.isStorageUncertain)
    }

    @Test
    fun retryClearsTheDegradedStateOnceTheStoreConfirmsItself() {
        configured(a)
        folder(b, granted = false)
        store.nextSave = DataRootSaveStatus.UNCERTAIN
        select(b)
        assertTrue(manager.isStorageUncertain)
        store.uncertain = false
        refresh()
        assertFalse(manager.isStorageUncertain)
    }

    // --- picking the same folder again ---

    @Test
    fun sameFolderWithValidConfigurationAndAccessIsAlreadyConfigured() {
        configured(a)
        assertEquals(DataRootOutcome.AlreadyConfigured, select(a))
        assertTrue(log.isEmpty())
    }

    @Test
    fun sameFolderRestoresALostPermission() {
        configured(a, granted = false)
        refresh()
        assertEquals(InaccessibleReason.PermissionLost, (manager.state as DataRootState.Inaccessible).reason)

        assertEquals(DataRootOutcome.Restored, select(a)) // not "already configured": the access was NOT valid
        assertEquals(listOf("take:A"), log) // the permission is taken again; nothing saved or released
        assertTrue(manager.state is DataRootState.Accessible)
    }

    @Test
    fun sameFolderWithAnEquivalentUriTextAlsoRestores() {
        configured(a, granted = false)
        // Same tree id under another authority text (the real access also compares the authority): same identity here.
        assertEquals(DataRootOutcome.Restored, select(a.replace("com.example.documents", "com.example.other")))
        assertTrue(manager.state is DataRootState.Accessible)
    }

    @Test
    fun sameFolderStillRefusedByTheSystemKeepsTheConfiguration() {
        configured(a, granted = false)
        access.refused += idOf(a)
        assertEquals(DataRootOutcome.PermissionRefused, select(a))
        assertEquals(a, store.stored?.directoryUri)
        assertTrue(manager.state is DataRootState.Inaccessible)
    }

    @Test
    fun sameFolderThatNoLongerExistsStaysInaccessible_withItsPermissionKept() {
        configured(a)
        access.folders.clear()
        assertEquals(DataRootOutcome.StillInaccessible, select(a))
        assertTrue(idOf(a) in access.permissions)
        assertTrue(log.none { it.startsWith("release") || it.startsWith("save") })
        assertEquals(InaccessibleReason.FolderUnavailable, (manager.state as DataRootState.Inaccessible).reason)
    }

    // --- observers (used by the talents catalog) ---

    @Test
    fun anObserverGetsTheCurrentStateAtOnce_thenEveryComputedState() {
        val seen = mutableListOf<DataRootState>()
        manager.observe { seen += it }
        assertEquals(listOf<DataRootState>(DataRootState.Loading), seen)

        configured(a)
        refresh()
        assertTrue(seen.last() is DataRootState.Accessible)

        folder(b, granted = false)
        select(b)
        assertEquals(b, (seen.last() as DataRootState.Accessible).directoryUri)
    }

    @Test
    fun everyObserverIsToldOfEachState_andAFaultyOneBreaksNothing() {
        val seen = mutableListOf<DataRootState>()
        manager.observe { throw IllegalStateException("faulty observer") }
        manager.observe { seen += it }
        configured(a)
        refresh()
        assertTrue(manager.state is DataRootState.Accessible)
        assertEquals(2, seen.size) // the replay, then the check
    }

    // --- messages ---

    @Test
    fun everyOutcomeHasAMessage() {
        DataRootOutcome.entries.forEach { assertNotNull(it.name, it.message) }
    }
}
