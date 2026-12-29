package com.musictrainer.dccompanion

import com.musictrainer.dccompanion.talents.CharacterTalents
import java.util.UUID

/** Business status of a Chaton, derived from [Character.playerName] and [Character.inPlay]; never stored. */
enum class CharacterStatus { FREE, ASSOCIATED, IN_PLAY }

/**
 * A Chaton: the single entity of the model. Its [id] is a permanent random UUID, generated once at creation and never
 * changed. The business states are derived, not stored as separate collections:
 *  - available ([isAvailable]): no player ([playerName] is null);
 *  - assigned ([isAssigned]): durably associated with a player;
 *  - in play ([isInPlay]): assigned AND taking part in the current game ([inPlay]).
 * Taking a Chaton out of play only clears [inPlay]: nothing else about it changes.
 */
data class Character(
    val id: UUID,
    val name: String,
    val strong: Int,
    val smart: Int,
    val cute: Int,
    val heart: Int,
    val friendship: Int,
    /** Name of the player this Chaton is assigned to; null = available. Never blank when present. */
    val playerName: String? = null,
    /** Taking part in the current game. Only an assigned Chaton can be in play. */
    val inPlay: Boolean = false,
    /** The Chaton's single container; belongs to the Chaton whatever its status, and is never reset by a status change. */
    val backpack: Backpack = Backpack.default(),
    /** The Chaton's talents (identifiers only); belong to the Chaton whatever its status, like the backpack. */
    val talents: CharacterTalents = CharacterTalents.EMPTY,
) {
    // The single place where the character invariants live: persistence and the manager rely on it, not on copies of it.
    init {
        require(strong in 1..6 && smart in 1..6 && cute in 1..6) { "Qualities must be between 1 and 6 (character $id)" }
        require(heart in 0..heartMax) { "Heart points out of range for character $id" }
        require(friendship in 0..friendshipMax) { "Friendship points out of range for character $id" }
        require(playerName == null || playerName.isNotBlank()) { "Player name must not be blank (character $id)" }
        require(!inPlay || playerName != null) { "Only an assigned character can be in play (character $id)" }
    }

    val heartMax get() = strong + smart
    val friendshipMax get() = cute

    /** The only place where [playerName] and [inPlay] are interpreted as a status. Derived, never persisted. */
    val status: CharacterStatus
        get() = when {
            playerName == null -> CharacterStatus.FREE
            inPlay -> CharacterStatus.IN_PLAY
            else -> CharacterStatus.ASSOCIATED
        }

    val isAvailable get() = status == CharacterStatus.FREE
    val isAssigned get() = status != CharacterStatus.FREE
    val isInPlay get() = status == CharacterStatus.IN_PLAY

    fun withHeart(delta: Int) = copy(heart = (heart + delta).coerceIn(0, heartMax))
    fun withFriendship(delta: Int) = copy(friendship = (friendship + delta).coerceIn(0, friendshipMax))

    /** Changes name/qualities (and the player of an assigned Chaton); points are kept, clamped to the new maximums. */
    fun edited(name: String, strong: Int, smart: Int, cute: Int, playerName: String? = this.playerName) = copy(
        name = name, strong = strong, smart = smart, cute = cute, playerName = playerName,
        heart = heart.coerceAtMost(strong + smart), friendship = friendship.coerceAtMost(cute)
    )

    fun assignedTo(player: String) = copy(playerName = player)

    /** Only clears the association with the player: identity, name, Qualities and points are untouched. */
    fun unassigned() = copy(playerName = null)
    fun putInPlay() = copy(inPlay = true)
    fun removedFromPlay() = copy(inPlay = false)
    fun withBackpack(backpack: Backpack) = copy(backpack = backpack)
    fun withTalents(talents: CharacterTalents) = copy(talents = talents)

    companion object {
        /** A new Chaton is available (no player), starts with full points and an empty backpack. */
        fun create(id: UUID, name: String, strong: Int, smart: Int, cute: Int, backpack: Backpack = Backpack.default()) =
            Character(id, name, strong, smart, cute, strong + smart, cute, backpack = backpack)
    }
}

/** Two player names are the same player when they are equal ignoring case and surrounding spaces. */
fun playerKey(name: String) = name.trim().lowercase()

/** First free "<prefix>N" (N = 1, 2, ...), compared case-insensitively. Shared by Chaton and Joueuse names. */
fun nextAvailableName(prefix: String, existing: List<String>): String {
    val used = existing.map { it.trim().lowercase() }.toSet()
    var n = 1
    while ("$prefix$n".lowercase() in used) n++
    return "$prefix$n"
}

/** First free name among Chaton1, Chaton2, ... (case-insensitive). */
fun nextDefaultName(existing: List<String>): String = nextAvailableName("Chaton", existing)

/** First free name among Joueuse1, Joueuse2, ... (case-insensitive). */
fun nextDefaultPlayerName(existing: List<String>): String = nextAvailableName("Joueuse", existing)
