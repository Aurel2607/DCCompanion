package com.musictrainer.dccompanion.talents

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fictitious talents only (invented ids, names and descriptions): the real reference never enters this repository. */
class TalentCatalogParserTest {
    private fun entry(id: String = "alpha", name: String = "Alpha", description: String = "Une description fictive.") =
        """{"id": "$id", "name": "$name", "description": "$description"}"""

    private fun doc(version: String = "1", vararg entries: String) =
        """{"version": $version, "talents": [${entries.joinToString(",")}]}"""

    private fun parse(text: String) = TalentCatalogParser.parseText(text)

    private fun success(result: TalentCatalogParseResult) = (result as TalentCatalogParseResult.Success).catalog

    private fun problem(result: TalentCatalogParseResult) = (result as TalentCatalogParseResult.Failure).problem

    private fun assertFails(kind: CatalogProblemKind, text: String) = assertEquals(text, kind, problem(parse(text)).kind)

    // --- valid documents ---

    @Test
    fun aValidFileIsReadInTheOrderOfTheFile() {
        val c = success(parse(doc("1", entry("gamma", "Gamma"), entry("alpha", "Alpha"), entry("beta_2", "Beta"))))
        assertEquals(1, c.version)
        assertEquals(listOf("gamma", "alpha", "beta_2"), c.talents.map { it.id })
        assertEquals("Beta", c["beta_2"]?.name)
        assertEquals("Une description fictive.", c["alpha"]?.description)
    }

    @Test
    fun anEmptyListIsAccepted() {
        assertTrue(success(parse(doc("1"))).talents.isEmpty())
    }

    @Test
    fun unknownFieldsAreIgnored() {
        val text = """{"version": 1, "note": "x", "talents": [{"id": "alpha", "name": "A", "description": "D", "extra": 3}]}"""
        assertEquals(listOf("alpha"), success(parse(text)).talents.map { it.id })
    }

    @Test
    fun aUtf8ByteOrderMarkIsTolerated_andAccentsSurvive() {
        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
            doc("1", entry("alpha", "Écoute", "À l'affût.")).toByteArray(Charsets.UTF_8)
        val c = (TalentCatalogParser.parse(bytes) as TalentCatalogParseResult.Success).catalog
        assertEquals("Écoute", c["alpha"]?.name)
        assertEquals("À l'affût.", c["alpha"]?.description)
    }

    @Test
    fun surroundingWhitespaceOfTheDocumentIsFine() {
        assertEquals(1, success(parse("\n  " + doc("1", entry()) + "\n\n")).talents.size)
    }

    // --- encoding and syntax ---

    @Test
    fun invalidUtf8IsRefused() {
        val result = TalentCatalogParser.parse(byteArrayOf('{'.code.toByte(), 0xC3.toByte(), 0x28, '}'.code.toByte()))
        assertEquals(CatalogProblemKind.NotUtf8, problem(result).kind)
    }

    @Test
    fun textThatIsNotJsonIsRefused() {
        assertFails(CatalogProblemKind.NotJson, "{ not json")
        assertFails(CatalogProblemKind.NotJson, doc("1", entry()) + " garbage")
    }

    @Test
    fun theDocumentMustBeAnObject() {
        assertFails(CatalogProblemKind.Structure, "[]")
    }

    // --- version ---

    @Test
    fun theVersionMustBeAnInteger() {
        assertFails(CatalogProblemKind.Structure, """{"talents": []}""")
        assertFails(CatalogProblemKind.Structure, """{"version": "1", "talents": []}""")
        assertFails(CatalogProblemKind.Structure, """{"version": 1.0, "talents": []}""")
        assertFails(CatalogProblemKind.Structure, """{"version": null, "talents": []}""")
    }

    @Test
    fun anUnsupportedVersionIsToldApartFromANewerOne() {
        assertFails(CatalogProblemKind.UnsupportedVersion, doc("0"))
        assertFails(CatalogProblemKind.UnsupportedVersion, doc("-3"))
        val newer = problem(parse(doc("2", entry())))
        assertEquals(CatalogProblemKind.NewerVersion, newer.kind)
        assertTrue(newer.message.contains("mettez l'application à jour"))
    }

    @Test
    fun theVersionIsCheckedBeforeTheContent() {
        // A later version may change the structure: it is reported as newer, not as malformed.
        assertFails(CatalogProblemKind.NewerVersion, """{"version": 2, "talents": "other shape"}""")
    }

    // --- structure ---

