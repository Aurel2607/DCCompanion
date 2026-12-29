package com.musictrainer.dccompanion.talents

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.musictrainer.dccompanion.dataroot.DataRootManager
import com.musictrainer.dccompanion.dataroot.DataRootState
import com.musictrainer.dccompanion.dataroot.IRootFileReader
import com.musictrainer.dccompanion.dataroot.InaccessibleReason
import com.musictrainer.dccompanion.dataroot.RootFileResult
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The single owner of the talents catalog read from `referentiels/talents.json` under the configured data folder (see
 * [DataRootManager]). Created once by the Application; it only reads, and nothing else depends on it being available.
 *
 * Cycle: the catalog is (re)read when the state of the folder really changes ([DataRootManager.observe]) and on an
 * explicit [refresh]; never on a mere re-check that finds the same state. The file is read and parsed on [io].
 *
 * Never stale data:
 *  - [state] is DERIVED each time from the current folder state: a catalog is shown only while the folder it was read
 *    from is still the accessible configured one, so changing the folder shows [TalentCatalogState.Loading] at once;
 *  - a catalog is abandoned as soon as the folder is no longer accessible;
 *  - every read carries a ticket and its result is stored only if it is still the latest request, decided under a lock
 *    at the moment of storing. A slow read of a former folder can therefore never replace the current result, whether or
 *    not the provider honours the cancellation of its coroutine (a blocking SAF call may well ignore it).
 *
 * A [refresh] on the same folder keeps the shown catalog until the new result arrives (then replaces it, whatever it is).
 * Nothing here throws: an unexpected failure of the provider reads as an unreadable file.
 */
class TalentCatalogManager(
    private val dataRoot: DataRootManager,
    private val reader: IRootFileReader,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ITalentCatalogSource {
    /** A result and the folder it was read from. */
    private class Loaded(val directoryUri: String, val state: TalentCatalogState)

    private var loaded by mutableStateOf<Loaded?>(null)

    /** A read is in progress for the current folder. */
    var isLoading by mutableStateOf(false); private set

    private val lock = Any()
    private var ticket = 0L                    // latest request; guarded by lock
    private var lastRoot: DataRootState? = null // last folder state acted upon; guarded by lock

    /** Reads still running (tests wait for 0; a read cannot be interrupted once started). */
    internal val activeLoads = AtomicInteger()

    val state: TalentCatalogState
        get() = when (val root = dataRoot.state) {
            DataRootState.Loading -> TalentCatalogState.Loading
            DataRootState.NotConfigured -> TalentCatalogState.RootNotConfigured
            DataRootState.Unreadable -> TalentCatalogState.RootUnavailable(RootUnavailableReason.ConfigurationUnreadable)
            is DataRootState.Inaccessible -> TalentCatalogState.RootUnavailable(
                when (root.reason) {
                    InaccessibleReason.PermissionLost -> RootUnavailableReason.PermissionLost
                    InaccessibleReason.FolderUnavailable -> RootUnavailableReason.FolderUnavailable
                }
            )
            is DataRootState.Accessible ->
                loaded?.takeIf { it.directoryUri == root.directoryUri }?.state ?: TalentCatalogState.Loading
        }

    /** The catalog only while it is [TalentCatalogState.Available] (for the Chatons, which never depend on more). */
    override fun current(): TalentCatalog? = (state as? TalentCatalogState.Available)?.catalog

    init {
        dataRoot.observe(::onRootState) // also delivers the current state
    }

    fun onRefresh() { scope.launch { refresh() } }

    /** Checks the folder again, then re-reads the file (unless the check itself just started a read). */
    suspend fun refresh() {
        val before = synchronized(lock) { ticket }
        dataRoot.refresh()
        if (synchronized(lock) { ticket } == before) reload()
    }

    private fun onRootState(root: DataRootState) {
        val request: Pair<Long, String>? = synchronized(lock) {
            if (root == lastRoot) return
            lastRoot = root
            if (root is DataRootState.Accessible) {
                ++ticket to root.directoryUri
            } else {
                ticket++ // whatever is still being read is now obsolete
                loaded = null
                isLoading = false
                null
            }
        }
        request?.let { (t, uri) -> launchRead(t, uri) }
    }

    private fun reload() {
        val root = dataRoot.state as? DataRootState.Accessible ?: return
        val t = synchronized(lock) { ++ticket }
        launchRead(t, root.directoryUri)
    }

    private fun launchRead(requestTicket: Long, directoryUri: String) {
        isLoading = true
        activeLoads.incrementAndGet()
        scope.launch {
            try {
                val result = withContext(io) { readCatalog(directoryUri) }
                synchronized(lock) {
                    if (requestTicket == ticket) {
                        loaded = Loaded(directoryUri, result)
                        isLoading = false
                    }
                }
            } finally {
                activeLoads.decrementAndGet()
            }
        }
    }

    private fun readCatalog(directoryUri: String): TalentCatalogState = try {
        when (val file = reader.read(directoryUri, RELATIVE_PATH, MAX_BYTES)) {
            is RootFileResult.Found -> when (val parsed = TalentCatalogParser.parse(file.bytes)) {
                is TalentCatalogParseResult.Success -> TalentCatalogState.Available(parsed.catalog)
                is TalentCatalogParseResult.Failure -> TalentCatalogState.Invalid(parsed.problem)
            }
            RootFileResult.NotFound -> TalentCatalogState.FileMissing
            is RootFileResult.Ambiguous -> TalentCatalogState.Invalid(CatalogProblem(CatalogProblemKind.Ambiguous, "« ${file.name} »"))
            RootFileResult.TooLarge -> TalentCatalogState.Invalid(CatalogProblem(CatalogProblemKind.TooLarge))
            RootFileResult.Unreadable -> TalentCatalogState.Invalid(CatalogProblem(CatalogProblemKind.Unreadable))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        TalentCatalogState.Invalid(CatalogProblem(CatalogProblemKind.Unreadable))
    }

    companion object {
        /** Relative to the configured folder. */
        val RELATIVE_PATH = listOf("referentiels", "talents.json")
        const val MAX_BYTES = 1024 * 1024
    }
}
