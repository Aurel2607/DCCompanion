package com.musictrainer.dccompanion

data class Resolution(
    val complete: Boolean,
    val natural: Int,
    val total: Int,
    val needed: Int,
    val success: Boolean,
    val triple: Boolean,
)

/** Pure test resolution. [dice] holds only the active dice; null = not entered yet. */
fun resolve(quality: Int, difficulty: Int, dice: List<Int?>, friendship: Int): Resolution {
    val entered = dice.filterNotNull()
    val natural = entered.count { it <= quality }
    val total = minOf(4, natural + friendship)
    return Resolution(
        complete = entered.size == dice.size,
        natural = natural,
        total = total,
        needed = difficulty,
        success = total >= difficulty,
        triple = entered.groupBy { it }.any { it.value.size >= 3 },
    )
}
