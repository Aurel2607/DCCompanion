package com.musictrainer.dccompanion

import com.musictrainer.dccompanion.persistence.ICharacterStore
import com.musictrainer.dccompanion.persistence.ILegacyDataSource
import com.musictrainer.dccompanion.persistence.LegacyCharacter
import com.musictrainer.dccompanion.persistence.LegacyReadResult
import com.musictrainer.dccompanion.persistence.LegacyTemplate
import com.musictrainer.dccompanion.persistence.NoLegacyData
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/*
 * Test fixtures. Every name, player and value below is FICTITIOUS: real saved data (DCCompanionData) must never be
 * used as a fixture in this public repository.
 */

/**
 * Test assembly standing in for [DCCompanionApp]: a process-lifetime scope (not tied to any ViewModel), on the Main
 * dispatcher that tests replace with setMain. Must be called after setMain.
 */
fun testScope() = CoroutineScope(SupervisorJob() + Dispatchers.Main)

/** Deterministic, valid UUID for a test. */
fun testUuid(n: Int) = UUID(0L, n.toLong())

/** One manager over [store] (and optional former data), like a freshly started process. */
fun testManager(store: ICharacterStore, legacy: ILegacyDataSource = NoLegacyData, newId: () -> UUID = UUID::randomUUID) =
    CharacterManager(store, testScope(), legacy, newId)

/** One ViewModel over its own manager, like a freshly started process with a single Activity. */
fun CharactersViewModel(store: ICharacterStore) = CharactersViewModel(testManager(store))

/** An available Chaton (no player), full points. */
fun availableChaton(n: Int, name: String = "Minou$n", strong: Int = 3, smart: Int = 2, cute: Int = 4) =
    Character.create(testUuid(n), name, strong, smart, cute)

/** An assigned Chaton, optionally in play, full points. */
fun assignedChaton(n: Int, player: String = "Joueuse$n", inPlay: Boolean = false, name: String = "Minou$n") =
    availableChaton(n, name).copy(playerName = player, inPlay = inPlay)

/** Fixed former data source. */
class FakeLegacyDataSource(var result: LegacyReadResult) : ILegacyDataSource {
    var readCount = 0
    override suspend fun read(): LegacyReadResult { readCount++; return result }
}

fun legacyChar(
    id: Int, player: String = "Joueuse$id", templateId: UUID? = null, name: String = "Ancien$id",
    strong: Int = 3, smart: Int = 2, cute: Int = 4, heart: Int = 5, friendship: Int = 4,
) = LegacyCharacter(id, name, strong, smart, cute, heart, friendship, templateId, player)

fun legacyTemplate(n: Int, name: String = "Fiche$n", strong: Int = 3, smart: Int = 2, cute: Int = 4) =
    LegacyTemplate(testUuid(n), name, strong, smart, cute)
