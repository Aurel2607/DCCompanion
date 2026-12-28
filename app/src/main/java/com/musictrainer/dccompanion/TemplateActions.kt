package com.musictrainer.dccompanion

import java.util.UUID

/*
 * Actions that involve both the group and the library. The ViewModels do not know each other: these functions are
 * the only place that combines them, and they re-check every condition at the moment of the action (never from a
 * state captured when a dialog was opened).
 *
 * Invariant kept: a sheet referenced by the group file on disk always exists in the library file on disk.
 *  - A sheet is put in play only if it still exists AND the library is confirmed on disk.
 *  - A sheet is deleted only if the group is confirmed on disk (no save pending, running or failed) and does not use it.
 */

/** Outcome of putting a library sheet in play. */
enum class PutInPlayResult(val message: String?) {
    Done(null),
    TemplateGone("Cette fiche n'existe plus dans la bibliothèque."),
    LibraryNotConfirmed("Mise en jeu impossible pour l'instant : la bibliothèque n'est pas encore sauvegardée. Réessayez dans un instant."),
    AlreadyInPlay("Cette fiche est déjà utilisée par un personnage actif."),
    GroupUnavailable("Mise en jeu impossible : la liste des personnages n'est pas disponible."),
}

/** Outcome of deleting a library sheet. */
enum class DeleteResult(val message: String?) {
    Done(null),
    InPlay("Cette fiche est utilisée par un personnage actif : retirez-le du groupe d'abord."),
    GroupNotConfirmed("Suppression impossible pour l'instant : la sauvegarde du groupe de personnages est en attente, a échoué ou le groupe est indisponible."),
    Unavailable("Suppression impossible : la fiche n'existe plus ou la bibliothèque est indisponible."),
}

/** [playerName] blank -> first free "JoueuseN". */
fun putTemplateInPlay(
    library: CharacterTemplatesViewModel, group: CharactersViewModel, id: UUID, playerName: String = "",
): PutInPlayResult {
    if (!library.isConfirmedOnDisk) return PutInPlayResult.LibraryNotConfirmed
    val template = library.templateForPlay(id) ?: return PutInPlayResult.TemplateGone
    if (group.loadStatus != LoadStatus.Ready) return PutInPlayResult.GroupUnavailable
    return if (group.onCharacterAddedFromTemplate(template, playerName)) PutInPlayResult.Done else PutInPlayResult.AlreadyInPlay
}

fun deleteTemplate(library: CharacterTemplatesViewModel, group: CharactersViewModel, id: UUID): DeleteResult {
    val inPlay = group.templatesInPlay
    if (inPlay is TemplatesInPlay.Unknown) return DeleteResult.GroupNotConfirmed
    if (!inPlay.allowsDeletionOf(id)) return DeleteResult.InPlay
    return if (library.onTemplateDeleted(id, inPlay)) DeleteResult.Done else DeleteResult.Unavailable
}
