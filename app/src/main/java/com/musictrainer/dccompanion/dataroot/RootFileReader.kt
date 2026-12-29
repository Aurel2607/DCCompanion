package com.musictrainer.dccompanion.dataroot

/** Outcome of reading one file under the configured folder. */
sealed interface RootFileResult {
    class Found(val bytes: ByteArray) : RootFileResult

    /** No such file, or the path stops at something that is not what it should be (a file instead of a folder...). */
    data object NotFound : RootFileResult

    /** Several documents of one folder carry the name [name]: nothing is guessed. */
    data class Ambiguous(val name: String) : RootFileResult

    data object TooLarge : RootFileResult

    data object Unreadable : RootFileResult
}

/**
 * Reads a file by its path relative to the configured folder (read-only). The path is a list of names, one per level:
 * only the levels it names are looked at, never a whole tree. Blocking (inter-process): never on the main thread.
 */
interface IRootFileReader {
    fun read(directoryUri: String, relativePath: List<String>, maxBytes: Int): RootFileResult
}

/** One document of a folder, as listed by the provider. */
class ChildEntry(val documentId: String, val displayName: String, val isDirectory: Boolean)

sealed interface ChildResolution {
    class Found(val entry: ChildEntry) : ChildResolution
    data object NotFound : ChildResolution
    data object Ambiguous : ChildResolution
}

/**
 * Picks the child of a folder named exactly [name] (case-sensitive). More than one document with that name, whatever
 * its type, is [ChildResolution.Ambiguous]: the first one is never taken arbitrarily. A single match of the wrong type
 * (a file where a folder is needed, or the reverse) is [ChildResolution.NotFound]. Pure, so the provider-specific part
 * stays as thin as possible.
 */
fun resolveChild(entries: List<ChildEntry>, name: String, expectDirectory: Boolean): ChildResolution {
    val matches = entries.filter { it.displayName == name }
    return when {
        matches.isEmpty() -> ChildResolution.NotFound
        matches.size > 1 -> ChildResolution.Ambiguous
        matches[0].isDirectory != expectDirectory -> ChildResolution.NotFound
        else -> ChildResolution.Found(matches[0])
    }
}
