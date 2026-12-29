package com.musictrainer.dccompanion.talents

import com.musictrainer.dccompanion.Character
import java.util.UUID

/**
 * What the group window shows for one Chaton: its talents as display [lines] (initial then acquired, in order, no
 * distinction of origin) and whether its two initial talents are still [initialToFill].
 */
data class PartyTalentSection(
    val characterId: UUID,
    val name: String,
    val lines: List<TalentLine>,
    val initialToFill: Boolean,
)

/**
 * The sections for [characters], one per Chaton and in the order given (the caller passes the Chatons in play, in the
 * order of the Partie screen, like the backpacks view). Pure and recomputed whenever it is needed: it keeps nothing, so
 * it always reflects the current Chatons and the current [catalog] (null = unavailable).
 */
fun partyTalentSections(characters: List<Character>, catalog: TalentCatalog?): List<PartyTalentSection> =
    characters.map { c ->
        PartyTalentSection(c.id, c.name, resolveTalentLines(c.talents.all, catalog), !c.talents.hasInitialTalents)
    }
