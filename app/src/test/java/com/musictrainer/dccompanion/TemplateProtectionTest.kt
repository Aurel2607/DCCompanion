package com.musictrainer.dccompanion

import com.musictrainer.dccompanion.persistence.CharacterCollectionDto
import com.musictrainer.dccompanion.persistence.CharacterDto
import com.musictrainer.dccompanion.persistence.CharacterTemplateCollectionDto
import com.musictrainer.dccompanion.persistence.CharacterTemplateDto
import com.musictrainer.dccompanion.persistence.LoadResult
import com.musictrainer.dccompanion.persistence.TemplateLoadResult
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The two ViewModels wired the way Root does it: only data crosses between them. */
@OptIn(ExperimentalCoroutinesApi::class)
class TemplateProtectionTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private val minouId = testUuid(50)
    private val templateFile = CharacterTemplateCollectionDto(
        1, listOf(CharacterTemplateDto(minouId.toString(), "Minou", 3, 2, 4))
    )
    private fun groupWithMinou() = CharacterCollectionDto(
        CharacterCollectionDto.CURRENT_VERSION, 2,
        listOf(CharacterDto(1, "Minou", 3, 2, 4, 5, 4, templateId = minouId.toString()))
    )

    private fun templatesVm(store: FakeCharacterTemplateStore = FakeCharacterTemplateStore(TemplateLoadResult.Loaded(templateFile))) =
        CharacterTemplatesViewModel(store)

    @Test
    fun cannotDeleteWhileGroupIsLoading() {
        val groupStore = FakeCharacterStore(LoadResult.Loaded(groupWithMinou())).apply { loadGate = CompletableDeferred() }
        val group = CharactersViewModel(groupStore)
        val templatesStore = FakeCharacterTemplateStore(TemplateLoadResult.Loaded(templateFile))
        val library = templatesVm(templatesStore)

        assertEquals(TemplatesInPlay.Unknown, group.templatesInPlay)
        assertFalse(library.onTemplateDeleted(minouId, group.templatesInPlay))
        assertEquals(1, library.templates.size)
        assertTrue(templatesStore.saved.isEmpty())

        groupStore.loadGate!!.complete(Unit)
        assertEquals(TemplatesInPlay.Known(setOf(minouId)), group.templatesInPlay)
        assertFalse(library.onTemplateDeleted(minouId, group.templatesInPlay)) // now known: in play
    }

    @Test
    fun cannotDeleteWhenGroupCannotBeRead() {
        val group = CharactersViewModel(FakeCharacterStore(LoadResult.Failed(IOException("corrupt"))))
        val library = templatesVm()
        assertEquals(TemplatesInPlay.Unknown, group.templatesInPlay)
        assertFalse(library.onTemplateDeleted(minouId, group.templatesInPlay))
        assertEquals(1, library.templates.size)
    }

    @Test
    fun deletionAllowedOnceGroupIsKnownAndTemplateNotInPlay() {
        val group = CharactersViewModel(FakeCharacterStore(LoadResult.Missing))
        val library = templatesVm()
        assertEquals(TemplatesInPlay.Known(emptySet()), group.templatesInPlay)
        assertTrue(library.onTemplateDeleted(minouId, group.templatesInPlay))
        assertTrue(library.templates.isEmpty())
    }

    @Test
    fun retryingAFailedGroupLoadRestoresKnowledge() {
        val groupStore = FakeCharacterStore(LoadResult.Failed(IOException("boom")))
        val group = CharactersViewModel(groupStore)
        groupStore.loadResult = LoadResult.Loaded(groupWithMinou())
        group.onRetryLoad()
        assertEquals(TemplatesInPlay.Known(setOf(minouId)), group.templatesInPlay)
    }

    @Test
    fun recreatedCatalogCannotCollideWithReferencesOfTheActiveGroup() {
        // The library file was lost: a brand new catalogue is built while the group still references the old sheet.
        val group = CharactersViewModel(FakeCharacterStore(LoadResult.Loaded(groupWithMinou())))
        val lostLibrary = CharacterTemplatesViewModel(FakeCharacterTemplateStore(TemplateLoadResult.Missing))
        repeat(50) { lostLibrary.onTemplateAdded("Fiche", 1, 1, 1) }

        val inPlay = group.templatesInPlay
        assertEquals(setOf(minouId), (inPlay as TemplatesInPlay.Known).ids)
        assertTrue(lostLibrary.templates.none { it.id == minouId })
        // None of the new sheets looks "in play", and each can be instantiated.
        assertTrue(lostLibrary.templates.all { inPlay.allowsDeletionOf(it.id) })
        assertTrue(group.onCharacterAddedFromTemplate(lostLibrary.templates.first()))
    }
}
