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

/** Test-only fixtures: production code must always give a Character its player name explicitly. */
const val TEST_PLAYER = "Joueuse1"

fun testNewCharacter(id: Int, name: String, strong: Int, smart: Int, cute: Int) =
    Character.create(id, name, strong, smart, cute, TEST_PLAYER)

fun testCharacter(id: Int, name: String, strong: Int, smart: Int, cute: Int, heart: Int, friendship: Int) =
    Character(id, name, strong, smart, cute, heart, friendship, playerName = TEST_PLAYER)
