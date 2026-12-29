package com.musictrainer.dccompanion.talents

import com.musictrainer.dccompanion.dataroot.DataRootManager
import com.musictrainer.dccompanion.dataroot.FakeAccess
import com.musictrainer.dccompanion.dataroot.FakeStore
import com.musictrainer.dccompanion.dataroot.IRootFileReader
import com.musictrainer.dccompanion.dataroot.RootFileResult
import com.musictrainer.dccompanion.dataroot.StoredDataRoot
import com.musictrainer.dccompanion.dataroot.idOf
import com.musictrainer.dccompanion.dataroot.treeUri
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The folder and the file are fictitious doubles; the talents are invented. */
internal class FakeReader : IRootFileReader {
    val results = ConcurrentHashMap<String, RootFileResult>()
    val gates = ConcurrentHashMap<String, CountDownLatch>() // a read of that folder waits for its gate
    val reads = CopyOnWriteArrayList<String>()
    @Volatile var throwing = false
    @Volatile var lastPath: List<String>? = null
    @Volatile var lastMaxBytes = 0

    override fun read(directoryUri: String, relativePath: List<String>, maxBytes: Int): RootFileResult {
        reads += directoryUri
        lastPath = relativePath
        lastMaxBytes = maxBytes
        gates[directoryUri]?.await(10, TimeUnit.SECONDS)
        if (throwing) throw IllegalStateException("provider died")
        return results[directoryUri] ?: RootFileResult.NotFound
    }
}

private fun file(vararg ids: String) = RootFileResult.Found(
    """{"version": 1, "talents": [${ids.joinToString(",") { """{"id": "$it", "name": "N-$it", "description": "D-$it"}""" }}]}"""
        .toByteArray(Charsets.UTF_8)
)

class TalentCatalogManagerTest {
    private val pool: ExecutorService = Executors.newFixedThreadPool(3)
    @After fun shutDown() { pool.shutdownNow() }

    private val a = treeUri("A")
    private val b = treeUri("B")

    private class Env(io: CoroutineDispatcher = Dispatchers.Unconfined) {
        val log = mutableListOf<String>()
        val access = FakeAccess(log)
        val store = FakeStore(log)
        val root = DataRootManager(store, access, CoroutineScope(Dispatchers.Unconfined), Dispatchers.Unconfined)
        val reader = FakeReader()
        val catalog by lazy { TalentCatalogManager(root, reader, CoroutineScope(Dispatchers.Unconfined), io) }

        fun folder(uri: String, granted: Boolean = true) {
            access.folders[idOf(uri)] = "Dossier"
            if (granted) access.permissions += idOf(uri)
        }

        fun configured(uri: String, granted: Boolean = true) {
            folder(uri, granted)
            store.stored = StoredDataRoot(uri, "Dossier", null)
        }

        fun checkRoot() = runBlocking { root.refresh() }
        fun select(uri: String) = runBlocking { root.select(uri) }
        fun refreshCatalog() = runBlocking { catalog.refresh() }

        val ids get() = (catalog.state as TalentCatalogState.Available).catalog.talents.map { it.id }
    }

    private fun pooled() = Env(pool.asCoroutineDispatcher())

    private fun waitUntil(what: String, condition: () -> Boolean) {
        val limit = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (!condition()) {
            if (System.nanoTime() > limit) throw AssertionError("Timed out: $what")
            Thread.sleep(5)
        }
    }

    private fun Env.settle() = waitUntil("reads finished") { catalog.activeLoads.get() == 0 }

    // --- states of the folder ---

    @Test
    fun theCatalogIsLoadingUntilTheFolderIsChecked() {
        val env = Env()
        assertEquals(TalentCatalogState.Loading, env.catalog.state)
    }

    @Test
    fun noFolderConfiguredIsANormalState_andReadsNothing() {
        val env = Env()
        env.catalog
        env.checkRoot()
        assertEquals(TalentCatalogState.RootNotConfigured, env.catalog.state)
        assertTrue(env.reader.reads.isEmpty())
    }

    @Test
    fun anInaccessibleFolderReadsNothing_andSaysWhy() {
        val env = Env()
        env.catalog
        env.configured(a, granted = false)
        env.checkRoot()
        assertEquals(TalentCatalogState.RootUnavailable(RootUnavailableReason.PermissionLost), env.catalog.state)

        env.access.permissions += idOf(a)
        env.access.folders.clear()
        env.checkRoot()
        assertEquals(TalentCatalogState.RootUnavailable(RootUnavailableReason.FolderUnavailable), env.catalog.state)
        assertTrue(env.reader.reads.isEmpty())
    }

    @Test
    fun anUnreadableFolderConfigurationIsReported() {
        val env = Env()
        env.catalog
        env.store.unreadable = true
        env.checkRoot()
        assertEquals(TalentCatalogState.RootUnavailable(RootUnavailableReason.ConfigurationUnreadable), env.catalog.state)
    }

    // --- states of the file ---

