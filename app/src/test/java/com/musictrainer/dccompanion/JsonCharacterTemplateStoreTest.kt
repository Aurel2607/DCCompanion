package com.musictrainer.dccompanion

import com.musictrainer.dccompanion.persistence.CharacterTemplateCollectionDto
import com.musictrainer.dccompanion.persistence.CharacterTemplateDto
import com.musictrainer.dccompanion.persistence.JsonCharacterTemplateStore
import com.musictrainer.dccompanion.persistence.TemplateLoadResult
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class JsonCharacterTemplateStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private val file get() = File(folder.root, "characterTemplates.json")
    private fun store() = JsonCharacterTemplateStore(file)

    private fun dto(vararg t: CharacterTemplateDto) = CharacterTemplateCollectionDto(1, t.toList())
    private val minou = CharacterTemplateDto(testUuid(3).toString(), "Minou \"le brave\"", 3, 2, 4)
    private val u1 = testUuid(1).toString()

    @Test
    fun missingFileMeansFirstUse() = runTest {
        assertEquals(TemplateLoadResult.Missing, store().load())
    }

    @Test
    fun saveThenLoadRoundTripKeepsUuids() = runTest {
        val original = dto(minou, CharacterTemplateDto(testUuid(7).toString(), "Bob", 6, 6, 6))
        assertTrue(store().save(original).isSuccess)
        assertEquals(TemplateLoadResult.Loaded(original), store().load()) // fresh instance: really read from disk
    }

    @Test
    fun emptyLibraryIsSavedAndReloaded() = runTest {
        assertTrue(store().save(dto()).isSuccess)
        assertEquals(TemplateLoadResult.Loaded(dto()), store().load())
    }

    @Test
    fun successiveSavesKeepLatestAndLeaveNoTempFile() = runTest {
        val s = store()
        s.save(dto(minou))
        s.save(dto(minou.copy(name = "Autre")))
        s.save(dto())
        assertEquals(TemplateLoadResult.Loaded(dto()), s.load())
        assertEquals(listOf("characterTemplates.json"), folder.root.list()!!.toList())
    }

    private suspend fun assertFailedAndPreserved(content: String) {
        file.writeText(content)
        assertTrue(store().load() is TemplateLoadResult.Failed)
        assertEquals(content, file.readText())
    }

    @Test
    fun corruptedAndEmptyFilesFailAndArePreserved() = runTest {
        assertFailedAndPreserved("{ not json")
        assertFailedAndPreserved("")
    }

    @Test
    fun missingFieldFails() = runTest {
        assertFailedAndPreserved("""{"version":1,"templates":[{"id":"$u1","name":"A"}]}""")
    }

    @Test
    fun incompatibleVersionFails() = runTest {
        assertFailedAndPreserved("""{"version":2,"templates":[]}""")
    }

    @Test
    fun inconsistentDataFails() = runTest {
        assertFailedAndPreserved( // quality out of range
            """{"version":1,"templates":[{"id":"$u1","name":"A","strong":7,"smart":2,"cute":1}]}"""
        )
        assertFailedAndPreserved( // duplicate ids
            """{"version":1,"templates":[{"id":"$u1","name":"A","strong":2,"smart":2,"cute":1},{"id":"$u1","name":"B","strong":2,"smart":2,"cute":1}]}"""
        )
        assertFailedAndPreserved( // not a UUID
            """{"version":1,"templates":[{"id":"not-a-uuid","name":"A","strong":2,"smart":2,"cute":1}]}"""
        )
    }

    @Test
    fun numericIdsFromTheDiscardedFormatAreRefusedAndPreserved() = runTest {
        assertFailedAndPreserved(
            """{"version":1,"nextId":2,"templates":[{"id":1,"name":"A","strong":2,"smart":2,"cute":1}]}"""
        )
    }

    @Test
    fun unreadableFileIsAReadFailureAndNotOverwritten() = runTest {
        file.mkdir()
        assertTrue(store().load() is TemplateLoadResult.Failed)
        assertTrue(file.isDirectory)
    }

    @Test
    fun writeFailureIsReportedAndKeepsPreviousFile() = runTest {
        val s = store()
        s.save(dto(minou))
        val before = file.readText()
        File(folder.root, "characterTemplates.json.tmp").mkdir()
        assertTrue(s.save(dto()).isFailure)
        assertEquals(before, file.readText())
        assertEquals(TemplateLoadResult.Loaded(dto(minou)), s.load())
    }
}
