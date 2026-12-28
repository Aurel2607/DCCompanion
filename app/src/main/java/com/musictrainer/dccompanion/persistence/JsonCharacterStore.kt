package com.musictrainer.dccompanion.persistence

import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Stores the collection as JSON in [file] (chatons.json). Disk work runs on [io]; writes go through a temp file + atomic move. */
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
        .put("characters", JSONArray().also { arr ->
            c.characters.forEach {
                val obj = JSONObject()
                    .put("id", it.id).put("name", it.name)
                    .put("strong", it.strong).put("smart", it.smart).put("cute", it.cute)
                    .put("heart", it.heart).put("friendship", it.friendship)
                    .put("inPlay", it.inPlay)
                if (it.playerName != null) obj.put("playerName", it.playerName) // absent = available
                arr.put(obj)
            }
        })
        .toString()

    private fun decode(text: String): CharacterCollectionDto {
        val root = JSONObject(text)
        val arr = root.getJSONArray("characters")
        return CharacterCollectionDto(
            version = root.getInt("version"),
            characters = List(arr.length()) { i ->
                arr.getJSONObject(i).let {
                    CharacterDto(
                        it.getString("id"), it.getString("name"),
                        it.getInt("strong"), it.getInt("smart"), it.getInt("cute"),
                        it.getInt("heart"), it.getInt("friendship"),
                        playerName = if (it.has("playerName") && !it.isNull("playerName")) it.getString("playerName") else null,
                        inPlay = it.getBoolean("inPlay")
                    )
                }
            }
        )
    }
}