    @Test
    fun talentsMustBeAnArray() {
        assertFails(CatalogProblemKind.Structure, """{"version": 1}""")
        assertFails(CatalogProblemKind.Structure, """{"version": 1, "talents": {}}""")
        assertFails(CatalogProblemKind.Structure, """{"version": 1, "talents": null}""")
    }

    @Test
    fun everyEntryMustBeAnObject() {
        for (bad in listOf("\"x\"", "null", "3", "[]")) {
            val p = problem(parse(doc("1", entry(), bad)))
            assertEquals(CatalogProblemKind.Structure, p.kind)
            assertTrue(p.message.contains("talent n°2"))
        }
    }

    @Test
    fun everyFieldIsRequiredAndMustBeText() {
        for (field in listOf("id", "name", "description")) {
            val base = mapOf("id" to "\"alpha\"", "name" to "\"A\"", "description" to "\"D\"")
            for (value in listOf(null, "1", "null", "true", "[]")) {
                val fields = base.toMutableMap()
                if (value == null) fields.remove(field) else fields[field] = value
                val row = fields.entries.joinToString(",", "{", "}") { "\"${it.key}\": ${it.value}" }
                val p = problem(parse(doc("1", row)))
                assertEquals("$field=$value", CatalogProblemKind.Structure, p.kind)
                assertTrue(p.message.contains("« $field »"))
            }
        }
    }

    @Test
    fun blankNamesAndDescriptionsAreRefused() {
        assertFails(CatalogProblemKind.Structure, doc("1", entry(name = "")))
        assertFails(CatalogProblemKind.Structure, doc("1", entry(name = "   ")))
        assertFails(CatalogProblemKind.Structure, doc("1", entry(description = "")))
    }

    // --- identifiers ---

    @Test
    fun identifiersMustMatchTheStablePattern() {
        for (bad in listOf("Alpha", "1abc", "_a", "al-pha", "al pha", "", " alpha", "alpha ", "é", "a.b")) {
            assertFails(CatalogProblemKind.InvalidId, doc("1", entry(id = bad)))
        }
        for (good in listOf("a", "alpha", "a_b2", "abc123", "x__y")) {
            assertEquals(good, success(parse(doc("1", entry(id = good)))).talents.single().id)
        }
    }

    @Test
    fun aDuplicateIdentifierIsRefused_andNamedByRank() {
        val p = problem(parse(doc("1", entry("alpha"), entry("beta"), entry("alpha", "Autre"))))
        assertEquals(CatalogProblemKind.DuplicateId, p.kind)
        assertTrue(p.message.contains("alpha") && p.message.contains("n°3"))
    }

    @Test
    fun identifiersAreCaseSensitiveButOnlyLowercaseIsAllowed() {
        // "Alpha" is not valid at all, so "alpha"/"Alpha" can never coexist.
        assertFails(CatalogProblemKind.InvalidId, doc("1", entry("alpha"), entry("Alpha")))
    }

    // --- privacy of the messages ---

    @Test
    fun aProblemNeverQuotesANameOrADescription() {
        val secretName = "NOM-CONFIDENTIEL"
        val secretText = "TEXTE-CONFIDENTIEL"
        val results = listOf(
            parse("""{"version": 1, "talents": [{"id": "alpha", "name": "$secretName", "description": 3}]}"""),
            parse(doc("1", entry("alpha", secretName, secretText), entry("alpha", secretName, secretText))),
            parse(doc("1", entry("Bad Id", secretName, secretText))),
        )
        results.forEach {
            val message = problem(it).message
            assertFalse(message, message.contains(secretName) || message.contains(secretText))
        }
    }

    // --- model invariants ---

    @Test
    fun aDefinitionHoldsItsInvariants() {
        assertTrue(runCatching { TalentDefinition("Bad", "n", "d") }.isFailure)
        assertTrue(runCatching { TalentDefinition("ok", " ", "d") }.isFailure)
        assertTrue(runCatching { TalentDefinition("ok", "n", "") }.isFailure)
        assertTrue(runCatching { TalentCatalog(1, listOf(TalentDefinition("a", "n", "d"), TalentDefinition("a", "m", "e"))) }.isFailure)
    }

    @Test
    fun theCatalogIsImmutable() {
        val source = mutableListOf(TalentDefinition("a", "n", "d"))
        val catalog = TalentCatalog(1, source)
        source += TalentDefinition("b", "n", "d")
        assertEquals(1, catalog.talents.size)
        assertTrue(runCatching { (catalog.talents as MutableList<TalentDefinition>).clear() }.isFailure)
    }
}
