package com.musictrainer.dccompanion.ui.chatons

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.layout.Layout
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.musictrainer.dccompanion.ui.theme.SectionAssignedBg
import com.musictrainer.dccompanion.ui.theme.SectionAssignedEdge
import com.musictrainer.dccompanion.ui.theme.SectionAssignedTitle
import com.musictrainer.dccompanion.ui.theme.SectionAvailableBg
import com.musictrainer.dccompanion.ui.theme.SectionAvailableEdge
import com.musictrainer.dccompanion.ui.theme.SectionAvailableTitle
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import com.musictrainer.dccompanion.Backpack
import androidx.compose.runtime.saveable.rememberSaveable
import com.musictrainer.dccompanion.CreateResult
import com.musictrainer.dccompanion.talents.TalentCatalogState
import com.musictrainer.dccompanion.talents.TalentCatalogViewModel
import com.musictrainer.dccompanion.talents.unavailableMessage
import com.musictrainer.dccompanion.ui.characters.BackpackSettings
import com.musictrainer.dccompanion.ui.characters.CreationTalents
import com.musictrainer.dccompanion.ui.components.BackpackButton
import com.musictrainer.dccompanion.ui.components.TalentsButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musictrainer.dccompanion.Character
import com.musictrainer.dccompanion.CharactersViewModel
import com.musictrainer.dccompanion.LoadStatus
import com.musictrainer.dccompanion.R
import com.musictrainer.dccompanion.ui.components.CardAction
import com.musictrainer.dccompanion.playerKey
import com.musictrainer.dccompanion.ui.characters.CharacterDialog
import com.musictrainer.dccompanion.ui.characters.PlayerNameDialog
import com.musictrainer.dccompanion.ui.components.Banner
import com.musictrainer.dccompanion.ui.components.BigButton
import com.musictrainer.dccompanion.ui.components.CardActions
import com.musictrainer.dccompanion.ui.components.deleteAction
import com.musictrainer.dccompanion.ui.components.LoadProblem
import com.musictrainer.dccompanion.ui.components.IndicatorFontSize
import com.musictrainer.dccompanion.ui.components.IndicatorIconSize
import com.musictrainer.dccompanion.ui.components.QualitiesRow
import com.musictrainer.dccompanion.ui.components.StatValue
import com.musictrainer.dccompanion.ui.theme.Bad
import com.musictrainer.dccompanion.ui.theme.Brown
import com.musictrainer.dccompanion.ui.theme.Card
import com.musictrainer.dccompanion.ui.theme.Gold
import com.musictrainer.dccompanion.ui.theme.Ink

/**
 * "Chatons" screen: every Chaton, in two sections. "Disponibles" = no player yet (can be assigned, edited, deleted);
 * "Attribués" = associated with a player, whether in play or not (flagged "EN JEU" when in play); one that is
 * not in play can be unassigned (back to available, data kept).
 * Creating a Chaton makes it available; assigning it to a player is a separate action.
 */
