package com.musictrainer.dccompanion

import com.musictrainer.dccompanion.persistence.ICharacterStore
import com.musictrainer.dccompanion.persistence.ICharacterTemplateStore
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Test assembly standing in for [DCCompanionApp]: a process-lifetime scope (not tied to any ViewModel), on the Main
 * dispatcher that tests replace with setMain. Must be called after setMain.
 */
fun testScope() = CoroutineScope(SupervisorJob() + Dispatchers.Main)

/** One ViewModel over its own manager, like a freshly started process with a single Activity. */
fun CharactersViewModel(store: ICharacterStore) = CharactersViewModel(CharacterGroupManager(store, testScope()))

fun CharacterTemplatesViewModel(store: ICharacterTemplateStore, newId: () -> UUID = UUID::randomUUID) =
    CharacterTemplatesViewModel(TemplateLibraryManager(store, testScope(), newId))
