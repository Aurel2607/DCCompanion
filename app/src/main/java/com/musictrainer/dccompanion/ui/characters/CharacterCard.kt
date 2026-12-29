package com.musictrainer.dccompanion.ui.characters

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musictrainer.dccompanion.Character
import com.musictrainer.dccompanion.R
import com.musictrainer.dccompanion.ui.components.CardAction
import com.musictrainer.dccompanion.ui.components.BackpackButton
import com.musictrainer.dccompanion.ui.components.TalentsButton
import com.musictrainer.dccompanion.ui.components.BigButton
import com.musictrainer.dccompanion.ui.components.CardActions
import com.musictrainer.dccompanion.ui.components.IndicatorFontSize
import com.musictrainer.dccompanion.ui.components.IndicatorIconSize
import com.musictrainer.dccompanion.ui.components.QualitiesRow
import com.musictrainer.dccompanion.ui.components.StatValue
import com.musictrainer.dccompanion.ui.theme.Bad
import com.musictrainer.dccompanion.ui.theme.Brown
import com.musictrainer.dccompanion.ui.theme.Card
import com.musictrainer.dccompanion.ui.theme.Gold
import com.musictrainer.dccompanion.ui.theme.Ink

// Rythme vertical de la fiche : les icônes d'action (28 dp) sont centrées dans une zone tactile de 56 dp, soit
// 14 dp de marge invisible au-dessus et au-dessous. Le haut de la carte n'ajoute donc pas de marge, et l'écart
// visible entre l'en-tête et les Qualités (≈ 14 dp) est repris entre les Qualités et les compteurs.
private val CardSideInset = 12.dp
private val CardBottomInset = 14.dp
private val CountersTopGap = 12.dp

@Composable
internal fun CharacterCard(
    c: Character, onHeart: (Int) -> Unit, onFriendship: (Int) -> Unit, onEdit: () -> Unit, onRemoveFromPlay: () -> Unit,
    onBackpack: () -> Unit, onTalents: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().background(Card, RoundedCornerShape(14.dp))
            .border(2.dp, Brown, RoundedCornerShape(14.dp))
            .padding(start = CardSideInset, end = CardSideInset, top = 0.dp, bottom = CardBottomInset)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Nom du Chaton (gras) suivi de la joueuse (atténuée) dans un seul texte :
            // les noms longs passent à la ligne ensemble, tronqués au-delà de 2 lignes.
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Brown)) { append(c.name) }
                    withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = Ink.copy(alpha = 0.6f))) {
                        append(" (${c.playerName.orEmpty()})")
                    }
                },
                fontSize = 20.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (c.heart == 0) {
                // Indicateur compact dans l'en-tête (pas de bandeau : la hauteur de la carte reste stable).
                // Le nom a un poids : l'indicateur, mesuré en premier, reste visible même avec des noms longs.
                Text(
                    "💤", fontSize = 22.sp,
                    modifier = Modifier.padding(horizontal = 4.dp)
                        .clearAndSetSemantics { contentDescription = "Temporairement hors-jeu" }
                )
            }
            CardActions(
                c.name, onEdit,
                CardAction(R.drawable.ic_action_remove_from_play, "Retirer du jeu ${c.name}", Brown, onClick = onRemoveFromPlay)
            )
        }
        QualitiesRow(c.strong, c.smart, c.cute, Ink, IndicatorFontSize, IndicatorIconSize)
        Row(
            Modifier.padding(top = CountersTopGap), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Counter(true, "Points de cœur", c.heart, c.heartMax, Bad, Modifier.weight(1f)) { onHeart(it) }
            Counter(false, "Points d'amitié", c.friendship, c.friendshipMax, Gold, Modifier.weight(1f)) {
                onFriendship(it)
            }
            // À l'extrémité droite de la ligne des compteurs : talents, puis sac à dos.
            TalentsButton(c, onTalents)
            BackpackButton(c.backpack, c.name, onBackpack)
        }
    }
}

@Composable
private fun Counter(
    heart: Boolean, label: String, value: Int, max: Int, color: Color, modifier: Modifier, onDelta: (Int) -> Unit
) {
    // Icône (colorée comme la valeur) à gauche de la valeur, entre − et + ; le libellé reste pour TalkBack.
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        BigButton("−", enabled = value > 0) { onDelta(-1) }
        StatValue(
            heart, color, "$value/$max", "$label : $value sur $max", color, IndicatorFontSize, IndicatorIconSize,
            Modifier.weight(1f)
        )
        BigButton("+", enabled = value < max) { onDelta(+1) }
    }
}
