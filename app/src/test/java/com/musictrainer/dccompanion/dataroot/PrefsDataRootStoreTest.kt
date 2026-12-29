package com.musictrainer.dccompanion.dataroot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fictitious URIs and names only. */
class PrefsDataRootStoreTest {
    private val prefs = FakeSharedPreferences()
    private val warnings = mutableListOf<String>()
    private fun newStore() = PrefsDataRootStore(prefs) { warnings += it }
    private val store = newStore()

    private val a = StoredDataRoot(treeUri("A"), "Dossier A", "Stockage interne › A")
    private val b = StoredDataRoot(treeUri("B"), "Dossier B", null)

    @Test
    fun neverConfiguredIsAValidAbsence_andNothingIsWritten() {
        val r = store.load()
        assertTrue(r.succeeded)
        assertFalse(r.isStorageUncertain)
        assertNull(r.root)
        assertEquals(0, prefs.commitCount)
    }

    @Test
    fun savedConfigurationSurvivesARestart() {
        assertEquals(DataRootSaveStatus.SAVED, store.save(a))
        prefs.simulateRestart()
        assertEquals(a, newStore().load().root)
    }

    @Test
    fun displayCachesMayBeAbsent() {
        store.save(StoredDataRoot(treeUri("A"), null, null))
        assertEquals(StoredDataRoot(treeUri("A"), null, null), store.load().root)
        assertFalse(prefs.contains("displayName"))
    }

    @Test
    fun replacingKeepsOnlyTheNewValues() {
        store.save(a)
        store.save(b)
        assertEquals(b, store.load().root)
        assertFalse(prefs.contains("displayLocation"))
    }

    @Test
    fun invalidStoredUriIsUnreadable_andNeverRewritten() {
        prefs.storeValue("directoryUri", "not a uri")
        val r = store.load()
        assertFalse(r.succeeded)
        assertNull(r.root)
        assertEquals(0, prefs.commitCount)
    }

    @Test
    fun displayCachesWithoutAUriAreUnreadable_notAnAbsence() {
        prefs.storeValue("displayName", "Dossier A")
        assertFalse(store.load().succeeded)
    }

    @Test
    fun valueOfAnotherTypeIsUnreadable() {
        prefs.storeValue("directoryUri", 12)
        assertFalse(store.load().succeeded)
    }

    @Test
    fun invalidUriIsNeverSaved() {
        assertEquals(DataRootSaveStatus.NOT_SAVED, store.save(StoredDataRoot("file:///tmp/x", null, null)))
        assertEquals(0, prefs.commitCount)
    }

    @Test
    fun failedSaveWithConfirmedRollbackKeepsThePreviousConfiguration() {
        store.save(a)
        prefs.failingDiskWriteCount = 1
        assertEquals(DataRootSaveStatus.NOT_SAVED, store.save(b))
        assertEquals(a, store.load().root)
        assertEquals(a.directoryUri, prefs.diskValues["directoryUri"])
        assertEquals(a.directoryUri, prefs.memoryValues["directoryUri"]) // memory and file agree again
    }

    @Test
    fun failedFirstSaveRollsBackToNeverConfigured() {
        prefs.failingDiskWriteCount = 1
        assertEquals(DataRootSaveStatus.NOT_SAVED, store.save(a))
        assertNull(store.load().root)
        assertTrue(prefs.memoryValues.isEmpty())
    }

    @Test
    fun failedSaveAndFailedRollbackIsUncertain_andIsReportedByEveryLoadUntilConfirmed() {
        store.save(a)
        prefs.failingDiskWriteCount = 3 // the save, its rollback, then the first retry on load
        assertEquals(DataRootSaveStatus.UNCERTAIN, store.save(b))

        val degraded = store.load()
        assertTrue(degraded.succeeded)
        assertTrue(degraded.isStorageUncertain) // explicit: not claimed as restored
        assertEquals(a, degraded.root) // the last consistent values that can be seen

        val confirmed = store.load() // the retried rollback finally reaches the disk
        assertFalse(confirmed.isStorageUncertain)
        assertEquals(a, confirmed.root)
        assertEquals(a.directoryUri, prefs.diskValues["directoryUri"])
    }

    @Test
    fun nothingIsWrittenWhileTheStorageIsUncertain() {
        store.save(a)
        prefs.failingDiskWriteCount = 2
        store.save(b)
        val commits = prefs.commitCount
        assertEquals(DataRootSaveStatus.UNCERTAIN, store.save(StoredDataRoot(treeUri("C"), null, null)))
        assertEquals(commits, prefs.commitCount)
    }

    @Test
    fun uncertainStateIsForgottenByARestartThatReadsTheFile() {
        store.save(a)
        prefs.failingDiskWriteCount = 2
        store.save(b)
        prefs.simulateRestart()
        val r = newStore().load()
        assertFalse(r.isStorageUncertain)
        assertEquals(a, r.root) // the file never received the failed writes
    }
}
