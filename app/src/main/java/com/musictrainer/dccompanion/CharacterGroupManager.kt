package com.musictrainer.dccompanion

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.musictrainer.dccompanion.persistence.CharacterCollectionDto
import com.musictrainer.dccompanion.persistence.ICharacterStore
import com.musictrainer.dccompanion.persistence.LoadResult
import java.util.Collections
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/**
 * The single owner of the active group in the process: current state, initial load, mutations, [SaveTracker], ordered
 * saves, errors and retry. Created once by the Application and given to every ViewModel, so Activity/ViewModel
 * instances come and go without ever holding a second, possibly stale copy or interrupting a pending save.
 *
 * [scope] must outlive any Activity (the Application's scope); this class never refers to an Activity.
 * A hard process kill before a write completes remains an accepted limit: nothing here promises absolute durability.
 */
class CharacterGroupManager(private val store: ICharacterStore, private val scope: CoroutineScope) {
    private val _characters = mutableStateListOf<Character>()

    /** Live, read-only view: a cast to MutableList cannot modify the collection (it throws). */
    val characters: List<Character> = Collections.unmodifiableList(_characters)

    var loadStatus by mutableStateOf<LoadStatus>(LoadStatus.Loading); private set

    /** True when the last save failed; the in-memory state is kept and [onRetrySave] can retry. */
    var saveFailed by mutableStateOf(false); private set

    private var nextId = 1

    // Conflated: only the latest snapshot matters; the single consumer below keeps writes ordered, one at a time.
    private val saveRequests = Channel<Pair<Int, CharacterCollectionDto>>(Channel.CONFLATED)

    private val tracker = SaveTracker()

    /** Loaded, and the file on disk equals the in-memory group (no save pending, running or failed). */
    val isConfirmedOnDisk: Boolean get() = loadStatus == LoadStatus.Ready && tracker.isConfirmed

    init {
        scope.launch {
            for ((revision, snapshot) in saveRequests) {
                val result = store.save(snapshot)
                if (result.isSuccess) tracker.saved(revision)
                saveFailed = result.isFailure
            }
        }
        load()
    }

    private fun load() {
        loadStatus = LoadStatus.Loading
        scope.launch {
            when (val result = store.load()) {
                LoadResult.Missing -> { tracker.loaded(); loadStatus = LoadStatus.Ready }
                is LoadResult.Loaded -> {
                    _characters.clear()
                    _characters.addAll(result.collection.toDomain())
                    nextId = result.collection.nextId
                    tracker.loaded()
                    loadStatus = LoadStatus.Ready
                }
                is LoadResult.Failed -> loadStatus = LoadStatus.Failed(result.cause.message ?: "Lecture impossible")
            }
        }
    }

    fun onRetryLoad() {
        if (loadStatus is LoadStatus.Failed) load()
    }

    fun onRetrySave() {
        if (loadStatus == LoadStatus.Ready) persist()
    }

    /**
     * Blank name -> first free "ChatonN". Blank [playerName] -> first "JoueuseN" not used by an active character;
     * a name typed by hand is kept even if already used (one player may control several characters).
     */
    fun onCharacterAdded(name: String, strong: Int, smart: Int, cute: Int, playerName: String = "") {
        mutate(nextId + 1) {
            val finalName = name.trim().ifEmpty { nextDefaultName(it.map { c -> c.name }) }
            it.add(Character.create(nextId, finalName, strong, smart, cute, playerNameFor(playerName, it)))
        }
    }

    private fun playerNameFor(typed: String, existing: List<Character>) =
        typed.trim().ifEmpty { nextDefaultPlayerName(existing.map { it.playerName }) }

    /** Templates currently used by an active character (their sheets are "in play"). */
    val templateIdsInPlay: Set<UUID> get() = templateIdsOf(_characters)

    /**
     * Templates in play in the CURRENT in-memory group, for display (e.g. the "EN JEU" badge): a pending or failed
     * save does not hide a sheet that is really in play. [TemplatesInPlay.Unknown] only while the group is not loaded.
     * Never use it to allow a deletion: see [templatesInPlay].
     */
    val templatesInPlayForDisplay: TemplatesInPlay
        get() = if (loadStatus == LoadStatus.Ready) TemplatesInPlay.Known(templateIdsInPlay) else TemplatesInPlay.Unknown

    /**
     * Same information for callers that must not act on a guess (deletion): [TemplatesInPlay.Unknown] unless the group is loaded
     * AND confirmed on disk. Otherwise the disk could still reference a sheet that memory no longer shows.
     */
    val templatesInPlay: TemplatesInPlay
        get() = if (isConfirmedOnDisk) TemplatesInPlay.Known(templateIdsInPlay) else TemplatesInPlay.Unknown

    /**
     * Creates an independent character from [template]. Refused (false) if that template is already in play
     * (a rule the collection validation enforces) or the collection is not ready, whatever the caller.
     */
    fun onCharacterAddedFromTemplate(template: CharacterTemplate, playerName: String = ""): Boolean =
        mutate(nextId + 1) { it.add(Character.fromTemplate(nextId, template, playerNameFor(playerName, it))) }

    /**
     * Blank name or blank [playerName] keeps the current one; current points are clamped to the new maximums.
     * Qualities outside 1..6 are refused: nothing changes and nothing is saved.
     */
    fun onCharacterEdited(id: Int, name: String, strong: Int, smart: Int, cute: Int, playerName: String = "") {
        update(id) { it.edited(name.trim().ifEmpty { it.name }, strong, smart, cute, playerName.trim().ifEmpty { it.playerName }) }
    }

    fun onCharacterDeleted(id: Int) {
        mutate { it.removeAll { c -> c.id == id } }
    }

    fun onHeartChanged(id: Int, delta: Int) = update(id) { it.withHeart(delta) }

    fun onFriendshipChanged(id: Int, delta: Int) = update(id) { it.withFriendship(delta) }

    private fun update(id: Int, transform: (Character) -> Character) {
        mutate {
            val i = it.indexOfFirst { c -> c.id == id }
            if (i >= 0) it[i] = transform(it[i])
        }
    }

    /**
     * The only way the collection changes. Applies [change] to a copy and validates the result with the same rules as
     * the file format ([CharacterCollectionDto.validate], built on the [Character] invariants) BEFORE touching the
     * real state. An invalid result (or an unknown/loading collection) changes nothing and triggers no save; so does
     * a result identical to the current state (no new revision, an existing save failure is left as it is).
     */
    private fun mutate(newNextId: Int = nextId, change: (MutableList<Character>) -> Unit): Boolean {
        if (loadStatus != LoadStatus.Ready) return false
        val candidate = _characters.toMutableList()
        val dto = try {
            change(candidate)
            CharacterCollectionDto.of(newNextId, candidate).also { it.validate() }
        } catch (e: IllegalArgumentException) {
            return false
        }
        if (newNextId == nextId && candidate == _characters.toList()) return false
        _characters.clear()
        _characters.addAll(candidate)
        nextId = newNextId
        enqueue(dto)
        return true
    }

    private fun persist() = enqueue(CharacterCollectionDto.of(nextId, _characters.toList()))

    private fun enqueue(dto: CharacterCollectionDto) {
        saveRequests.trySend(tracker.changed() to dto)
    }
}
