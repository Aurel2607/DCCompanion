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
import androidx.compose.ui.unit.dp
import com.musictrainer.dccompanion.R
import com.musictrainer.dccompanion.ui.theme.Bad
import com.musictrainer.dccompanion.ui.theme.Brown

/** Zone tactile confortable (tablette) ; icône de 28 dp. */
private val ActionTouchSize = 56.dp
private val ActionIconSize = 28.dp

/** Seconde action d'une carte (icône teintée, libellé lu par TalkBack). */
internal class CardAction(
    val iconRes: Int, val description: String, val tint: Color, val enabled: Boolean = true, val onClick: () -> Unit
)

/**
 * Actions d'une carte sous forme d'icônes, avec un espace entre les deux pour éviter les appuis accidentels :
 * Modifier, puis une seconde action ([action]). [subject] (nom du Chaton) complète le libellé lu par TalkBack.
 */
@Composable
internal fun CardActions(subject: String, onEdit: () -> Unit, action: CardAction) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        ActionIconButton(R.drawable.ic_action_edit, "Modifier $subject", Brown, true, onEdit)
        ActionIconButton(action.iconRes, action.description, action.tint, action.enabled, action.onClick)
    }
}

/** Modifier + Supprimer. */
@Composable
internal fun CardActions(subject: String, onEdit: () -> Unit, onDelete: () -> Unit, canDelete: Boolean = true) =
    CardActions(subject, onEdit, CardAction(R.drawable.ic_action_delete, "Supprimer $subject", Bad, canDelete, onDelete))

@Composable
private fun ActionIconButton(res: Int, description: String, tint: Color, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(ActionTouchSize)) {
        Image(
            painterResource(res), contentDescription = description,
            colorFilter = ColorFilter.tint(if (enabled) tint else Brown.copy(alpha = 0.4f)),
            modifier = Modifier.size(ActionIconSize)
        )
    }
}