@Composable
fun ChatonsScreen(vm: CharactersViewModel, talentsVm: TalentCatalogViewModel) {
    var notice by remember { mutableStateOf<String?>(null) }
    // Saveable, like the form it opens: a rotation keeps the creation in progress.
    var creating by rememberSaveable { mutableStateOf(false) }
    var creationRefusal by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<Character?>(null) }
    var assigning by remember { mutableStateOf<Character?>(null) }
    var deleting by remember { mutableStateOf<Character?>(null) }
    var unassigning by remember { mutableStateOf<Character?>(null) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
            val status = vm.loadStatus
            if (status != LoadStatus.Ready) {
                LoadProblem(
                    status,
                    loadingText = "Chargement des Chatons…",
                    failedText = (status as? LoadStatus.Failed)?.message
                        ?: "Impossible de lire les Chatons enregistrés. Le fichier est préservé et rien n'est modifié.",
                ) { vm.onRetryLoad() }
                return@Column
            }
            if (vm.saveFailed) {
                Banner("Sauvegarde impossible : les données restent en mémoire.", "Réessayer") { vm.onRetrySave() }
            }
            BigButton("+ Créer un Chaton", Modifier.fillMaxWidth()) { creating = true }
            val available = vm.available
            val assigned = vm.assigned
            if (available.isEmpty() && assigned.isEmpty()) {
                Text(
                    "Aucun Chaton. Créez-en un, puis attribuez-le à une joueuse pour le mettre en jeu.",
                    color = Brown, fontSize = 18.sp, modifier = Modifier.padding(16.dp)
                )
            }
            // Deux panneaux teintés (sauge / bleu doux) séparés par un espace net ; les cartes, elles, ne changent pas
            // et restent disposées en 1 ou 2 colonnes selon l'orientation.
            val columns = if (landscape) 2 else 1
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                item(key = "panel-available") {
                    SectionPanel(
                        "Disponibles", R.drawable.ic_section_available, available, columns,
                        SectionColors(SectionAvailableBg, SectionAvailableEdge, SectionAvailableTitle)
                    ) { c ->
                        ChatonCard(c, onEdit = { editing = c }, onDelete = { deleting = c }, onAssign = { assigning = c }, onUnassign = {}, onBackpack = { vm.onBackpackOpened(c.id) }, onTalents = { vm.onTalentsOpened(c.id) })
                    }
                }
                item(key = "panel-assigned") {
                    SectionPanel(
                        "Attribués", R.drawable.ic_stat_group, assigned, columns,
                        SectionColors(SectionAssignedBg, SectionAssignedEdge, SectionAssignedTitle)
                    ) { c ->
                        ChatonCard(c, onEdit = { editing = c }, onDelete = {}, onAssign = {}, onUnassign = { unassigning = c }, onBackpack = { vm.onBackpackOpened(c.id) }, onTalents = { vm.onTalentsOpened(c.id) })
                    }
                }
            }
        }
    }

    if (creating) {
        val catalogState = talentsVm.state
        CharacterDialog(
            "Nouveau Chaton", onDismiss = { creating = false; creationRefusal = null },
            initialBackpack = BackpackSettings(Backpack.DEFAULT_NAME, Backpack.DEFAULT_CAPACITY),
            talents = CreationTalents(
                (catalogState as? TalentCatalogState.Available)?.catalog, catalogState.unavailableMessage, creationRefusal
            ),
            onTalentsEdited = { creationRefusal = null }
        ) { name, s, m, c, _, backpack, talents ->
            val backpackName = backpack?.name ?: ""
            val capacity = backpack?.capacity ?: Backpack.DEFAULT_CAPACITY
            // A pair: both initial talents, attributed with the creation (nothing is created if they are refused).
            // No pair: the creation without talents, which the form only offers explicitly.
            val result = if (talents == null) {
                if (vm.onCharacterCreated(name, s, m, c, backpackName, capacity)) CreateResult.Created else CreateResult.Invalid
            } else {
                vm.onCharacterCreatedWithTalents(name, s, m, c, backpackName, capacity, talents.first, talents.second)
            }
            if (result is CreateResult.TalentsRefused) {
                creationRefusal = result.result.message // the form stays open, with "Créer sans talents" offered
            } else {
                creating = false
                creationRefusal = null
            }
        }
    }
    editing?.let { target ->
        CharacterDialog(
            "Modifier le Chaton", onDismiss = { editing = null },
            initialName = target.name, initialStrong = target.strong,
            initialSmart = target.smart, initialCute = target.cute,
            initialPlayerName = target.playerName // null (available) hides the player field
        ) { name, s, m, c, player, _, _ ->
            val taken = player.isNotBlank() &&
                vm.characters.any { it.id != target.id && it.playerName?.let { p -> playerKey(p) } == playerKey(player) }
            if (taken) notice = "Modification refusée : une joueuse ne peut être associée qu'à un seul Chaton."
            else vm.onCharacterEdited(target.id, name, s, m, c, player)
            editing = null
        }
    }
    assigning?.let { target ->
        PlayerNameDialog(
            target.name, onDismiss = { assigning = null },
            onConfirm = { player -> notice = vm.onCharacterAssigned(target.id, player).message; assigning = null }
        )
    }
    notice?.let { message ->
        AlertDialog(
            onDismissRequest = { notice = null },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { notice = null }) { Text("OK") } }
        )
    }
    // Annuler (ou toucher à côté) ne déclenche aucune mutation ni sauvegarde.
    unassigning?.let { target ->
        AlertDialog(
            onDismissRequest = { unassigning = null },
            title = { Text("Désattribuer ?") },
            text = {
                Text(
                    "Désattribuer « ${target.name} » ? Il redevient disponible et ses données sont conservées ; " +
                        "la joueuse « ${target.playerName.orEmpty()} » n'est plus associée à ce Chaton."
                )
            },
            confirmButton = {
                TextButton(onClick = { notice = vm.onCharacterUnassigned(target.id).message; unassigning = null }) {
                    Text("Désattribuer", color = Bad)
                }
            },
            dismissButton = { TextButton(onClick = { unassigning = null }) { Text("Annuler") } }
        )
    }
    deleting?.let { target ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Supprimer ?") },
            text = { Text("Supprimer le Chaton « ${target.name} » ?") },
            confirmButton = {
                TextButton(onClick = { vm.onCharacterDeleted(target.id); deleting = null }) { Text("Supprimer", color = Bad) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Annuler") } }
        )
    }
}