    @Test
    fun aValidFileGivesTheCatalog_readAtTheExpectedPathWithTheSizeLimit() {
        val env = Env()
        env.catalog
        env.configured(a)
        env.reader.results[a] = file("gamma", "alpha", "beta")
        env.checkRoot()
        assertEquals(listOf("gamma", "alpha", "beta"), env.ids)
        assertEquals(listOf("referentiels", "talents.json"), env.reader.lastPath)
        assertEquals(1024 * 1024, env.reader.lastMaxBytes)
        assertFalse(env.catalog.isLoading)
    }

    @Test
    fun aCatalogCreatedAfterTheFolderWasCheckedStillLoads() {
        val env = Env()
        env.configured(a)
        env.reader.results[a] = file("alpha")
        env.checkRoot() // nobody is listening yet
        assertEquals(listOf("alpha"), env.ids) // the current state is delivered when the catalog starts listening
    }

    @Test
    fun anEmptyCatalogIsAvailable() {
        val env = Env()
        env.catalog
        env.configured(a)
        env.reader.results[a] = file()
        env.checkRoot()
        assertTrue(env.ids.isEmpty())
    }

    @Test
    fun aMissingFileIsToldApartFromAnInvalidOne() {
        val env = Env()
        env.catalog
        env.configured(a)
        env.checkRoot()
        assertEquals(TalentCatalogState.FileMissing, env.catalog.state)

        env.reader.results[a] = RootFileResult.Found("{ not json".toByteArray())
        env.refreshCatalog()
        assertEquals(CatalogProblemKind.NotJson, (env.catalog.state as TalentCatalogState.Invalid).problem.kind)
    }

    @Test
    fun everyKindOfReadFailureIsAnInvalidState() {
        val env = Env()
        env.catalog
        env.configured(a)
        fun kindFor(result: RootFileResult): CatalogProblemKind {
            env.reader.results[a] = result
            env.refreshCatalog()
            return (env.catalog.state as TalentCatalogState.Invalid).problem.kind
        }
        assertEquals(CatalogProblemKind.TooLarge, kindFor(RootFileResult.TooLarge))
        assertEquals(CatalogProblemKind.Unreadable, kindFor(RootFileResult.Unreadable))
        assertEquals(CatalogProblemKind.Ambiguous, kindFor(RootFileResult.Ambiguous("referentiels")))
        assertTrue((env.catalog.state as TalentCatalogState.Invalid).problem.message.contains("referentiels"))
    }

    @Test
    fun aFailingProviderNeverThrows() {
        val env = Env()
        env.catalog
        env.configured(a)
        env.reader.throwing = true
        env.checkRoot()
        assertEquals(CatalogProblemKind.Unreadable, (env.catalog.state as TalentCatalogState.Invalid).problem.kind)
    }

    // --- when the file is read again ---

    @Test
    fun aRecheckThatFindsTheSameFolderStateDoesNotReadAgain() {
        val env = Env()
        env.catalog
        env.configured(a)
        env.reader.results[a] = file("alpha")
        env.checkRoot()
        env.checkRoot()
        env.checkRoot()
        assertEquals(1, env.reader.reads.size)
    }

    @Test
    fun anExplicitRefreshReadsAgain_whateverTheCurrentState() {
        val env = Env()
        env.catalog
        env.configured(a)
        env.checkRoot()
        assertEquals(TalentCatalogState.FileMissing, env.catalog.state)

        env.reader.results[a] = file("alpha") // the file appears
        env.refreshCatalog()
        assertEquals(listOf("alpha"), env.ids)

        env.reader.results[a] = file("alpha", "beta") // and changes, while the catalog is valid
        env.refreshCatalog()
        assertEquals(listOf("alpha", "beta"), env.ids)
        assertEquals(3, env.reader.reads.size)
    }

    @Test
    fun aRefreshThatFindsANowInvalidFileReplacesTheValidCatalog() {
        val env = Env()
        env.catalog
        env.configured(a)
        env.reader.results[a] = file("alpha")
        env.checkRoot()
        env.reader.results[a] = RootFileResult.Found("[]".toByteArray())
        env.refreshCatalog()
        assertTrue(env.catalog.state is TalentCatalogState.Invalid)
    }

    @Test
    fun aRefreshChecksTheFolderToo_andReadsOnlyOnce() {
        val env = Env()
        env.catalog
        env.configured(a)
        env.access.folders.clear() // card removed
        env.checkRoot()
        assertTrue(env.catalog.state is TalentCatalogState.RootUnavailable)

        env.folder(a) // card back
        env.reader.results[a] = file("alpha")
        env.refreshCatalog() // the check finds a new state, which starts the read: no second read on top
        assertEquals(listOf("alpha"), env.ids)
        assertEquals(1, env.reader.reads.size)
    }

