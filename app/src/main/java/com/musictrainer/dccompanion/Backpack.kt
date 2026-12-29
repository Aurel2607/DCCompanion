package com.musictrainer.dccompanion

import java.util.Collections

/**
 * The single container of a Chaton: a [name], a [capacity] and the [items] it holds (free text lines, in the order
 * entered, duplicates allowed). Immutable value: [items] is a read-only copy, so nothing outside can change it
 * without going through [CharacterManager].
 *
 * The constructor is strict and holds the invariants (it is what the file format uses: a stored backpack that breaks
 * them is rejected, never repaired). [normalized] cleans user input first (trim, blank lines removed, order kept).
 */
class Backpack(val name: String, val capacity: Int, items: List<String>) {
    val items: List<String> = Collections.unmodifiableList(items.toList())

    init {
        require(name.isNotBlank() && name == name.trim()) { "Backpack name must be non-blank and trimmed" }
        require(isValidCapacity(capacity)) { "Backpack capacity must be a strictly positive integer" }
        require(this.items.size <= capacity) { "Backpack holds more items than its capacity" }
        require(this.items.all { it.isNotBlank() && it == it.trim() }) { "Backpack items must be non-blank and trimmed" }
    }

    override fun equals(other: Any?) =
        other is Backpack && name == other.name && capacity == other.capacity && items == other.items

    override fun hashCode() = (name.hashCode() * 31 + capacity) * 31 + items.hashCode()
    override fun toString() = "Backpack(name=$name, capacity=$capacity, items=$items)"

    companion object {
        const val DEFAULT_NAME = "Sac à dos"
        const val DEFAULT_CAPACITY = 5

        /** Any strictly positive integer: there is no business upper bound. */
        fun isValidCapacity(capacity: Int) = capacity > 0

        fun default() = Backpack(DEFAULT_NAME, DEFAULT_CAPACITY, emptyList())

        /** Trims every line and drops the blank ones, keeping the relative order. */
        fun cleanItems(items: List<String>) = items.map { it.trim() }.filter { it.isNotEmpty() }

        /** From user input: blank [name] -> [DEFAULT_NAME]; items cleaned. Throws [IllegalArgumentException] if invalid. */
        fun normalized(name: String, capacity: Int, items: List<String> = emptyList()) =
            Backpack(name.trim().ifEmpty { DEFAULT_NAME }, capacity, cleanItems(items))
    }
}
