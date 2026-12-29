package com.musictrainer.dccompanion

import com.musictrainer.dccompanion.persistence.JsonLegacyDataSource
import com.musictrainer.dccompanion.persistence.LegacyReadResult
import com.musictrainer.dccompanion.persistence.MigrationException
import com.musictrainer.dccompanion.persistence.migrateLegacy
import java.io.File
import java.util.UUID
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Pure migration rules (fictitious data only) and reading of the former files. */
class LegacyMigrationTest {
    @get:Rule val folder = TemporaryFolder()

    private var counter = 5000
    private fun fresh(): UUID = testUuid(counter++)

    // --- migration rules ---

    @Test
    fun nominalMigrationKeepsEveryCharacterAndEverySheet() {
        val chars = listOf(
            legacyChar(1, "Alice", templateId = testUuid(10), name = "Pixel", heart = 2, friendship = 1),
            legacyChar(2, "Bob", templateId = null, name = "Manuel"),
        )
        val templates = listOf(legacyTemplate(10, "FichePixel"), legacyTemplate(11, "FicheLibre"), legacyTemplate(12, "FicheLibre2"))
        val result = migrateLegacy(chars, templates, ::fresh)

        assertEquals(4, result.size)
        // Referenced sheet: UUID kept, the character's own state wins over the sheet's.
        val pixel = result.first { it.id == testUuid(10) }
        assertEquals("Pixel", pixel.name)
        assertEquals(2, pixel.heart)
        assertEquals(1, pixel.friendship)
        assertEquals("Alice", pixel.playerName)
        assertTrue(pixel.isInPlay)
        // Manual character: new UUID, assigned, in play, same points.
        val manual = result.first { it.name == "Manuel" }
        assertEquals(testUuid(5000), manual.id)
        assertEquals("Bob", manual.playerName)
        assertTrue(manual.isInPlay)
        assertEquals(5, manual.heart)
        // Unreferenced sheets: available, full points, same UUID.
        val libre = result.first { it.id == testUuid(11) }
        assertTrue(libre.isAvailable)
        assertEquals("FicheLibre", libre.name)
        assertEquals(libre.heartMax, libre.heart)
        assertEquals(libre.friendshipMax, libre.friendship)
        assertEquals(setOf(testUuid(10), testUuid(11), testUuid(12), testUuid(5000)), result.map { it.id }.toSet())
    }

    @Test
    fun aCharacterThatDivergedFromItsSheetKeepsItsOwnData() {
        val chars = listOf(legacyChar(1, "Alice", templateId = testUuid(10), name = "Renommé", strong = 5, smart = 1, cute = 2, heart = 6, friendship = 2))
        val result = migrateLegacy(chars, listOf(legacyTemplate(10, "Original")), ::fresh).single()
        assertEquals("Renommé", result.name)
        assertEquals(5, result.strong)
        assertEquals(6, result.heart)
    }

    @Test
    fun identityComesFromReferencesNeverFromNames() {
        // Same name on the sheet and on another character, but the reference points to sheet 11.
        val chars = listOf(legacyChar(1, "Alice", templateId = testUuid(11), name = "Doublon"))
        val templates = listOf(legacyTemplate(10, "Doublon"), legacyTemplate(11, "Autre"))
        val result = migrateLegacy(chars, templates, ::fresh)
        assertEquals(2, result.size)
        assertTrue(result.first { it.id == testUuid(11) }.isInPlay)
        assertTrue(result.first { it.id == testUuid(10) }.isAvailable) // not deduced from the shared name
    }

    @Test
    fun aGeneratedIdNeverCollidesWithASheetId() {
        val ids = ArrayDeque(listOf(testUuid(10), testUuid(10), testUuid(77)))
        val result = migrateLegacy(listOf(legacyChar(1, "Alice")), listOf(legacyTemplate(10)), ids::removeFirst)
        assertEquals(setOf(testUuid(10), testUuid(77)), result.map { it.id }.toSet())
    }

    @Test
    fun emptyDataMigratesToAnEmptyCollection() {
        assertTrue(migrateLegacy(emptyList(), emptyList(), ::fresh).isEmpty())
    }

    @Test
    fun onlySheetsBecomeAvailableChatons() {
        val result = migrateLegacy(emptyList(), listOf(legacyTemplate(1), legacyTemplate(2)), ::fresh)
        assertTrue(result.all { it.isAvailable })
        assertEquals(2, result.size)
    }

    @Test
    fun duplicatePlayersBlockTheMigration_ignoringCaseAndSpaces() {
        val chars = listOf(legacyChar(1, "Alice"), legacyChar(2, "  ALICE "))
        val e = assertThrows(MigrationException::class.java) { migrateLegacy(chars, emptyList(), ::fresh) }
        assertTrue(e.message!!.contains("même joueuse"))
    }

    @Test
    fun aSheetUsedByTwoCharactersBlocksTheMigration() {
        val chars = listOf(legacyChar(1, templateId = testUuid(10)), legacyChar(2, templateId = testUuid(10)))
        assertThrows(MigrationException::class.java) { migrateLegacy(chars, listOf(legacyTemplate(10)), ::fresh) }
    }

