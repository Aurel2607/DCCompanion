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
                it.backpack?.let { b ->
                    obj.put("backpack", JSONObject().put("name", b.name).put("capacity", b.capacity).put("items", JSONArray(b.items)))
                }
                it.talents?.let { t ->
                    obj.put("talents", JSONObject().put("initial", JSONArray(t.initial)).put("acquired", JSONArray(t.acquired)))
                }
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
            characters = List(arr.length()) { i ->
                arr.getJSONObject(i).let {
                    CharacterDto(
                        it.getString("id"), it.getString("name"),
                        it.getInt("strong"), it.getInt("smart"), it.getInt("cute"),
                        it.getInt("heart"), it.getInt("friendship"),
                        playerName = if (it.has("playerName") && !it.isNull("playerName")) it.getString("playerName") else null,
                        inPlay = it.getBoolean("inPlay"),
                        backpack = decodeBackpack(it, version),
                        talents = decodeTalents(it, version)
                    )
                }
            }
        )
    }

    /**
     * Before version 3 there are no talents (null, none apply later) and a talents key is refused. From version 3 the
     * talents object and its two arrays of strings are mandatory and strictly typed: nothing is coerced or defaulted.
     */
    private fun decodeTalents(row: JSONObject, version: Int): TalentsDto? {
        if (version < 3) {
            require(!row.has("talents")) { "Unexpected talents in a version $version file" }
            return null
        }
        val o = row.get("talents") as? JSONObject ?: throw IllegalArgumentException("Invalid talents")
        fun ids(key: String): List<String> {
            val a = o.get(key) as? JSONArray ?: throw IllegalArgumentException("Invalid talents $key")
            return List(a.length()) { i -> a.get(i) as? String ?: throw IllegalArgumentException("Invalid talent id") }
        }
        return TalentsDto(ids("initial"), ids("acquired"))
    }

    /**
     * Version 1 has no backpack (null, the default applies later); a backpack key there is refused. From version 2 the
     * backpack and each of its fields are mandatory and strictly typed: nothing is coerced or defaulted.
     */
    private fun decodeBackpack(row: JSONObject, version: Int): BackpackDto? {
        if (version < 2) {
            require(!row.has("backpack")) { "Unexpected backpack in a version 1 file" }
            return null
        }
        val o = row.get("backpack") as? JSONObject ?: throw IllegalArgumentException("Invalid backpack")
        val items = o.get("items") as? JSONArray ?: throw IllegalArgumentException("Invalid backpack items")
        return BackpackDto(
            name = o.get("name") as? String ?: throw IllegalArgumentException("Invalid backpack name"),
            capacity = o.get("capacity") as? Int ?: throw IllegalArgumentException("Invalid backpack capacity"),
            items = List(items.length()) { i -> items.get(i) as? String ?: throw IllegalArgumentException("Invalid backpack item") }
        )
    }
}
