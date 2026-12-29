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

    private val file get() = File(folder.root, "chatons.json")
    private fun store() = JsonCharacterStore(file)

    private fun dto(vararg c: Character) = CharacterCollectionDto.of(c.toList())
    private val u1 = testUuid(1).toString()

    @Test
    fun missingFileMeansNoCollectionYet() = runTest {
        assertEquals(LoadResult.Missing, store().load())
    }

    @Test
    fun saveThenLoadRoundTripKeepsAvailableAssignedAndInPlay() = runTest {
        val original = dto(
            availableChaton(1, "Minou \"le brave\""), assignedChaton(2, "Alice"), assignedChaton(3, "Bob", inPlay = true)
        )
        assertTrue(store().save(original).isSuccess)
        assertEquals(LoadResult.Loaded(original), store().load()) // fresh instance: really read from disk
    }

    @Test
    fun anAvailableChatonHasNoPlayerInTheFile() = runTest {
        store().save(dto(availableChaton(1)))
        assertFalse(file.readText().contains("playerName"))
    }

    @Test
    fun emptyCollectionIsSavedAndReloaded() = runTest {
        assertTrue(store().save(dto()).isSuccess)
        assertEquals(LoadResult.Loaded(dto()), store().load())
    }

    @Test
    fun successiveSavesKeepLatestAndLeaveNoTempFile() = runTest {
        val s = store()
        s.save(dto(availableChaton(1)))
        s.save(dto(assignedChaton(1)))
        s.save(dto())
        assertEquals(LoadResult.Loaded(dto()), s.load())
        assertEquals(listOf("chatons.json"), folder.root.list()!!.toList())
    }

    private suspend fun assertFailedAndPreserved(content: String) {
        file.writeText(content)
        assertTrue(store().load() is LoadResult.Failed)
        assertEquals(content, file.readText())
    }

    private fun json(vararg chars: String, version: Int = 1) = """{"version":$version,"characters":[${chars.joinToString(",")}]}"""
    private fun row(id: String = u1, qualities: String = """"strong":2,"smart":2,"cute":1""", heart: Int = 1, friendship: Int = 0,
                    extra: String = ""","inPlay":false""") =
        """{"id":"$id","name":"A",$qualities,"heart":$heart,"friendship":$friendship$extra}"""

    @Test
    fun corruptedFileFailsAndIsPreserved() = runTest { assertFailedAndPreserved("{ not json") }

    @Test
    fun emptyFileFailsAndIsPreserved() = runTest { assertFailedAndPreserved("") }

    @Test
    fun unsupportedVersionFailsAndIsPreserved() = runTest {
        assertFailedAndPreserved(withBp(3, bp()))
        assertFailedAndPreserved(withBp(0, bp()))
    }

    private fun bp(name: String = "\"Sac\"", capacity: String = "5", items: String = "[]") =
        ""","backpack":{"name":$name,"capacity":$capacity,"items":$items}"""

    private fun withBp(version: Int, extra: String) = json(row(extra = ""","inPlay":false$extra"""), version = version)
    private fun v2(extra: String) = withBp(2, extra)

    @Test
    fun backpackRoundTripKeepsNameCapacityAndOrderedItems() = runTest {
        val c = availableChaton(1).withBackpack(Backpack("Besace \"X\"", 7, listOf("b", "a", "b", "élément, long\nsur deux lignes")))
        assertTrue(store().save(dto(c, availableChaton(2))).isSuccess)
        assertEquals(LoadResult.Loaded(dto(c, availableChaton(2))), store().load())
        assertTrue(file.readText().contains("\"version\":2"))
    }

    @Test
    fun aBackpackOf50ItemsRoundTrips() = runTest {
        val items = List(50) { "objet ${it + 1}" }
        val c = availableChaton(1).withBackpack(Backpack("Malle", 50, items))
        assertTrue(store().save(dto(c)).isSuccess)
        val loaded = (store().load() as LoadResult.Loaded).collection.toDomain().single()
        assertEquals(items, loaded.backpack.items)
        assertEquals(50, loaded.backpack.capacity)
    }

    @Test
    fun version1FileLoadsWithDefaultEmptyBackpacksAndIsNotRewritten() = runTest {
        val content = json(row(), row(id = testUuid(2).toString(), extra = ""","playerName":"Alice","inPlay":true"""))
        file.writeText(content)
        val loaded = (store().load() as LoadResult.Loaded).collection
        assertEquals(1, loaded.version)
        assertTrue(loaded.toDomain().all { it.backpack == Backpack.default() })
        assertEquals(content, file.readText()) // reading never migrates the file
    }

    @Test
    fun incompleteOrInvalidVersion2FileFailsAndIsPreserved() = runTest {
        assertFailedAndPreserved(json(row(), version = 2)) // backpack missing: a corruption in v2, not a default
        assertFailedAndPreserved(v2(""","backpack":null"""))
        assertFailedAndPreserved(v2(""","backpack":{"capacity":5,"items":[]}"""))
        assertFailedAndPreserved(v2(""","backpack":{"name":"S","items":[]}"""))
        assertFailedAndPreserved(v2(""","backpack":{"name":"S","capacity":5}"""))
        assertFailedAndPreserved(v2(bp(name = "3")))        // wrong types are not coerced
        assertFailedAndPreserved(v2(bp(capacity = "\"5\"")))
        assertFailedAndPreserved(v2(bp(items = "[1]")))
        assertFailedAndPreserved(v2(bp(items = "\"x\"")))
        assertFailedAndPreserved(v2(bp(name = "\"  \"")))  // invariants are not repaired
        assertFailedAndPreserved(v2(bp(name = "\" S\"")))
        assertFailedAndPreserved(v2(bp(capacity = "0")))
        assertFailedAndPreserved(v2(bp(capacity = "-1")))
        assertFailedAndPreserved(v2(bp(capacity = "2", items = "[\"a\",\"b\",\"c\"]")))
        assertFailedAndPreserved(v2(bp(items = "[\"\"]")))
        assertFailedAndPreserved(v2(bp(items = "[\" a\"]")))
    }

    @Test
    fun backpackInAVersion1FileFailsAndIsPreserved() = runTest {
        assertFailedAndPreserved(json(row(extra = ""","inPlay":false${bp()}""")))
    }

    @Test
    fun invalidDataFailsAndIsPreserved() = runTest {
        assertFailedAndPreserved(json(row(qualities = """"strong":0,"smart":2,"cute":1""")))
        assertFailedAndPreserved(json(row(heart = 9)))
        assertFailedAndPreserved(json(row(id = "not-a-uuid")))
        assertFailedAndPreserved(json(row(id = "1-1-1-1-1")))
        assertFailedAndPreserved(json(row(extra = "")))  // inPlay missing
    }

    @Test
    fun inPlayWithoutPlayerFailsAndIsPreserved() = runTest {
        assertFailedAndPreserved(json(row(extra = ""","inPlay":true""")))
    }

    @Test
    fun duplicateIdsFailAndArePreserved() = runTest {
        assertFailedAndPreserved(json(row(), row(id = u1.uppercase())))
    }

    @Test
    fun aPlayerOnTwoChatonsFailsAndIsPreserved() = runTest {
        val a = row(id = testUuid(1).toString(), extra = ""","playerName":"Alice","inPlay":true""")
        val b = row(id = testUuid(2).toString(), extra = ""","playerName":" ALICE","inPlay":false""")
        assertFailedAndPreserved(json(a, b))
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
        s.save(dto(availableChaton(1)))
        val before = file.readText()
        File(folder.root, "chatons.json.tmp").mkdir() // blocks the temp file
        assertTrue(s.save(dto()).isFailure)
        assertEquals(before, file.readText())
        assertEquals(LoadResult.Loaded(dto(availableChaton(1))), s.load())
    }

    @Test
    fun saveIntoMissingDirectoryFails() = runTest {
        val s = JsonCharacterStore(File(folder.root, "nope/chatons.json"))
        assertTrue(s.save(dto()).isFailure)
        assertFalse(File(folder.root, "nope").exists())
    }

    @Test
    fun dtoOfDomainAndBackIsIdentity() {
        val list = listOf(availableChaton(1), assignedChaton(2, inPlay = true))
        assertEquals(list, CharacterCollectionDto.of(list).toDomain())
        assertEquals(CharacterDto.of(list[0]).toDomain(), list[0])
    }
}
