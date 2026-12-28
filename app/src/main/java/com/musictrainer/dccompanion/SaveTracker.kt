package com.musictrainer.dccompanion

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/**
 * Tells whether what is on disk is exactly the in-memory state. Each change gets a new revision; a revision is
 * "confirmed" only once a save of that revision (or a later one) has succeeded. Writes can be pending, running or
 * failed: in all those cases [isConfirmed] is false, so comparing memory with the last write is never needed.
 */
internal class SaveTracker {
    private var revision by mutableIntStateOf(0)
    private var confirmed by mutableIntStateOf(0)

    val isConfirmed: Boolean get() = revision == confirmed

    /** Memory changed and a save is requested: returns the revision that save will carry. */
    fun changed(): Int = ++revision

    /** A save of [rev] succeeded. A failure simply never calls this. */
    fun saved(rev: Int) {
        confirmed = maxOf(confirmed, rev)
    }

    /** Memory was just (re)loaded from disk: both are the same by definition. */
    fun loaded() {
        confirmed = revision
    }
}
