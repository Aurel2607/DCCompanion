package com.musictrainer.dccompanion.persistence

import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Stores the template library as JSON in [file], with the same guarantees as [JsonCharacterStore]. */
class JsonCharacterTemplateStore(
    private val file: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ICharacterTemplateStore {

    override suspend fun load(): TemplateLoadResult = withContext(io) {
        try {
            if (!file.exists()) return@withContext TemplateLoadResult.Missing
            val dto = decode(file.readText(Charsets.UTF_8))
            dto.validate()
            TemplateLoadResult.Loaded(dto)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            TemplateLoadResult.Failed(e)
        }
    }

    override suspend fun save(collection: CharacterTemplateCollectionDto): Result<Unit> = withContext(io) {
        try {
            writeAtomically(file, encode(collection))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun encode(c: CharacterTemplateCollectionDto): String = JSONObject()
        .put("version", c.version)
        .put("templates", JSONArray().also { arr ->
            c.templates.forEach {
                arr.put(
                    JSONObject()
                        .put("id", it.id).put("name", it.name)
                        .put("strong", it.strong).put("smart", it.smart).put("cute", it.cute)
                )
            }
        })
        .toString()

    private fun decode(text: String): CharacterTemplateCollectionDto {
        val root = JSONObject(text)
        val arr = root.getJSONArray("templates")
        return CharacterTemplateCollectionDto(
            version = root.getInt("version"),
            templates = List(arr.length()) { i ->
                arr.getJSONObject(i).let {
                    CharacterTemplateDto(
                        it.getString("id"), it.getString("name"),
                        it.getInt("strong"), it.getInt("smart"), it.getInt("cute")
                    )
                }
            }
        )
    }
}
