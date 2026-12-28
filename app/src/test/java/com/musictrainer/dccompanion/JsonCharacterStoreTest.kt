package com.musictrainer.dccompanion

import com.musictrainer.dccompanion.persistence.CharacterCollectionDto
import com.musictrainer.dccompanion.persistence.CharacterDto
import com.musictrainer.dccompanion.persistence.JsonCharacterStore
import com.musictrainer.dccompanion.persistence.LoadResult
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class JsonCharacterStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private val file get() = File(folder.root, "characters.json")
    private fun store() = JsonCharacterStore(file)

    private fun dto(vararg c: CharacterDto, nextId: Int = 10) = CharacterCollectionDto(1, nextId, c.toList())
    private val minou = CharacterDto(3, "Minou \"le brave\"", 3, 2, 4, 2, 1)

    @Test
    fun missingFileMeansFirstUse() = runTest {
        assertEquals(LoadResult.Missing, store().load())
    }

    @Test
    fun saveThenLoadRoundTrip() = runTest {
        val s = store()
        val original = dto(minou, CharacterDto(7, "Bob", 6, 6, 6, 12, 0), nextId = 42)
        assertTrue(s.save(original).isSuccess)
        assertEquals(LoadResult.Loaded(original), store().load()) // fresh instance: really read from disk
    }

    @Test
    fun emptyCollectionIsSavedAndReloaded() = runTest {
        val s = store()
        assertTrue(s.save(dto(nextId = 5)).isSuccess)
        assertEquals(LoadResult.Loaded(dto(nextId = 5)), s.load())
    }

    @Test
    fun successiveSavesKeepLatestAndLeaveNoTempFile() = runTest {
        val s = store()
        s.save(dto(minou, nextId = 4))
        s.save(dto(minou.copy(heart = 0), nextId = 4))
        s.save(dto(nextId = 4))
        assertEquals(LoadResult.Loaded(dto(nextId = 4)), s.load())
        assertEquals(listOf("characters.json"), folder.root.list()!!.toList())
    }

    private suspend fun assertFailedAndPreserved(content: String) {
        file.writeText(content)
        assertTrue(store().load() is LoadResult.Failed)
        assertEquals(content, file.readText())
    }

    @Test
    fun corruptedFileFailsAndIsPreserved() = runTest { assertFailedAndPreserved("{ not json") }

    @Test
    fun emptyFileFailsAndIsPreserved() = runTest { assertFailedAndPreserved("") }

    @Test
    fun missingFieldFails() = runTest {
        assertFailedAndPreserved("""{"version":1,"nextId":2,"characters":[{"id":1,"name":"A"}]}""")
    }

    @Test
    fun incompatibleVersionFails() = runTest {
        // Version 2 is now the current format; 3 is a future/unknown one.
        assertFailedAndPreserved("""{"version":3,"nextId":1,"characters":[]}""")
    }

    @Test
    fun inconsistentDataFails() = runTest {
        // heart 9 > max 4, then nextId not greater than an id
        assertFailedAndPreserved(
            """{"version":1,"nextId":2,"characters":[{"id":1,"name":"A","strong":2,"smart":2,"cute":1,"heart":9,"friendship":0}]}"""
        )
        assertFailedAndPreserved(
            """{"version":1,"nextId":1,"characters":[{"id":1,"name":"A","strong":2,"smart":2,"cute":1,"heart":1,"friendship":0}]}"""
        )
    }

    @Test
    fun unreadableFileIsAReadFailure() = runTest {
        file.mkdir() // a directory where the file should be: reading throws
        assertTrue(store().load() is LoadResult.Failed)
        assertTrue(file.isDirectory)
    }

    @Test
    fun writeFailureIsReportedAndKeepsPreviousFile() = runTest {
        val s = store()
        s.save(dto(minou))
        val before = file.readText()
        File(folder.root, "characters.json.tmp").mkdir() // blocks the temp file
        assertTrue(s.save(dto(nextId = 99)).isFailure)
        assertEquals(before, file.readText())
        assertEquals(LoadResult.Loaded(dto(minou)), s.load())
    }

    @Test
    fun saveIntoMissingDirectoryFails() = runTest {
        val s = JsonCharacterStore(File(folder.root, "nope/characters.json"))
        assertTrue(s.save(dto()).isFailure)
        assertFalse(File(folder.root, "nope").exists())
    }
}
