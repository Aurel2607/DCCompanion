package com.musictrainer.dccompanion

data class Character(
    val id: Int,
    val name: String,
    val strong: Int,
    val smart: Int,
    val cute: Int,
    val heart: Int,
    val friendship: Int,
) {
    val heartMax get() = strong + smart
    val friendshipMax get() = cute

    fun withHeart(delta: Int) = copy(heart = (heart + delta).coerceIn(0, heartMax))
    fun withFriendship(delta: Int) = copy(friendship = (friendship + delta).coerceIn(0, friendshipMax))

    /** Changes name/qualities; current points are kept, clamped to the new maximums. */
    fun edited(name: String, strong: Int, smart: Int, cute: Int): Character {
        val c = copy(name = name, strong = strong, smart = smart, cute = cute)
        return c.copy(heart = heart.coerceAtMost(c.heartMax), friendship = friendship.coerceAtMost(c.friendshipMax))
    }

    companion object {
        /** New characters start with full points. */
        fun create(id: Int, name: String, strong: Int, smart: Int, cute: Int) =
            Character(id, name, strong, smart, cute, strong + smart, cute)
    }
}

/** First free name among Chaton1, Chaton2, ... (case-insensitive). */
fun nextDefaultName(existing: List<String>): String {
    val used = existing.map { it.trim().lowercase() }.toSet()
    var n = 1
    while ("Chaton$n".lowercase() in used) n++
    return "Chaton$n"
}
