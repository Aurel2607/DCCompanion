package com.musictrainer.dccompanion.persistence

import com.musictrainer.dccompanion.Character
import com.musictrainer.dccompanion.nextDefaultPlayerName
import com.musictrainer.dccompanion.playerKey
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/*
 * One-time migration from the two former files (characters.json, characterTemplates.json) to chatons.json.
 * These files are only ever READ here: never modified, renamed or deleted. Once chatons.json exists it is the only
 * source of truth and the former files are never consulted again (see CharacterManager).
 */

/** A character of the former characters.json (an active Chaton, possibly copied from a sheet). */
data class LegacyCharacter(
    val id: Int,
    val name: String,
    val strong: Int,
    val smart: Int,
    val cute: Int,
    val heart: Int,
    val friendship: Int,
    val templateId: UUID?,
    val playerName: String,
)

/** A sheet of the former characterTemplates.json. */
data class LegacyTemplate(val id: UUID, val name: String, val strong: Int, val smart: Int, val cute: Int)

sealed interface LegacyReadResult {
    /** Neither former file exists: first use of the application. */
    data object Absent : LegacyReadResult
    data class Found(val characters: List<LegacyCharacter>, val templates: List<LegacyTemplate>) : LegacyReadResult
    /** A former file exists but could not be read or understood: nothing may be migrated. */
    data class Failed(val cause: Throwable) : LegacyReadResult
}

fun interface ILegacyDataSource {
    suspend fun read(): LegacyReadResult
}

/** For tests and installations without former data. */
object NoLegacyData : ILegacyDataSource {
    override suspend fun read(): LegacyReadResult = LegacyReadResult.Absent
}

/** The migration cannot proceed safely; [message] is shown to the user. Nothing has been written. */
class MigrationException(message: String, cause: Throwable? = null) : Exception(message, cause)

class JsonLegacyDataSource(
    private val charactersFile: File,
    private val templatesFile: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ILegacyDataSource {

    override suspend fun read(): LegacyReadResult = withContext(io) {
        try {
            if (!charactersFile.exists() && !templatesFile.exists()) return@withContext LegacyReadResult.Absent
            val characters = if (charactersFile.exists()) readCharacters(charactersFile.readText(Charsets.UTF_8)) else emptyList()
            val templates = if (templatesFile.exists()) readTemplates(templatesFile.readText(Charsets.UTF_8)) else emptyList()
            LegacyReadResult.Found(characters, templates)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LegacyReadResult.Failed(e)
        }
    }

    /**
     * Versions 1..3. Before version 2 there is no template reference; before version 3 there is no player name:
     * names Joueuse1, Joueuse2, ... are generated in character id order (as the former application did).
     */
    internal fun readCharacters(text: String): List<LegacyCharacter> {
        val root = JSONObject(text)
        val version = root.getInt("version")
        require(version in 1..3) { "Unsupported characters.json version: $version" }
        val arr = root.getJSONArray("characters")
        val rows = List(arr.length()) { arr.getJSONObject(it) }
        val typed = if (version >= 3) rows.map { it.getString("playerName") } else emptyList()
        val used = typed.toMutableList()
        val generated = HashMap<Int, String>()
        if (version < 3) rows.sortedBy { it.getInt("id") }.forEach {
            val name = nextDefaultPlayerName(used)
            used += name
            generated[it.getInt("id")] = name
        }
        return rows.map {
            val id = it.getInt("id")
            LegacyCharacter(
                id, it.getString("name"), it.getInt("strong"), it.getInt("smart"), it.getInt("cute"),
                it.getInt("heart"), it.getInt("friendship"),
                templateId = if (version >= 2 && it.has("templateId") && !it.isNull("templateId")) parseUuid(it.getString("templateId")) else null,
                playerName = if (version >= 3) it.getString("playerName") else generated.getValue(id)
            )
        }
    }

    internal fun readTemplates(text: String): List<LegacyTemplate> {
        val root = JSONObject(text)
        require(root.getInt("version") == 1) { "Unsupported characterTemplates.json version: ${root.getInt("version")}" }
        val arr = root.getJSONArray("templates")
        return List(arr.length()) { i ->
            arr.getJSONObject(i).let {
                LegacyTemplate(parseUuid(it.getString("id")), it.getString("name"), it.getInt("strong"), it.getInt("smart"), it.getInt("cute"))
            }
        }
    }
}

/**
 * Builds the unified collection from the former data, without any loss and without guessing:
 *  - a character keeps its own state (name, Qualities, points, player) and becomes an assigned Chaton in play; if it
 *    references a sheet (by id, never by name) it takes that sheet's UUID, otherwise it gets a new one from [newId];
 *  - a sheet not referenced by any character becomes an available Chaton, with full points;
 *  - ambiguous data (a sheet used by several characters, a player on several Chatons, invalid values) is NOT repaired:
 *    nothing is deleted, merged or renamed, and a [MigrationException] blocks the migration.
 */
fun migrateLegacy(
    characters: List<LegacyCharacter>,
    templates: List<LegacyTemplate>,
    newId: () -> UUID = UUID::randomUUID,
): List<Character> {
    try {
        if (characters.map { it.id }.toSet().size != characters.size) throw MigrationException("Migration bloquée : identifiants de personnages en double.")
        if (templates.map { it.id }.toSet().size != templates.size) throw MigrationException("Migration bloquée : identifiants de fiches en double.")
        val referenced = characters.mapNotNull { it.templateId }
        if (referenced.toSet().size != referenced.size) {
            throw MigrationException("Migration bloquée : plusieurs personnages sont issus de la même fiche.")
        }
        val players = characters.map { playerKey(it.playerName) }
        if (players.toSet().size != players.size) {
            throw MigrationException("Migration bloquée : plusieurs Chatons sont associés à la même joueuse. Aucun fichier n'a été modifié.")
        }
        val used = (templates.map { it.id } + referenced).toMutableSet()
        fun freshId(): UUID {
            var id = newId()
            while (!used.add(id)) id = newId()
            return id
        }
        val inPlay = characters.map {
            Character(
                it.templateId ?: freshId(), it.name, it.strong, it.smart, it.cute, it.heart, it.friendship,
                it.playerName, inPlay = true
            )
        }
        val available = templates.filter { it.id !in referenced }.map { Character.create(it.id, it.name, it.strong, it.smart, it.cute) }
        return (inPlay + available).also { validateConsistency(it) }
    } catch (e: IllegalArgumentException) {
        throw MigrationException("Migration bloquée : données incohérentes (${e.message}).", e)
    }
}
