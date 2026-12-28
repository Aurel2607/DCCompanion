package com.musictrainer.dccompanion

import java.util.UUID

data class Character(
    val id: Int,
    val name: String,
    val strong: Int,
    val smart: Int,
    val cute: Int,
    val heart: Int,
    val friendship: Int,
    /** Id of the [CharacterTemplate] this character was created from; null for manually created characters. */
    val templateId: UUID? = null,
    /** Name of the human player controlling this character; never blank. Belongs to the active character only. */
    val playerName: String,
) {
    // The single place where the character invariants live: persistence and managers rely on it, not on copies of it.
    init {
        require(strong in 1..6 && smart in 1..6 && cute in 1..6) { "Qualities must be between 1 and 6 (character $id)" }
        require(heart in 0..heartMax) { "Heart points out of range for character $id" }
        require(friendship in 0..friendshipMax) { "Friendship points out of range for character $id" }
        require(playerName.isNotBlank()) { "Player name must not be blank (character $id)" }
    }

    val heartMax get() = strong + smart
    val friendshipMax get() = cute

    fun withHeart(delta: Int) = copy(heart = (heart + delta).coerceIn(0, heartMax))
    fun withFriendship(delta: Int) = copy(friendship = (friendship + delta).coerceIn(0, friendshipMax))

    /** Changes name/qualities/player; current points are kept, clamped to the new maximums. */
    fun edited(name: String, strong: Int, smart: Int, cute: Int, playerName: String = this.playerName) = copy(
        name = name, strong = strong, smart = smart, cute = cute, playerName = playerName,
        heart = heart.coerceAtMost(strong + smart), friendship = friendship.coerceAtMost(cute)
    )

    companion object {
        /** New characters start with full points. */
        fun create(id: Int, name: String, strong: Int, smart: Int, cute: Int, playerName: String) =
            Character(id, name, strong, smart, cute, strong + smart, cute, null, playerName)

        /** Independent copy of the template's name and Qualities, with full points and a new character id. */
        fun fromTemplate(id: Int, template: CharacterTemplate, playerName: String) = Character(
            id, template.name, template.strong, template.smart, template.cute,
            template.strong + template.smart, template.cute, template.id, playerName
        )
    }
}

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
