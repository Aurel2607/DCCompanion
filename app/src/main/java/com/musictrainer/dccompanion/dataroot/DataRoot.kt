package com.musictrainer.dccompanion.dataroot

/** The configured external data folder as stored. [displayName] and [displayLocation] are display caches only. */
data class StoredDataRoot(val directoryUri: String, val displayName: String?, val displayLocation: String?)

/** Why a configured folder cannot be read right now. */
enum class InaccessibleReason { PermissionLost, FolderUnavailable }

/** What the user sees: never throws, never blocks the rest of the application. */
sealed interface DataRootState {
    /** Not checked yet. */
    data object Loading : DataRootState

    /** Never configured: a valid state, the application works without external data. */
    data object NotConfigured : DataRootState

    data class Accessible(val directoryUri: String, val name: String?, val location: String?) : DataRootState

    data class Inaccessible(
        val reason: InaccessibleReason, val directoryUri: String, val name: String?, val location: String?,
    ) : DataRootState

    /** The stored configuration cannot be understood. It is never rewritten by a load; picking a folder replaces it. */
    data object Unreadable : DataRootState
}

/** Outcome of picking a folder. [message] is shown in the configuration window; null for a plain success. */
enum class DataRootOutcome(val message: String?) {
    Configured("Dossier configuré."),
    Replaced("Dossier remplacé."),
    Restored("Accès au dossier rétabli."),
    AlreadyConfigured("Ce dossier est déjà configuré et accessible."),
    InvalidFolder("Ce dossier ne peut pas être utilisé : il est illisible ou n'est pas un dossier."),
    PermissionRefused("Autorisation d'accès refusée : la configuration précédente est conservée."),
    StillInaccessible("Le dossier reste inaccessible : l'autorisation est conservée, vérifiez la carte ou le dossier puis réessayez."),
    StorageFailed("La configuration n'a pas pu être enregistrée : la configuration précédente est conservée."),
    StorageUncertain(
        "L'enregistrement a échoué et la configuration précédente n'a pas pu être confirmée. " +
            "Les autorisations sont conservées ; l'état est dégradé."
    ),
    StorageUncertainPending("Changement refusé : l'état de la configuration n'est pas confirmé. Réessayez d'abord."),
}

enum class DataRootSaveStatus {
    /** Written. */
    SAVED,

    /** Not written, and the previous configuration is confirmed back in place. */
    NOT_SAVED,

    /** Not written and the previous configuration could NOT be confirmed back: what is stored is unknown. */
    UNCERTAIN,
}

/** [root] is null when never configured (or when [succeeded] is false). [isStorageUncertain]: see [DataRootSaveStatus.UNCERTAIN]. */
class DataRootLoadResult(val succeeded: Boolean, val isStorageUncertain: Boolean, val root: StoredDataRoot?)

/** Persistence of the single configured folder. Blocking: never call it on the main thread. */
interface IDataRootStore {
    fun load(): DataRootLoadResult
    fun save(root: StoredDataRoot): DataRootSaveStatus
}

/** The Storage Access Framework side. Read access only. Blocking (inter-process): never call it on the main thread. */
interface IDataRootAccess {
    /** Keeps the read permission across restarts. False when the system refuses. */
    fun takeReadPermission(directoryUri: String): Boolean
    fun releaseReadPermission(directoryUri: String)

    /** A persisted read permission for this same folder exists. */
    fun hasReadPermission(directoryUri: String): Boolean

    /** Name of the folder, read for real: null when it is missing, not a folder, or not readable. */
    fun readRootDisplayName(directoryUri: String): String?
    fun readDisplayLocation(directoryUri: String): String?

    /** Same provider and same tree document id (no provider call). */
    fun isSameDirectory(firstUri: String, secondUri: String): Boolean
}
