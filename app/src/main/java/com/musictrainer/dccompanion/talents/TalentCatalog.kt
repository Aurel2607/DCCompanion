package com.musictrainer.dccompanion.talents

import java.util.Collections

/**
 * One entry of the talents reference (read-only data that lives outside the application). The [id] is stable and is
 * the only link other data may keep to a talent: it is never derived from the [name]. The constructor holds the
 * invariants, so a definition that exists is valid.
 */
data class TalentDefinition(val id: String, val name: String, val description: String) {
    init {
        require(isValidId(id)) { "Invalid talent id" }
        require(name.isNotBlank()) { "Talent name must not be blank (talent $id)" }
        require(description.isNotBlank()) { "Talent description must not be blank (talent $id)" }
    }

    companion object {
        private val ID_PATTERN = Regex("[a-z][a-z0-9_]*")

        /** Lowercase ASCII letters, digits and underscores, starting with a letter. */
        fun isValidId(id: String) = ID_PATTERN.matches(id)
    }
}

/** The whole reference as read from one file: its format [version] and the [talents] in the order of the file. */
class TalentCatalog(val version: Int, talents: List<TalentDefinition>) {
    val talents: List<TalentDefinition> = Collections.unmodifiableList(talents.toList())

    init {
        require(this.talents.map { it.id }.toSet().size == this.talents.size) { "Duplicate talent ids" }
    }

    operator fun get(id: String): TalentDefinition? = talents.firstOrNull { it.id == id }

    override fun equals(other: Any?) = other is TalentCatalog && version == other.version && talents == other.talents
    override fun hashCode() = version * 31 + talents.hashCode()
    override fun toString() = "TalentCatalog(version=$version, talents=${talents.size})"

    companion object {
        /** The only format version this application reads. */
        const val SUPPORTED_VERSION = 1
    }
}

enum class CatalogProblemKind {
    Unreadable, TooLarge, NotUtf8, NotJson, Structure, InvalidId, DuplicateId, UnsupportedVersion, NewerVersion, Ambiguous,
}

/** Why a talents file cannot be used. [detail] points at the cause (rank, field, id or name) and never quotes the content. */
data class CatalogProblem(val kind: CatalogProblemKind, val detail: String? = null) {
    val message: String
        get() {
            val base = when (kind) {
                CatalogProblemKind.Unreadable -> "Le fichier existe mais n'a pas pu être lu."
                CatalogProblemKind.TooLarge -> "Le fichier dépasse la taille maximale admise (1 Mio)."
                CatalogProblemKind.NotUtf8 -> "Le fichier n'est pas un texte UTF-8 valide."
                CatalogProblemKind.NotJson -> "Le fichier n'est pas un JSON valide."
                CatalogProblemKind.Structure -> "La structure du fichier est invalide."
                CatalogProblemKind.InvalidId ->
                    "Identifiant de talent invalide (minuscules, chiffres et _ ; il doit commencer par une lettre)."
                CatalogProblemKind.DuplicateId -> "Identifiant de talent en double."
                CatalogProblemKind.UnsupportedVersion ->
                    "Version du format non prise en charge (la version ${TalentCatalog.SUPPORTED_VERSION} est attendue)."
                CatalogProblemKind.NewerVersion ->
                    "Ce fichier utilise une version plus récente du format que celle de l'application : mettez l'application à jour."
                CatalogProblemKind.Ambiguous -> "Plusieurs éléments portent le même nom : le fichier à lire est ambigu."
            }
            return if (detail == null) base else "$base ($detail)"
        }
}

enum class RootUnavailableReason { PermissionLost, FolderUnavailable, ConfigurationUnreadable }

/** What the Talents tab shows. Never describes data of another folder than the configured one. */
sealed interface TalentCatalogState {
    /** Waiting for the folder check or for the file. */
    data object Loading : TalentCatalogState

    /** No folder configured: a normal state, the application works without the reference. */
    data object RootNotConfigured : TalentCatalogState

    data class RootUnavailable(val reason: RootUnavailableReason) : TalentCatalogState

    /** The folder is readable but `referentiels/talents.json` is not there. */
    data object FileMissing : TalentCatalogState

    data class Invalid(val problem: CatalogProblem) : TalentCatalogState

    data class Available(val catalog: TalentCatalog) : TalentCatalogState
}
