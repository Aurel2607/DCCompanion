package com.musictrainer.dccompanion.talents

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener

sealed interface TalentCatalogParseResult {
    data class Success(val catalog: TalentCatalog) : TalentCatalogParseResult
    data class Failure(val problem: CatalogProblem) : TalentCatalogParseResult
}

/**
 * Strict reading of `talents.json`: `{ "version": 1, "talents": [ { "id", "name", "description" }, ... ] }`.
 * Pure (no Android, no I/O): bytes in, catalog or typed problem out. Strict like the other persisted formats: a value
 * of another type is never coerced, nothing is repaired. Tolerated on purpose: a UTF-8 byte order mark, an empty list,
 * and fields this version does not know (a later version may add some). The order of the file is kept.
 *
 * Problems quote ranks, field names and identifiers, never descriptions or names (the content is private data).
 */
object TalentCatalogParser {
    fun parse(bytes: ByteArray): TalentCatalogParseResult {
        val text = try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString()
        } catch (e: CharacterCodingException) {
            return failure(CatalogProblemKind.NotUtf8)
        }
        return parseText(text.removePrefix("﻿"))
    }

    fun parseText(text: String): TalentCatalogParseResult {
        val root = try {
            val tokener = JSONTokener(text)
            val value = tokener.nextValue()
            // Exactly one JSON value: nothing but blanks may follow it.
            if (tokener.nextClean() != '\u0000') return failure(CatalogProblemKind.NotJson, "contenu après la fin du document")
            value as? JSONObject ?: return failure(CatalogProblemKind.Structure, "le document doit être un objet")
        } catch (e: JSONException) {
            return failure(CatalogProblemKind.NotJson)
        }

        val version = root.opt("version") as? Int
            ?: return failure(CatalogProblemKind.Structure, "« version » absente ou non entière")
        if (version < TalentCatalog.SUPPORTED_VERSION) return failure(CatalogProblemKind.UnsupportedVersion, "version $version")
        if (version > TalentCatalog.SUPPORTED_VERSION) return failure(CatalogProblemKind.NewerVersion, "version $version")

        val array = root.opt("talents") as? JSONArray
            ?: return failure(CatalogProblemKind.Structure, "« talents » absent ou n'est pas un tableau")

        val talents = ArrayList<TalentDefinition>(array.length())
        val seen = HashSet<String>()
        for (i in 0 until array.length()) {
            val rank = i + 1
            val row = array.opt(i) as? JSONObject
                ?: return failure(CatalogProblemKind.Structure, "talent n°$rank : n'est pas un objet")
            val id = text(row, "id") ?: return missing(rank, "id")
            val name = text(row, "name") ?: return missing(rank, "name")
            val description = text(row, "description") ?: return missing(rank, "description")
            if (!TalentDefinition.isValidId(id)) return failure(CatalogProblemKind.InvalidId, "talent n°$rank : « $id »")
            if (name.isBlank()) return failure(CatalogProblemKind.Structure, "talent n°$rank : « name » vide")
            if (description.isBlank()) return failure(CatalogProblemKind.Structure, "talent n°$rank : « description » vide")
            if (!seen.add(id)) return failure(CatalogProblemKind.DuplicateId, "« $id », talent n°$rank")
            talents += TalentDefinition(id, name, description)
        }
        return TalentCatalogParseResult.Success(TalentCatalog(version, talents))
    }

    /** A field that is present and a real JSON string (not null, not a number). */
    private fun text(row: JSONObject, field: String): String? = row.opt(field) as? String

    private fun missing(rank: Int, field: String) =
        failure(CatalogProblemKind.Structure, "talent n°$rank : « $field » absent ou non textuel")

    private fun failure(kind: CatalogProblemKind, detail: String? = null) =
        TalentCatalogParseResult.Failure(CatalogProblem(kind, detail))
}
