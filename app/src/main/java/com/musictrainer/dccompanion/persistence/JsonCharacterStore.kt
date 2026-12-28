package com.musictrainer.dccompanion.persistence

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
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
            val tmp = File(file.parentFile, file.name + ".tmp")
            FileOutputStream(tmp).use { out ->
                out.write(encode(collection).toByteArray(Charsets.UTF_8))
                out.fd.sync()
            }
            Files.move(
                tmp.toPath(), file.toPath(),
                StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING
            )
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
                arr.put(
                    JSONObject()
                        .put("id", it.id).put("name", it.name)
                        .put("strong", it.strong).put("smart", it.smart).put("cute", it.cute)
                        .put("heart", it.heart).put("friendship", it.friendship)
                )
            }
        })
        .toString()

    private fun decode(text: String): CharacterCollectionDto {
        val root = JSONObject(text)
        val arr = root.getJSONArray("characters")
        return CharacterCollectionDto(
            version = root.getInt("version"),
            nextId = root.getInt("nextId"),
            characters = List(arr.length()) { i ->
                arr.getJSONObject(i).let {
                    CharacterDto(
                        it.getInt("id"), it.getString("name"),
                        it.getInt("strong"), it.getInt("smart"), it.getInt("cute"),
                        it.getInt("heart"), it.getInt("friendship")
                    )
                }
            }
        )
    }
}
