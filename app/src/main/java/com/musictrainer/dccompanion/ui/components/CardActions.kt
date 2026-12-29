package com.musictrainer.dccompanion.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.musictrainer.dccompanion.Backpack
import com.musictrainer.dccompanion.R
import com.musictrainer.dccompanion.ui.theme.Bad
import com.musictrainer.dccompanion.ui.theme.Brown

/** Zone tactile confortable (tablette) ; icône de 28 dp. */
private val ActionTouchSize = 56.dp
private val ActionIconSize = 28.dp

/** Action d'une carte (icône teintée, libellé lu par TalkBack). */
internal class CardAction(
    val iconRes: Int, val description: String, val tint: Color, val enabled: Boolean = true, val onClick: () -> Unit
)

/** Action « Supprimer » (poubelle). */
internal fun deleteAction(subject: String, enabled: Boolean = true, onClick: () -> Unit) =
    CardAction(R.drawable.ic_action_delete, "Supprimer $subject", Bad, enabled, onClick)

/**
 * Actions d'une carte sous forme d'icônes : Modifier, puis les [actions] dans l'ordre donné, avec 8 dp entre
 * les boutons pour éviter les appuis accidentels. [subject] (nom du Chaton) complète le libellé lu par TalkBack.
 */
@Composable
internal fun CardActions(subject: String, onEdit: () -> Unit, vararg actions: CardAction) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        ActionIconButton(R.drawable.ic_action_edit, "Modifier $subject", Brown, true, onEdit)
        actions.forEach { ActionIconButton(it.iconRes, it.description, it.tint, it.enabled, it.onClick) }
    }
}

/**
 * Accès au sac à dos d'un Chaton : une icône sur la ligne des compteurs, à droite (jamais dans l'en-tête). Zone tactile
 * de 52 dp, la hauteur minimale des boutons de la ligne des compteurs de la fiche Partie. Le libellé lu par TalkBack
 * est le nom du sac et celui du Chaton ; le remplissage du sac n'est montré que dans la fenêtre du sac.
 */
@Composable
internal fun BackpackButton(backpack: Backpack, chatonName: String, onClick: () -> Unit) {
    ActionIconButton(
        R.drawable.ic_action_backpack, "${backpack.name} de $chatonName", Brown, true, onClick, BackpackTouchSize
    )
}

private val BackpackTouchSize = 52.dp

/** Ouvre l'inventaire collectif (lecture seule) depuis l'onglet Partie ; même icône et même zone tactile que le sac individuel. */
@Composable
internal fun GroupBackpackButton(onClick: () -> Unit) {
    ActionIconButton(R.drawable.ic_action_backpack, "Inventaire du groupe", Brown, true, onClick, BackpackTouchSize)
}

@Composable
private fun ActionIconButton(
    res: Int, description: String, tint: Color, enabled: Boolean, onClick: () -> Unit, touchSize: Dp = ActionTouchSize
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(touchSize)) {
        Image(
            painterResource(res), contentDescription = description,
            colorFilter = ColorFilter.tint(if (enabled) tint else Brown.copy(alpha = 0.4f)),
            modifier = Modifier.size(ActionIconSize)
        )
    }
}
