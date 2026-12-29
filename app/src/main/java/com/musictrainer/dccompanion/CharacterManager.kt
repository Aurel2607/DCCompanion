package com.musictrainer.dccompanion

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.musictrainer.dccompanion.persistence.CharacterCollectionDto
import com.musictrainer.dccompanion.persistence.ICharacterStore
import com.musictrainer.dccompanion.persistence.ILegacyDataSource
import com.musictrainer.dccompanion.persistence.LegacyReadResult
import com.musictrainer.dccompanion.persistence.LoadResult
import com.musictrainer.dccompanion.persistence.MigrationException
import com.musictrainer.dccompanion.persistence.NoLegacyData
import com.musictrainer.dccompanion.persistence.migrateLegacy
import com.musictrainer.dccompanion.talents.CharacterTalents
import com.musictrainer.dccompanion.talents.ITalentCatalogSource
import com.musictrainer.dccompanion.talents.TalentEdit
import com.musictrainer.dccompanion.talents.TalentResult
import java.util.Collections
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/** Outcome of assigning an available Chaton to a player. */
enum class AssignResult(val message: String?) {
    Done(null),
    NotFound("Ce Chaton n'existe plus."),
    NotAvailable("Ce Chaton est déjà attribué à une joueuse."),
    PlayerNameTaken("Cette joueuse a déjà un Chaton : une joueuse ne peut être associée qu'à un seul Chaton."),
    Unavailable("Attribution impossible : les données des Chatons ne sont pas disponibles."),
}

/** Outcome of unassigning an assigned Chaton (it becomes available again). */
enum class UnassignResult(val message: String?) {
    Done(null),
    NotFound("Ce Chaton n'existe plus."),
    NotAssigned("Ce Chaton n'est attribué à aucune joueuse."),
    InPlay("Ce Chaton est en jeu : retirez-le du jeu avant de le désattribuer."),
    Unavailable("Désattribution impossible : les données des Chatons ne sont pas disponibles."),
}

/** Outcome of putting an assigned Chaton in play. */
enum class PutInPlayResult(val message: String?) {
    Done(null),
    NotFound("Ce Chaton n'existe plus."),
    NotAssigned("Ce Chaton n'est pas attribué à une joueuse : attribuez-le d'abord."),
    AlreadyInPlay("Ce Chaton est déjà en jeu."),
    Unavailable("Mise en jeu impossible : les données des Chatons ne sont pas disponibles."),
}

/** Outcome of creating a Chaton together with its two initial talents. */
sealed interface CreateResult {
    data object Created : CreateResult
    /** The creation itself is refused (invalid backpack capacity, collection not available). */
    data object Invalid : CreateResult
    /** The talents are refused: no Chaton was created. */
    data class TalentsRefused(val result: TalentResult) : CreateResult
}

/** Outcome of changing a Chaton's backpack. [Unchanged] is not a refusal: the requested backpack equals the current one. */
enum class BackpackResult(val message: String?) {
    Done(null),
    Unchanged(null),
    NotFound("Ce Chaton n'existe plus."),
    InvalidCapacity("La capacité du sac doit être un nombre entier strictement positif."),
    OverCapacity("Le sac contient plus d'objets que sa capacité : retirez des objets ou gardez une capacité suffisante."),
    Unavailable("Modification du sac impossible : les données des Chatons ne sont pas disponibles."),
}

/**
 * The single owner of the Chaton collection in the process: current state, initial load (and one-time migration from
 * the former files), mutations, [SaveTracker], ordered saves, errors and retry. Created once by the Application and
 * given to every ViewModel, so Activity/ViewModel instances come and go without ever holding a second, possibly stale
 * copy or interrupting a pending save.
 *
 * Source of truth: chatons.json (through [store]). The former files are consulted ONLY when chatons.json does not
 * exist, once; as soon as it exists they are never read again, even if it later becomes unreadable (the collection is
 * then locked with an error, never silently rebuilt from old data).
 *
 * [talentCatalog] is required, never defaulted: it is only consulted to check that a talent exists when it is
 * attributed. Loading, saving and removing never use it, so stored talents are kept whatever the catalog says.
 *
 * [scope] must outlive any Activity (the Application's scope); this class never refers to an Activity.
 * A hard process kill before a write completes remains an accepted limit: nothing here promises absolute durability.
 */