    @Test
    fun anUnavailableFolderAbandonsTheCatalog_andComingBackReadsAgain() {
        val env = Env()
        env.catalog
        env.configured(a)
        env.reader.results[a] = file("alpha")
        env.checkRoot()
        assertEquals(listOf("alpha"), env.ids)

        env.access.folders.clear()
        env.checkRoot()
        assertEquals(TalentCatalogState.RootUnavailable(RootUnavailableReason.FolderUnavailable), env.catalog.state)

        env.folder(a)
        env.reader.results[a] = file("beta") // the file changed meanwhile
        env.checkRoot()
        assertEquals(listOf("beta"), env.ids) // never the former one
        assertEquals(2, env.reader.reads.size)
    }

    // --- changing the folder ---

    @Test
    fun changingTheFolderShowsTheNewCatalog() {
        val env = Env()
        env.catalog
        env.configured(a)
        env.folder(b, granted = false)
        env.reader.results[a] = file("alpha")
        env.reader.results[b] = file("beta")
        env.checkRoot()
        assertEquals(listOf("alpha"), env.ids)
        env.select(b)
        assertEquals(listOf("beta"), env.ids)
    }

    @Test
    fun changingTheFolderNeverShowsTheFormerCatalogWhileTheNewOneLoads() {
        val env = pooled()
        env.catalog
        env.configured(a)
        env.folder(b, granted = false)
        env.reader.results[a] = file("alpha")
        env.reader.results[b] = file("beta")
        env.checkRoot()
        waitUntil("A loaded") { env.catalog.state is TalentCatalogState.Available }
        assertEquals(listOf("alpha"), env.ids)

        env.reader.gates[b] = CountDownLatch(1)
        env.select(b)
        assertEquals(TalentCatalogState.Loading, env.catalog.state) // not A's catalog
        assertTrue(env.catalog.isLoading)

        env.reader.gates[b]!!.countDown()
        waitUntil("B loaded") { env.catalog.state is TalentCatalogState.Available }
        assertEquals(listOf("beta"), env.ids)
        env.settle()
        assertFalse(env.catalog.isLoading)
    }

    @Test
    fun aSlowReadOfAFormerFolderNeverReplacesTheCurrentResult() {
        val env = pooled()
        env.catalog
        env.configured(a)
        env.folder(b, granted = false)
        env.reader.results[a] = file("alpha")
        env.reader.results[b] = file("beta")
        env.reader.gates[a] = CountDownLatch(1) // the read of A is stuck and cannot be interrupted
        env.checkRoot()
        waitUntil("read of A started") { env.reader.reads.contains(a) }

        env.select(b) // meanwhile the folder changes and B is read to the end
        waitUntil("B loaded") { env.catalog.state is TalentCatalogState.Available }
        assertEquals(listOf("beta"), env.ids)

        env.reader.gates[a]!!.countDown() // A finally answers, late
        env.settle()
        assertEquals(listOf("beta"), env.ids)
        assertFalse(env.catalog.isLoading)
    }

    @Test
    fun aSlowReadFinishingAfterTheFolderBecameUnavailableIsDiscarded() {
        val env = pooled()
        env.catalog
        env.configured(a)
        env.reader.results[a] = file("alpha")
        env.reader.gates[a] = CountDownLatch(1)
        env.checkRoot()
        waitUntil("read started") { env.reader.reads.size == 1 }

        env.access.folders.clear() // the folder goes away while the read is stuck
        env.checkRoot()
        assertTrue(env.catalog.state is TalentCatalogState.RootUnavailable)
        env.reader.gates[a]!!.countDown() // the stuck read now ends with a perfectly valid catalog
        env.settle()

        // If that late result had been kept, it would show as soon as the folder is back, before any new read.
        env.reader.gates[a] = CountDownLatch(1)
        env.folder(a)
        env.checkRoot()
        waitUntil("second read started") { env.reader.reads.size == 2 }
        assertEquals(TalentCatalogState.Loading, env.catalog.state)
        env.reader.gates[a]!!.countDown()
        waitUntil("reloaded") { env.catalog.state is TalentCatalogState.Available }
    }

    @Test
    fun aRefreshOnTheSameFolderKeepsTheCatalogUntilTheNewResultArrives() {
        val env = pooled()
        env.catalog
        env.configured(a)
        env.reader.results[a] = file("alpha")
        env.checkRoot()
        waitUntil("loaded") { env.catalog.state is TalentCatalogState.Available }

        env.reader.gates[a] = CountDownLatch(1)
        env.reader.results[a] = file("alpha", "beta")
        env.refreshCatalog()
        assertTrue(env.catalog.isLoading)
        assertEquals(listOf("alpha"), env.ids) // same folder: the shown catalog is not another folder's

        env.reader.gates[a]!!.countDown()
        waitUntil("refreshed") { env.catalog.state == TalentCatalogState.Available(TalentCatalog(1, listOf(
            TalentDefinition("alpha", "N-alpha", "D-alpha"), TalentDefinition("beta", "N-beta", "D-beta")))) }
        env.settle()
        assertFalse(env.catalog.isLoading)
        assertNotNull(env.reader.lastPath)
    }
}
