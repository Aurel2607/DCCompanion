package com.musictrainer.dccompanion.ui.components

import androidx.annotation.DrawableRes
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
import androidx.compose.ui.unit.sp
import com.musictrainer.dccompanion.R
import com.musictrainer.dccompanion.ui.theme.Mauve
import com.musictrainer.dccompanion.ui.theme.MutedBlue
import com.musictrainer.dccompanion.ui.theme.Terracotta

/** Dimensions de référence des indicateurs (valeurs et pictogrammes), communes aux onglets Partie et Chatons. */
internal val IndicatorFontSize = 24.sp
internal val IndicatorIconSize = 28.dp

/** Icône graphique teintée. Décorative : le libellé est porté par le parent. */
@Composable
private fun TintedIcon(@DrawableRes res: Int, tint: Color, size: Dp) {
    Image(
        painterResource(res), contentDescription = null,
        colorFilter = ColorFilter.tint(tint), modifier = Modifier.size(size)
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
    IconValue(
        if (heart) R.drawable.ic_stat_heart else R.drawable.ic_stat_group, tint, valueText, description,
        textColor, fontSize, iconSize, modifier, Alignment.CenterHorizontally
    )
}

/**
 * Les trois Qualités sous forme de pictogrammes suivis de leur valeur (Costaud, Malin, Mignon).
 * Chaque Qualité est lue « Costaud 3 » par TalkBack. Les formulaires de saisie gardent leurs libellés textuels.
 */
@Composable
internal fun QualitiesRow(
    strong: Int, smart: Int, cute: Int, textColor: Color, fontSize: TextUnit, iconSize: Dp,
    modifier: Modifier = Modifier
) {
    Row(
        modifier, verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        IconValue(R.drawable.ic_quality_strong, Terracotta, "$strong", "Costaud $strong", textColor, fontSize, iconSize)
        IconValue(R.drawable.ic_quality_smart, MutedBlue, "$smart", "Malin $smart", textColor, fontSize, iconSize)
        IconValue(R.drawable.ic_quality_cute, Mauve, "$cute", "Mignon $cute", textColor, fontSize, iconSize)
    }
}

@Composable
private fun IconValue(
    @DrawableRes res: Int, tint: Color, valueText: String, description: String, textColor: Color,
    fontSize: TextUnit, iconSize: Dp, modifier: Modifier = Modifier,
    horizontal: Alignment.Horizontal = Alignment.Start
) {
    Row(
        modifier.clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp, horizontal)
    ) {
        TintedIcon(res, tint, iconSize)
        Text(valueText, color = textColor, fontSize = fontSize, fontWeight = FontWeight.Bold)
    }
}