class CharacterManager(
    private val store: ICharacterStore,
    private val scope: CoroutineScope,
    private val talentCatalog: ITalentCatalogSource,
    private val legacy: ILegacyDataSource = NoLegacyData,
    private val newId: () -> UUID = UUID::randomUUID,
) {
    private val _characters = mutableStateListOf<Character>()

    /** Live, read-only view: a cast to MutableList cannot modify the collection (it throws). */
    val characters: List<Character> = Collections.unmodifiableList(_characters)

    var loadStatus by mutableStateOf<LoadStatus>(LoadStatus.Loading); private set

    /** True when the last save failed; the in-memory state is kept and [onRetrySave] can retry. */
    var saveFailed by mutableStateOf(false); private set

    // Conflated: only the latest snapshot matters; the single consumer below keeps writes ordered, one at a time.
    private val saveRequests = Channel<Pair<Int, CharacterCollectionDto>>(Channel.CONFLATED)

    private val tracker = SaveTracker()

    /** Loaded, and the file on disk equals the in-memory collection (no save pending, running or failed). */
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
                LoadResult.Missing -> migrateOrStartEmpty()
                is LoadResult.Loaded -> install(result.collection.toDomain())
                is LoadResult.Failed -> loadStatus = LoadStatus.Failed(result.cause.message ?: "Lecture impossible")
            }
        }
    }

    private fun install(characters: List<Character>) {
        _characters.clear()
        _characters.addAll(characters)
        tracker.loaded()
        loadStatus = LoadStatus.Ready
    }

    /**
     * chatons.json does not exist. Without former files this is the first use. With them, the migration is fully
     * built and validated in memory, then written atomically; the collection becomes usable only once that first
     * write succeeded. On any problem nothing is written, the former files stay untouched and the error is shown.
     */
    private suspend fun migrateOrStartEmpty() {
        when (val old = legacy.read()) {
            LegacyReadResult.Absent -> install(emptyList())
            is LegacyReadResult.Failed -> loadStatus = LoadStatus.Failed(
                "Impossible de lire les anciennes données (${old.cause.message ?: "erreur de lecture"}). Les fichiers sont préservés et rien n'est modifié."
            )
            is LegacyReadResult.Found -> {
                val migrated = try {
                    migrateLegacy(old.characters, old.templates, newId).also { CharacterCollectionDto.of(it).validate() }
                } catch (e: MigrationException) {
                    loadStatus = LoadStatus.Failed(e.message ?: "Migration impossible"); return
                } catch (e: IllegalArgumentException) {
                    loadStatus = LoadStatus.Failed("Migration bloquée : données incohérentes (${e.message})."); return
                }
                val written = store.save(CharacterCollectionDto.of(migrated))
                if (written.isFailure) {
                    loadStatus = LoadStatus.Failed("Migration impossible : l'écriture initiale a échoué. Les anciens fichiers sont préservés ; vous pouvez réessayer.")
                    return
                }
                install(migrated)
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
     * Creates an AVAILABLE Chaton (no player, full points, empty backpack). Blank name -> first free "ChatonN"; blank
     * [backpackName] -> "Sac à dos". A capacity that is not strictly positive refuses the creation.
     */
    fun onCharacterCreated(
        name: String, strong: Int, smart: Int, cute: Int,
        backpackName: String = "", backpackCapacity: Int = Backpack.DEFAULT_CAPACITY,
    ): Boolean = create(name, strong, smart, cute, backpackName, backpackCapacity, CharacterTalents.EMPTY)

    /**
     * Same creation, with the two initial talents attributed in the same step: the attribution follows the rules and
     * the catalog check of [onInitialTalentsAssigned] (shared, not copied). If they are refused NOTHING is created
     * ([CreateResult.TalentsRefused]): the caller decides whether to offer a creation without talents.
     */
    fun onCharacterCreatedWithTalents(
        name: String, strong: Int, smart: Int, cute: Int,
        backpackName: String, backpackCapacity: Int, firstTalent: String, secondTalent: String,
    ): CreateResult {
        if (loadStatus != LoadStatus.Ready) return CreateResult.Invalid
        val edit = CharacterTalents.EMPTY.withInitial(firstTalent, secondTalent)
        if (edit is TalentEdit.Refused) return CreateResult.TalentsRefused(edit.result)
        catalogRefusal(listOf(firstTalent, secondTalent))?.let { return CreateResult.TalentsRefused(it) }
        val talents = (edit as TalentEdit.Changed).talents
        return if (create(name, strong, smart, cute, backpackName, backpackCapacity, talents)) CreateResult.Created else CreateResult.Invalid
    }

    /** The only place where a Chaton is built and added. */
    private fun create(
        name: String, strong: Int, smart: Int, cute: Int, backpackName: String, backpackCapacity: Int, talents: CharacterTalents,
    ): Boolean = mutate {
        var id = newId()
        while (it.any { c -> c.id == id }) id = newId()
        it.add(
            Character.create(
                id, name.trim().ifEmpty { nextDefaultName(it.map { c -> c.name }) }, strong, smart, cute,
                Backpack.normalized(backpackName, backpackCapacity)
            ).withTalents(talents)
        )
    }

    /**
     * Replaces the backpack of a Chaton, whatever its status: name, capacity and the complete new content, in one step
     * (a save happens only on [BackpackResult.Done]). Blank [name] keeps the current one. Items are trimmed, blank lines
     * dropped, order and duplicates kept. A capacity out of range, or smaller than the (cleaned) content, is refused
     * and nothing changes; a request equal to the current backpack is [BackpackResult.Unchanged], not an error.
     */
    fun onBackpackChanged(id: UUID, name: String, capacity: Int, items: List<String>): BackpackResult {
        if (loadStatus != LoadStatus.Ready) return BackpackResult.Unavailable
        val target = _characters.firstOrNull { it.id == id } ?: return BackpackResult.NotFound
        if (!Backpack.isValidCapacity(capacity)) return BackpackResult.InvalidCapacity
        val cleaned = Backpack.cleanItems(items)
        if (cleaned.size > capacity) return BackpackResult.OverCapacity
        val updated = Backpack.normalized(name.trim().ifEmpty { target.backpack.name }, capacity, cleaned)
        if (updated == target.backpack) return BackpackResult.Unchanged
        return if (update(id) { it.withBackpack(updated) }) BackpackResult.Done else BackpackResult.Unavailable
    }

    /**
     * Assigns an available Chaton to a player; the association is durable. Blank [playerName] -> first free
     * "JoueuseN". A player (compared ignoring case and surrounding spaces) can have only one Chaton.
     */
    fun onCharacterAssigned(id: UUID, playerName: String): AssignResult {
        if (loadStatus != LoadStatus.Ready) return AssignResult.Unavailable
        val target = _characters.firstOrNull { it.id == id } ?: return AssignResult.NotFound
        if (target.isAssigned) return AssignResult.NotAvailable
        val players = _characters.mapNotNull { it.playerName }
        val finalName = playerName.trim().ifEmpty { nextDefaultPlayerName(players) }
        if (players.any { playerKey(it) == playerKey(finalName) }) return AssignResult.PlayerNameTaken
        return if (update(id) { it.assignedTo(finalName) }) AssignResult.Done else AssignResult.Unavailable
    }

    /**
     * Removes only the association with the player: the Chaton becomes available again, keeping its id, name,
     * Qualities and points (a later assignment does not reset anything) and the player is free again.
     * A Chaton in play must be taken out of play first.
     */
    fun onCharacterUnassigned(id: UUID): UnassignResult {
        if (loadStatus != LoadStatus.Ready) return UnassignResult.Unavailable
        val target = _characters.firstOrNull { it.id == id } ?: return UnassignResult.NotFound
        if (target.isInPlay) return UnassignResult.InPlay
        if (!target.isAssigned) return UnassignResult.NotAssigned
        return if (update(id) { it.unassigned() }) UnassignResult.Done else UnassignResult.Unavailable
    }

    /** Puts an assigned Chaton in play. It is the same Chaton (no copy) and keeps all its data. */
    fun onPutInPlay(id: UUID): PutInPlayResult {
        if (loadStatus != LoadStatus.Ready) return PutInPlayResult.Unavailable
        val target = _characters.firstOrNull { it.id == id } ?: return PutInPlayResult.NotFound
        if (target.isInPlay) return PutInPlayResult.AlreadyInPlay
        if (!target.isAssigned) return PutInPlayResult.NotAssigned
        return if (update(id) { it.putInPlay() }) PutInPlayResult.Done else PutInPlayResult.Unavailable
    }

    /** Takes a Chaton out of the game. Nothing is deleted or reset: it stays assigned with its points. */
    fun onRemovedFromPlay(id: UUID): Boolean = update(id) { it.removedFromPlay() }

    /**
     * Blank name keeps the current one; current points are clamped to the new maximums. Qualities outside 1..6 are
     * refused: nothing changes and nothing is saved. [playerName] only applies to an assigned Chaton (blank keeps the
     * current one) and must stay unique; an available Chaton has no player.
     */
    fun onCharacterEdited(id: UUID, name: String, strong: Int, smart: Int, cute: Int, playerName: String = ""): Boolean =
        update(id) {
            it.edited(
                name.trim().ifEmpty { it.name }, strong, smart, cute,
                if (it.isAssigned) playerName.trim().ifEmpty { it.playerName } else null
            )
        }

    /** Deletes an AVAILABLE Chaton only: deleting an assigned one is not supported (refused, nothing changes). */
    fun onCharacterDeleted(id: UUID): Boolean = mutate {
        require(it.any { c -> c.id == id && c.isAvailable }) { "Only an available character can be deleted" }
        it.removeAll { c -> c.id == id }
    }

    fun onHeartChanged(id: UUID, delta: Int) = update(id) { it.withHeart(delta) }

    fun onFriendshipChanged(id: UUID, delta: Int) = update(id) { it.withFriendship(delta) }

    /**
     * Attributes the two initial talents of a Chaton, once and together (whatever its status). Both must exist in the
     * catalog now; nothing changes otherwise. See [TalentResult] for the refusals.
     */
    fun onInitialTalentsAssigned(id: UUID, first: String, second: String): TalentResult =
        attributeTalents(id, listOf(first, second)) { it.withInitial(first, second) }

    /** Adds an acquired talent (no limit). It must exist in the catalog now and not be held already. */
    fun onTalentAcquired(id: UUID, talentId: String): TalentResult =
        attributeTalents(id, listOf(talentId)) { it.withAcquired(talentId) }

    /** Removes an acquired talent. Never consults the catalog: possible when it is unavailable or the talent is unknown to it. */
    fun onTalentRemoved(id: UUID, talentId: String): TalentResult {
        val target = talentTarget(id)
        if (target is TalentTarget.Refused) return target.result
        return applyTalentEdit(id, (target as TalentTarget.Found).character.talents.withoutAcquired(talentId))
    }

    /** Rules first (no catalog needed to refuse), then the catalog check, taken once, on the added identifiers. */
    private fun attributeTalents(
        id: UUID, added: List<String>, edit: (CharacterTalents) -> TalentEdit,
    ): TalentResult {
        val target = talentTarget(id)
        if (target is TalentTarget.Refused) return target.result
        val result = edit((target as TalentTarget.Found).character.talents)
        if (result is TalentEdit.Refused) return result.result
        catalogRefusal(added)?.let { return it }
        return applyTalentEdit(id, result)
    }

    /** Null when every identifier of [added] exists in the catalog now; otherwise why not (catalog read once). */
    private fun catalogRefusal(added: List<String>): TalentResult? {
        val catalog = talentCatalog.current() ?: return TalentResult.CatalogUnavailable
        return if (added.any { catalog[it] == null }) TalentResult.UnknownTalent else null
    }

    private fun applyTalentEdit(id: UUID, edit: TalentEdit): TalentResult = when (edit) {
        is TalentEdit.Refused -> edit.result
        is TalentEdit.Changed ->
            if (update(id) { it.withTalents(edit.talents) }) TalentResult.Done else TalentResult.Unavailable
    }

    private sealed interface TalentTarget {
        data class Found(val character: Character) : TalentTarget
        data class Refused(val result: TalentResult) : TalentTarget
    }

    private fun talentTarget(id: UUID): TalentTarget {
        if (loadStatus != LoadStatus.Ready) return TalentTarget.Refused(TalentResult.Unavailable)
        val c = _characters.firstOrNull { it.id == id } ?: return TalentTarget.Refused(TalentResult.NotFound)
        return TalentTarget.Found(c)
    }

    private fun update(id: UUID, transform: (Character) -> Character): Boolean = mutate {
        val i = it.indexOfFirst { c -> c.id == id }
        require(i >= 0) { "Unknown character" }
        it[i] = transform(it[i])
    }

    /**
     * The only way the collection changes. Applies [change] to a copy and validates the result with the same rules as
     * the file format ([CharacterCollectionDto.validate], built on the [Character] invariants and
     * [com.musictrainer.dccompanion.persistence.validateConsistency]) BEFORE touching the real state. An invalid result
     * (or an unknown/loading collection) changes nothing and triggers no save; so does a result identical to the
     * current state (no new revision, an existing save failure is left as it is).
     */
    private fun mutate(change: (MutableList<Character>) -> Unit): Boolean {
        if (loadStatus != LoadStatus.Ready) return false
        val candidate = _characters.toMutableList()
        val dto = try {
            change(candidate)
            CharacterCollectionDto.of(candidate).also { it.validate() }
        } catch (e: IllegalArgumentException) {
            return false
        }
        if (candidate == _characters.toList()) return false
        _characters.clear()
        _characters.addAll(candidate)
        enqueue(dto)
        return true
    }

    private fun persist() = enqueue(CharacterCollectionDto.of(_characters.toList()))

    private fun enqueue(dto: CharacterCollectionDto) {
        saveRequests.trySend(tracker.changed() to dto)
    }
}