private class SectionColors(val background: Color, val edge: Color, val title: Color)

/**
 * A tinted panel grouping one section: a header (icon, title, number of Chatons) and the cards in [columns] columns.
 * The cards are laid out as before (same width per column, same spacing); only the grouping is new.
 */
@Composable
private fun SectionPanel(
    title: String, iconRes: Int, characters: List<Character>, columns: Int, colors: SectionColors,
    card: @Composable (Character) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().background(colors.background, RoundedCornerShape(18.dp))
            .border(1.5.dp, colors.edge, RoundedCornerShape(18.dp)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp)
                .clearAndSetSemantics { contentDescription = "$title : ${characters.size}" },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(painterResource(iconRes), null, colorFilter = ColorFilter.tint(colors.title), modifier = Modifier.size(28.dp))
            Text(title, color = colors.title, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Box(Modifier.background(colors.title, RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 2.dp)) {
                Text("${characters.size}", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
        characters.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                row.forEach { c -> key(c.id) { Box(Modifier.weight(1f)) { card(c) } } }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) } // keeps the column width of a last, shorter row
            }
        }
    }
}

/**
 * Same visual language as the Partie card (header, Qualities, points). Available: Modifier, Attribuer (link) and
 * Supprimer, all as icons in the header. Assigned: Modifier, plus the "unlink" icon (Désattribuer) when not in play (no deletion); "EN JEU" badge when in play.
 */
