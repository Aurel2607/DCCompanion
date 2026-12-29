package com.musictrainer.dccompanion.talents

/** Why the definition of a held talent cannot be shown. */
enum class UnresolvedReason(val message: String) {
    CatalogUnavailable("Définition indisponible : le référentiel n'est pas disponible."),
    NotInCatalog("Définition introuvable dans le référentiel."),
}

/** One held talent as it is displayed: with its definition, or as a bare identifier with the reason it has none. */
sealed interface TalentLine {
    val id: String

    data class Defined(val definition: TalentDefinition) : TalentLine {
        override val id: String get() = definition.id
    }

    data class Unresolved(override val id: String, val reason: UnresolvedReason) : TalentLine
}

/** What the talent is called on screen: its name, or its identifier when it has no definition. */
val TalentLine.label: String
    get() = when (this) {
        is TalentLine.Defined -> definition.name
        is TalentLine.Unresolved -> id
    }

/** Resolves [ids] against [catalog] (null = unavailable), keeping their order. Never drops an identifier. */
fun resolveTalentLines(ids: List<String>, catalog: TalentCatalog?): List<TalentLine> = ids.map { id ->
    when {
        catalog == null -> TalentLine.Unresolved(id, UnresolvedReason.CatalogUnavailable)
        else -> catalog[id]?.let { TalentLine.Defined(it) } ?: TalentLine.Unresolved(id, UnresolvedReason.NotInCatalog)
    }
}

/** The talents that can still be chosen: the catalog in the order of its file, without those already held or [alsoExcluded]. */
fun selectableTalents(
    catalog: TalentCatalog, held: CharacterTalents, alsoExcluded: Collection<String> = emptyList(),
): List<TalentDefinition> = catalog.talents.filter { it.id !in held && it.id !in alsoExcluded }

/** One sentence saying why no catalog is available in this state; null when it is [TalentCatalogState.Available]. */
val TalentCatalogState.unavailableMessage: String?
    get() = when (this) {
        TalentCatalogState.Loading -> "Le référentiel des talents est en cours de chargement."
        TalentCatalogState.RootNotConfigured -> "Le dossier de données n'est pas configuré."
        is TalentCatalogState.RootUnavailable -> reason.message
        TalentCatalogState.FileMissing -> "Le fichier « referentiels/talents.json » n'existe pas dans le dossier de données."
        is TalentCatalogState.Invalid -> problem.message
        is TalentCatalogState.Available -> null
    }

val RootUnavailableReason.message: String
    get() = when (this) {
        RootUnavailableReason.PermissionLost -> "L'autorisation d'accès au dossier a été perdue."
        RootUnavailableReason.FolderUnavailable -> "Le dossier est introuvable (carte retirée ou dossier déplacé)."
        RootUnavailableReason.ConfigurationUnreadable -> "La configuration enregistrée du dossier est illisible."
    }
