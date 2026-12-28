package com.musictrainer.dccompanion

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.musictrainer.dccompanion.persistence.CharacterCollectionDto
import com.musictrainer.dccompanion.persistence.ICharacterStore
import com.musictrainer.dccompanion.persistence.LoadResult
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
    val characters: List<Character> get() = _characters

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

    /** Blank name -> first free "ChatonN". */
    fun onCharacterAdded(name: String, strong: Int, smart: Int, cute: Int) = ifReady {
        val finalName = name.trim().ifEmpty { nextDefaultName(_characters.map { it.name }) }
        _characters.add(Character.create(nextId++, finalName, strong, smart, cute))
    }

    /** Templates currently used by an active character (their sheets are "in play"). */
    val templateIdsInPlay: Set<UUID> get() = templateIdsOf(_characters)

    /**
     * Same information for callers that must not act on a guess: [TemplatesInPlay.Unknown] unless the group is loaded
     * AND confirmed on disk. Otherwise the disk could still reference a sheet that memory no longer shows.
     */
    val templatesInPlay: TemplatesInPlay
        get() = if (isConfirmedOnDisk) TemplatesInPlay.Known(templateIdsInPlay) else TemplatesInPlay.Unknown

    /**
     * Creates an independent character from [template]. Refused (false) if that template is already in play
     * or the collection is not ready, whatever the caller.
     */
    fun onCharacterAddedFromTemplate(template: CharacterTemplate): Boolean {
        if (loadStatus != LoadStatus.Ready || template.id in templateIdsInPlay) return false
        _characters.add(Character.fromTemplate(nextId++, template))
        persist()
        return true
    }

    /** Blank name keeps the current one; current points are clamped to the new maximums. */
    fun onCharacterEdited(id: Int, name: String, strong: Int, smart: Int, cute: Int) {
        update(id) { it.edited(name.trim().ifEmpty { it.name }, strong, smart, cute) }
    }

    fun onCharacterDeleted(id: Int) = ifReady { _characters.removeAll { it.id == id } }

    fun onHeartChanged(id: Int, delta: Int) = update(id) { it.withHeart(delta) }

    fun onFriendshipChanged(id: Int, delta: Int) = update(id) { it.withFriendship(delta) }

    private fun update(id: Int, transform: (Character) -> Character) = ifReady {
        val i = _characters.indexOfFirst { it.id == id }
        if (i >= 0) _characters[i] = transform(_characters[i])
    }

    /** Applies a modification only when the collection is known, then saves it. */
    private inline fun ifReady(change: () -> Unit) {
        if (loadStatus != LoadStatus.Ready) return
        change()
        persist()
    }

    private fun persist() {
        saveRequests.trySend(tracker.changed() to CharacterCollectionDto.of(nextId, _characters.toList()))
    }
}
