package com.musictrainer.dccompanion

import com.musictrainer.dccompanion.persistence.CharacterCollectionDto
import com.musictrainer.dccompanion.persistence.CharacterDto
import com.musictrainer.dccompanion.persistence.JsonCharacterStore
import com.musictrainer.dccompanion.persistence.LoadResult
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** characters.json: version 1 (no template reference) -> version 2 (optional templateId). */
@OptIn(ExperimentalCoroutinesApi::class)
class CharacterStoreMigrationTest {
    @get:Rule val folder = TemporaryFolder()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private val file get() = File(folder.root, "characters.json")

    private val v1Json = """
        {"version":1,"nextId":6,"characters":[
          {"id":2,"name":"Minou","strong":3,"smart":2,"cute":4,"heart":2,"friendship":1},
          {"id":5,"name":"Bob","strong":6,"smart":6,"cute":6,"heart":12,"friendship":0}
        ]}
    """.trimIndent()

    @Test
    fun version1FileLoadsAsManualCharactersWithoutLosingData() = runTest {
        file.writeText(v1Json)
        val loaded = (JsonCharacterStore(file).load() as LoadResult.Loaded).collection
        assertEquals(6, loaded.nextId)
        assertEquals(
            listOf(
                CharacterDto(2, "Minou", 3, 2, 4, heart = 2, friendship = 1, templateId = null),
                CharacterDto(5, "Bob", 6, 6, 6, heart = 12, friendship = 0, templateId = null),
            ),
            loaded.characters
        )
        assertTrue(loaded.characters.all { it.templateId == null })
    }

    @Test
    fun viewModelKeepsIdsPointsAndNextIdAndUpgradesFormatOnNextSave() = runTest {
        file.writeText(v1Json)
        val vm = CharactersViewModel(JsonCharacterStore(file, UnconfinedTestDispatcher()))
        assertEquals(LoadStatus.Ready, vm.loadStatus)
        assertEquals(listOf(2, 5), vm.characters.map { it.id })
        assertEquals(listOf(2, 12), vm.characters.map { it.heart })
        assertEquals(listOf(1, 0), vm.characters.map { it.friendship })
        assertTrue(vm.characters.all { it.templateId == null })
        assertEquals(v1Json, file.readText()) // loading alone never rewrites the file

        vm.onHeartChanged(2, +1)
        assertEquals(CharacterCollectionDto.CURRENT_VERSION, JSONObject(file.readText()).getInt("version"))
        vm.onCharacterAdded("Nouveau", 1, 1, 1)
        assertEquals(6, vm.characters.last().id) // nextId preserved across the migration

        val reloaded = CharactersViewModel(JsonCharacterStore(file, UnconfinedTestDispatcher()))
        assertEquals(listOf(2, 5, 6), reloaded.characters.map { it.id })
        assertEquals(3, reloaded.characters[0].heart)
    }

    @Test
    fun version2RoundTripKeepsTemplateReference() = runTest {
        val s = JsonCharacterStore(file)
        val dto = CharacterCollectionDto(
            2, 9, listOf(CharacterDto(1, "A", 2, 2, 2, 4, 2, templateId = testUuid(7).toString()), CharacterDto(2, "B", 1, 1, 1, 2, 1))
        )
        assertTrue(s.save(dto).isSuccess)
        assertEquals(LoadResult.Loaded(dto), JsonCharacterStore(file).load())
        val written = JSONObject(file.readText()).getJSONArray("characters")
        assertEquals(testUuid(7).toString(), written.getJSONObject(0).getString("templateId"))
        assertTrue(written.getJSONObject(1).isNull("templateId")) // manual character: reference absent
    }

    @Test
    fun templateFieldInAVersion1FileIsIgnored() = runTest {
        file.writeText(
            """{"version":1,"nextId":2,"characters":[{"id":1,"name":"A","strong":2,"smart":2,"cute":1,"heart":1,"friendship":0,"templateId":3}]}"""
        )
        // Version 1 never had references: the field is ignored, the character is read as manual.
        val loaded = (JsonCharacterStore(file).load() as LoadResult.Loaded).collection
        assertNull(loaded.characters.single().templateId)
    }

    @Test
    fun sameTemplateUsedByTwoCharactersIsRejectedAndPreserved() = runTest {
        val content =
            """{"version":2,"nextId":3,"characters":[
              {"id":1,"name":"A","strong":2,"smart":2,"cute":1,"heart":1,"friendship":0,"templateId":"${testUuid(3)}"},
              {"id":2,"name":"B","strong":2,"smart":2,"cute":1,"heart":1,"friendship":0,"templateId":"${testUuid(3)}"}]}"""
        file.writeText(content)
        assertTrue(JsonCharacterStore(file).load() is LoadResult.Failed)
        assertEquals(content, file.readText())
    }

    @Test
    fun malformedTemplateIdIsRejectedAndPreserved() = runTest {
        // e.g. a numeric reference from the discarded numeric-id format
        val content =
            """{"version":2,"nextId":2,"characters":[{"id":1,"name":"A","strong":2,"smart":2,"cute":1,"heart":1,"friendship":0,"templateId":3}]}"""
        file.writeText(content)
        assertTrue(JsonCharacterStore(file).load() is LoadResult.Failed)
        assertEquals(content, file.readText())
    }

    @Test
    fun futureVersionIsRejectedAndPreserved() = runTest {
        val content = """{"version":4,"nextId":1,"characters":[]}"""
        file.writeText(content)
        assertTrue(JsonCharacterStore(file).load() is LoadResult.Failed)
        assertEquals(content, file.readText())
    }
}
