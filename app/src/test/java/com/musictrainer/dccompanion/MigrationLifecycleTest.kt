package com.musictrainer.dccompanion

import com.musictrainer.dccompanion.persistence.CharacterCollectionDto
import com.musictrainer.dccompanion.persistence.JsonCharacterStore
import com.musictrainer.dccompanion.persistence.JsonLegacyDataSource
import com.musictrainer.dccompanion.persistence.LegacyReadResult
import com.musictrainer.dccompanion.persistence.LoadResult
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * One-time migration as seen from the manager (fictitious data only): validated before the first atomic write,
 * usable only once that write is confirmed, former files never modified, and chatons.json — once it exists —
 * is the only source of truth, never silently replaced by the former files.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MigrationLifecycleTest {
    @get:Rule val folder = TemporaryFolder()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private var counter = 8000
    private val newId: () -> UUID = { testUuid(counter++) }

    private val formerData = LegacyReadResult.Found(
        listOf(legacyChar(1, "Alice", templateId = testUuid(10), heart = 2), legacyChar(2, "Bob")),
        listOf(legacyTemplate(10), legacyTemplate(11)),
    )

    private fun manager(store: FakeCharacterStore, legacy: FakeLegacyDataSource) = testManager(store, legacy, newId)

    @Test
    fun nominalMigrationWritesOnceThenBecomesUsable() {
        val store = FakeCharacterStore()
        val legacy = FakeLegacyDataSource(formerData)
        val m = manager(store, legacy)
        assertEquals(LoadStatus.Ready, m.loadStatus)
        assertEquals(3, m.characters.size)
        assertEquals(2, m.characters.count { it.isInPlay })
        assertEquals(1, m.characters.count { it.isAvailable })
        assertEquals(1, store.saved.size) // the initial atomic write
        assertEquals(CharacterCollectionDto.of(m.characters), store.saved.single())
        assertTrue(m.isConfirmedOnDisk)
        assertFalse(m.saveFailed)
    }

    @Test
    fun theCollectionIsNotUsableUntilTheInitialWriteIsConfirmed() {
        val store = FakeCharacterStore().also { it.control.hold = true }
        val m = manager(store, FakeLegacyDataSource(formerData))
        assertEquals(LoadStatus.Loading, m.loadStatus)
        assertTrue(m.characters.isEmpty())
        assertFalse(m.onCharacterCreated("X", 2, 2, 2)) // refused while migrating
        store.control.pending.single().succeed()
        assertEquals(LoadStatus.Ready, m.loadStatus)
        assertEquals(3, m.characters.size)
    }

    @Test
    fun aFailedInitialWriteKeepsTheCollectionUnavailableAndAllowsARetry() {
        val store = FakeCharacterStore().also { it.saveFailure = IOException("disk full") }
        val legacy = FakeLegacyDataSource(formerData)
        val m = manager(store, legacy)
        assertTrue(m.loadStatus is LoadStatus.Failed)
        assertTrue(m.characters.isEmpty())
        assertTrue(store.saved.isEmpty())
        assertFalse(m.onCharacterCreated("X", 2, 2, 2))
        store.saveFailure = null
        m.onRetryLoad()
        assertEquals(LoadStatus.Ready, m.loadStatus)
        assertEquals(3, m.characters.size)
        assertEquals(1, store.saved.size)
    }

    @Test
    fun duplicatePlayersBlockTheMigrationAndNothingIsWritten() {
        val store = FakeCharacterStore()
        val legacy = FakeLegacyDataSource(
            LegacyReadResult.Found(listOf(legacyChar(1, "Alice"), legacyChar(2, " alice ")), listOf(legacyTemplate(10)))
        )
        val m = manager(store, legacy)
        val status = m.loadStatus as LoadStatus.Failed
        assertTrue(status.message.contains("même joueuse"))
        assertTrue(m.characters.isEmpty())
        assertTrue(store.saved.isEmpty()) // chatons.json is not created
        // Nothing is silently deleted, merged or renamed: the former data is still what it was.
        assertEquals(2, (legacy.result as LegacyReadResult.Found).characters.size)
        // Retrying does not "fix" anything by itself.
        m.onRetryLoad()
        assertTrue(m.loadStatus is LoadStatus.Failed)
        assertTrue(store.saved.isEmpty())
    }

    @Test
    fun unreadableFormerDataBlocksTheMigrationAndNothingIsWritten() {
        val store = FakeCharacterStore()
        val m = manager(store, FakeLegacyDataSource(LegacyReadResult.Failed(IOException("corrupt"))))
        assertTrue(m.loadStatus is LoadStatus.Failed)
        assertTrue(store.saved.isEmpty())
    }

    @Test
    fun noFormerDataMeansFirstUseWithAnEmptyCollectionAndNoWrite() {
        val store = FakeCharacterStore()
        val m = manager(store, FakeLegacyDataSource(LegacyReadResult.Absent))
        assertEquals(LoadStatus.Ready, m.loadStatus)
        assertTrue(m.characters.isEmpty())
        assertTrue(store.saved.isEmpty())
        m.onCharacterCreated("Pixel", 2, 2, 2)
        assertEquals(1, store.saved.size) // the first change creates chatons.json
    }

    @Test
    fun anExistingChatonsFileIsTheOnlySourceOfTruth() {
        val store = FakeCharacterStore(LoadResult.Loaded(CharacterCollectionDto.of(listOf(availableChaton(1)))))
        val legacy = FakeLegacyDataSource(formerData)
        val m = manager(store, legacy)
        assertEquals(listOf(testUuid(1)), m.characters.map { it.id })
        assertEquals(0, legacy.readCount) // the former files are not even read
        assertTrue(store.saved.isEmpty())
    }

    @Test
    fun anUnreadableChatonsFileNeverFallsBackToTheFormerFiles() {
        val store = FakeCharacterStore(LoadResult.Failed(RuntimeException("corrupt")))
        val legacy = FakeLegacyDataSource(formerData)
        val m = manager(store, legacy)
        assertTrue(m.loadStatus is LoadStatus.Failed)
        assertTrue(m.characters.isEmpty())
        m.onRetryLoad()
        assertTrue(m.loadStatus is LoadStatus.Failed)
        assertEquals(0, legacy.readCount)
        assertTrue(store.saved.isEmpty())
        assertFalse(m.onCharacterCreated("X", 2, 2, 2))
    }

    @Test
    fun afterMigrationARestartReadsOnlyChatonsJson() {
        val store = FakeCharacterStore()
        manager(store, FakeLegacyDataSource(formerData))
        val written = store.saved.single()
        // "Restart": a new manager over what is now on disk, with the former files still present.
        val store2 = FakeCharacterStore(LoadResult.Loaded(written))
        val legacy2 = FakeLegacyDataSource(formerData)
        val m2 = manager(store2, legacy2)
        assertEquals(written.toDomain(), m2.characters.toList())
        assertEquals(0, legacy2.readCount)
    }

    @Test
    fun migratedDataIsPreservedThroughAssignmentRemovalAndReturnToPlay() {
        val m = manager(FakeCharacterStore(), FakeLegacyDataSource(formerData))
        val alice = m.characters.first { it.playerName == "Alice" }
        assertEquals(testUuid(10), alice.id)
        assertEquals(2, alice.heart)
        m.onRemovedFromPlay(alice.id)
        m.onPutInPlay(alice.id)
        assertEquals(alice, m.characters.first { it.id == alice.id })
        assertEquals(AssignResult.Done, m.onCharacterAssigned(testUuid(11), "Carole"))
        m.onCharacterCreated("Nouveau", 2, 2, 2)
        val created = m.characters.last()
        assertEquals(AssignResult.PlayerNameTaken, m.onCharacterAssigned(created.id, "ALICE"))
    }

    // --- with real files: the former files stay byte-for-byte identical ---

    @Test
    fun realFilesMigrationLeavesFormerFilesUntouchedAndCreatesChatonsJson() = runTest {
        val chars = File(folder.root, "characters.json")
        val templates = File(folder.root, "characterTemplates.json")
        val u10 = testUuid(10)
        chars.writeText("""{"version":3,"nextId":3,"characters":[{"id":2,"name":"Pixel","strong":3,"smart":2,"cute":4,"heart":2,"friendship":1,"templateId":"$u10","playerName":"Alice"}]}""")
        templates.writeText("""{"version":1,"templates":[{"id":"$u10","name":"Pixel","strong":3,"smart":2,"cute":4},{"id":"${testUuid(11)}","name":"Libre","strong":1,"smart":1,"cute":1}]}""")
        val charsBefore = chars.readBytes()
        val templatesBefore = templates.readBytes()

        val m = testManager(
            JsonCharacterStore(File(folder.root, "chatons.json"), Dispatchers.Main), // runs synchronously under the test dispatcher
            JsonLegacyDataSource(chars, templates, Dispatchers.Main), newId
        )
        assertEquals(LoadStatus.Ready, m.loadStatus)
        assertEquals(2, m.characters.size)
        assertTrue(File(folder.root, "chatons.json").exists())
        assertTrue(charsBefore.contentEquals(chars.readBytes()))
        assertTrue(templatesBefore.contentEquals(templates.readBytes()))
        // What is on disk is exactly the in-memory collection.
        val onDisk = JsonCharacterStore(File(folder.root, "chatons.json")).load() as LoadResult.Loaded
        assertEquals(m.characters.toList(), onDisk.collection.toDomain())
    }
}