    @Test
    fun duplicateIdsBlockTheMigration() {
        assertThrows(MigrationException::class.java) { migrateLegacy(listOf(legacyChar(1, "A"), legacyChar(1, "B")), emptyList(), ::fresh) }
        assertThrows(MigrationException::class.java) { migrateLegacy(emptyList(), listOf(legacyTemplate(1), legacyTemplate(1)), ::fresh) }
    }

    @Test
    fun invalidValuesBlockTheMigrationWithoutRepair() {
        assertThrows(MigrationException::class.java) { migrateLegacy(listOf(legacyChar(1, strong = 9)), emptyList(), ::fresh) }
        assertThrows(MigrationException::class.java) { migrateLegacy(listOf(legacyChar(1, heart = 99)), emptyList(), ::fresh) }
        assertThrows(MigrationException::class.java) { migrateLegacy(emptyList(), listOf(legacyTemplate(1, strong = 0)), ::fresh) }
    }

    // --- former files ---

    private val chars get() = File(folder.root, "characters.json")
    private val templates get() = File(folder.root, "characterTemplates.json")
    private fun source() = JsonLegacyDataSource(chars, templates)
    private val u10 = testUuid(10).toString()

    @Test
    fun noFormerFileMeansFirstUse() = runTest {
        assertEquals(LegacyReadResult.Absent, source().read())
    }

    @Test
    fun readsVersion3AndTemplates() = runTest {
        chars.writeText("""{"version":3,"nextId":3,"characters":[{"id":2,"name":"A","strong":3,"smart":2,"cute":4,"heart":5,"friendship":4,"templateId":"$u10","playerName":"Alice"}]}""")
        templates.writeText("""{"version":1,"templates":[{"id":"$u10","name":"F","strong":3,"smart":2,"cute":4}]}""")
        val found = source().read() as LegacyReadResult.Found
        assertEquals(testUuid(10), found.characters.single().templateId)
        assertEquals("Alice", found.characters.single().playerName)
        assertEquals(testUuid(10), found.templates.single().id)
    }

    @Test
    fun versions1And2GetAutomaticPlayersInIdOrderAndAreStillMigrated() = runTest {
        chars.writeText("""{"version":1,"nextId":9,"characters":[
            {"id":5,"name":"B","strong":2,"smart":2,"cute":2,"heart":4,"friendship":2},
            {"id":3,"name":"A","strong":2,"smart":2,"cute":2,"heart":4,"friendship":2}]}""")
        val found = source().read() as LegacyReadResult.Found
        assertEquals("Joueuse1", found.characters.first { it.id == 3 }.playerName)
        assertEquals("Joueuse2", found.characters.first { it.id == 5 }.playerName)
        assertTrue(found.characters.all { it.templateId == null }) // version 1: created manually
        assertEquals(2, migrateLegacy(found.characters, found.templates, ::fresh).size)
    }

    @Test
    fun version2KeepsTemplateReferencesButGeneratesPlayers() = runTest {
        chars.writeText("""{"version":2,"nextId":2,"characters":[{"id":1,"name":"A","strong":3,"smart":2,"cute":4,"heart":5,"friendship":4,"templateId":"$u10"}]}""")
        val found = source().read() as LegacyReadResult.Found
        assertEquals(testUuid(10), found.characters.single().templateId)
        assertEquals("Joueuse1", found.characters.single().playerName)
    }

    @Test
    fun aMissingSheetsFileIsTreatedAsNoSheets() = runTest {
        chars.writeText("""{"version":3,"nextId":2,"characters":[{"id":1,"name":"A","strong":3,"smart":2,"cute":4,"heart":5,"friendship":4,"playerName":"Alice"}]}""")
        val found = source().read() as LegacyReadResult.Found
        assertTrue(found.templates.isEmpty())
        assertEquals(1, found.characters.size)
    }

    @Test
    fun aMissingCharactersFileMeansSheetsOnly() = runTest {
        templates.writeText("""{"version":1,"templates":[{"id":"$u10","name":"F","strong":3,"smart":2,"cute":4}]}""")
        val found = source().read() as LegacyReadResult.Found
        assertTrue(found.characters.isEmpty())
        assertEquals(1, found.templates.size)
    }

    @Test
    fun unreadableFormerFilesFailAndAreNeverModified() = runTest {
        val garbage = "{ not json"
        chars.writeText(garbage)
        templates.writeText("""{"version":1,"templates":[]}""")
        val before = templates.readText()
        val result = source().read()
        assertTrue(result is LegacyReadResult.Failed)
        assertEquals(garbage, chars.readText())
        assertEquals(before, templates.readText())
        // An unsupported version is a failure too, never a guess.
        chars.writeText("""{"version":4,"nextId":1,"characters":[]}""")
        assertTrue(source().read() is LegacyReadResult.Failed)
        assertNotNull(chars.readText())
        assertFalse(File(folder.root, "chatons.json").exists())
    }
}