@Composable
private fun ChatonCard(
    c: Character, onEdit: () -> Unit, onDelete: () -> Unit, onAssign: () -> Unit, onUnassign: () -> Unit,
    onBackpack: () -> Unit, onTalents: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().background(Card, RoundedCornerShape(14.dp))
            .border(2.dp, Brown, RoundedCornerShape(14.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Le nom (poids) cède la place au badge et aux boutons, mesurés en premier ; noms longs tronqués après 2 lignes.
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Brown)) { append(c.name) }
                    c.playerName?.let {
                        withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = Ink.copy(alpha = 0.6f))) { append(" ($it)") }
                    }
                },
                fontSize = 20.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
            )
            if (c.isInPlay) {
                Box(
                    Modifier.padding(horizontal = 4.dp)
                        .background(Gold, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("EN JEU", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            when {
                // Disponible : Modifier, Attribuer (link), Supprimer (poubelle).
                c.isAvailable -> CardActions(
                    c.name, onEdit,
                    CardAction(R.drawable.ic_action_link, "Attribuer ${c.name} à une joueuse", Brown, onClick = onAssign),
                    deleteAction(c.name, onClick = onDelete)
                )
                // Attribué : jamais de poubelle. En jeu, la désattribution n'est pas autorisée (il faut d'abord retirer
                // le Chaton du jeu) : même icône, désactivée et grisée.
                else -> CardActions(
                    c.name, onEdit,
                    CardAction(
                        R.drawable.ic_action_unlink, "Désattribuer ${c.name}", Brown,
                        enabled = !c.isInPlay, onClick = onUnassign
                    )
                )
            }
        }
        // Une seule ligne : cœur actuel/max, amitié actuelle/max | Costaud, Malin, Mignon. Mêmes taille de valeur et
        // pictogrammes partout. Les points sont en lecture seule : ce sont les données conservées (jamais réinitialisées ici).
        IndicatorsLine(
            points = {
                StatValue(
                    true, Bad, "${c.heart}/${c.heartMax}", "Points de cœur : ${c.heart} sur ${c.heartMax}",
                    Ink, IndicatorFontSize, IndicatorIconSize
                )
                StatValue(
                    false, Gold, "${c.friendship}/${c.friendshipMax}",
                    "Points d'amitié : ${c.friendship} sur ${c.friendshipMax}", Ink, IndicatorFontSize, IndicatorIconSize
                )
            },
            qualities = { QualitiesRow(c.strong, c.smart, c.cute, Ink, IndicatorFontSize, IndicatorIconSize) },
            action = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TalentsButton(c, onTalents)
                    BackpackButton(c.backpack, c.name, onBackpack)
                }
            }
        )
    }
}

/**
 * Points | Qualités sur une ligne, séparés par un fin délimiteur vertical. Si la ligne est trop étroite, les deux
 * groupes passent l'un sous l'autre (le délimiteur n'est alors pas affiché) : jamais de chevauchement ni de police réduite.
 * [action] (accès au sac à dos) reste à l'extrémité droite de la ligne des points : après les Qualités sur une ligne,
 * ou à droite des points lorsque les Qualités passent dessous.
 */
@Composable
private fun IndicatorsLine(points: @Composable () -> Unit, qualities: @Composable () -> Unit, action: @Composable () -> Unit) {
    Layout(
        content = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) { points() }
            Box(Modifier.width(1.dp).height(IndicatorIconSize).background(Brown.copy(alpha = 0.35f)))
            Row(verticalAlignment = Alignment.CenterVertically) { qualities() }
            Box { action() }
        },
        modifier = Modifier.fillMaxWidth()
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val p = measurables[0].measure(loose)
        val divider = measurables[1].measure(loose)
        val q = measurables[2].measure(loose)
        val a = measurables[3].measure(loose)
        val gap = 16.dp.roundToPx()
        val oneLine = p.width + gap + divider.width + gap + q.width + gap + a.width <= constraints.maxWidth
        if (oneLine) {
            val h = maxOf(p.height, q.height, a.height)
            layout(constraints.maxWidth, h) {
                p.placeRelative(0, (h - p.height) / 2)
                divider.placeRelative(p.width + gap, (h - divider.height) / 2)
                q.placeRelative(p.width + gap + divider.width + gap, (h - q.height) / 2)
                a.placeRelative(constraints.maxWidth - a.width, (h - a.height) / 2)
            }
        } else {
            val lineGap = 6.dp.roundToPx()
            val top = maxOf(p.height, a.height)
            layout(constraints.maxWidth, top + lineGap + q.height) {
                p.placeRelative(0, (top - p.height) / 2)
                a.placeRelative(constraints.maxWidth - a.width, (top - a.height) / 2)
                q.placeRelative(0, top + lineGap)
            }
        }
    }
}
