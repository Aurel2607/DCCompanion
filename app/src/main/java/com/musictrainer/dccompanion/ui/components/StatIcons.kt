package com.musictrainer.dccompanion.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.musictrainer.dccompanion.R

/** Icône graphique d'une ressource (Points de cœur / d'amitié). Décorative : le libellé est porté par le parent. */
@Composable
internal fun StatIcon(heart: Boolean, tint: Color, size: Dp = 24.dp) {
    Image(
        painterResource(if (heart) R.drawable.ic_stat_heart else R.drawable.ic_stat_group),
        contentDescription = null, colorFilter = ColorFilter.tint(tint), modifier = Modifier.size(size)
    )
}

/**
 * Icône suivie d'une valeur. Lue comme [description] par TalkBack (l'icône seule n'a pas de libellé).
 */
@Composable
internal fun StatValue(
    heart: Boolean, tint: Color, valueText: String, description: String, textColor: Color,
    fontSize: TextUnit, iconSize: Dp, modifier: Modifier = Modifier
) {
    Row(
        modifier.clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
    ) {
        StatIcon(heart, tint, iconSize)
        Text(valueText, color = textColor, fontSize = fontSize, fontWeight = FontWeight.Bold)
    }
}
