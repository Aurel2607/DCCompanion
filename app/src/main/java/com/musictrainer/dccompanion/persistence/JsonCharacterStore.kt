package com.musictrainer.dccompanion.persistence

import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Stores the collection as JSON in [file]. Disk work runs on [io]; writes go through a temp file + atomic move. */
class JsonCharacterStore(
    private val file: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ICharacterStore {

    override suspend fun load(): LoadResult = withContext(io) {
        try {
            if (!file.exists()) return@withContext LoadResult.Missing
            val dto = decode(file.readText(Charsets.UTF_8))
            dto.validate()
            LoadResult.Loaded(dto)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LoadResult.Failed(e)
        }
    }

    override suspend fun save(collection: CharacterCollectionDto): Result<Unit> = withContext(io) {
        try {
            writeAtomically(file, encode(collection))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun encode(c: CharacterCollectionDto): String = JSONObject()
        .put("version", c.version)
        .put("nextId", c.nextId)
        .put("characters", JSONArray().also { arr ->
            c.characters.forEach {
                val obj = JSONObject()
                    .put("id", it.id).put("name", it.name)
                    .put("strong", it.strong).put("smart", it.smart).put("cute", it.cute)
                    .put("heart", it.heart).put("friendship", it.friendship)
                if (it.templateId != null) obj.put("templateId", it.templateId) // absent = created manually
                if (it.playerName != null) obj.put("playerName", it.playerName) // absent only before version 3
                arr.put(obj)
            }
        })
        .toString()

    private fun decode(text: String): CharacterCollectionDto {
        val root = JSONObject(text)
        val arr = root.getJSONArray("characters")
        val version = root.getInt("version")
        return CharacterCollectionDto(
            version = version,
            nextId = root.getInt("nextId"),
            characters = List(arr.length()) { i ->
                arr.getJSONObject(i).let {
                    CharacterDto(
                        it.getInt("id"), it.getString("name"),
                        it.getInt("strong"), it.getInt("smart"), it.getInt("cute"),
                        it.getInt("heart"), it.getInt("friendship"),
                        // Version 1 has no template reference: those characters were created manually.
                        templateId = if (version >= 2 && it.has("templateId") && !it.isNull("templateId")) it.getString("templateId") else null,
                        // Before version 3 there is no player name: it is generated when the collection is converted.
                        playerName = if (version >= 3) it.getString("playerName") else null
                    )
                }
            }
        )
    }
}
