package com.musictrainer.dccompanion.ui.characters

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musictrainer.dccompanion.Character
import com.musictrainer.dccompanion.ui.components.BigButton
import com.musictrainer.dccompanion.ui.components.Label
import com.musictrainer.dccompanion.ui.theme.Bad
import com.musictrainer.dccompanion.ui.theme.Brown
import com.musictrainer.dccompanion.ui.theme.Card
import com.musictrainer.dccompanion.ui.theme.Gold
import com.musictrainer.dccompanion.ui.theme.Ink

@Composable
internal fun CharacterCard(c: Character, onHeart: (Int) -> Unit, onFriendship: (Int) -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(Card, RoundedCornerShape(14.dp))
            .border(2.dp, Brown, RoundedCornerShape(14.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(c.name, color = Brown, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = onEdit) { Text("Modifier", color = Brown) }
            TextButton(onClick = onDelete) { Text("Supprimer", color = Bad) }
        }
        Text("Joueuse : ${c.playerName}", color = Ink, fontSize = 15.sp)
        Text(
            "Costaud ${c.strong}  ·  Malin ${c.smart}  ·  Mignon ${c.cute}",
            color = Ink, fontSize = 15.sp
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Counter("Points de cœur", c.heart, c.heartMax, Bad, Modifier.weight(1f)) { onHeart(it) }
            Counter("Points d'amitié", c.friendship, c.friendshipMax, Gold, Modifier.weight(1f)) {
                onFriendship(it)
            }
        }
        if (c.heart == 0) {
            Box(Modifier.fillMaxWidth().background(Bad, RoundedCornerShape(10.dp)).padding(8.dp)) {
                Text(
                    "Temporairement hors-jeu", color = Color.White, fontSize = 18.sp,
                    fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun Counter(label: String, value: Int, max: Int, color: Color, modifier: Modifier, onDelta: (Int) -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Label(label)
        Row(verticalAlignment = Alignment.CenterVertically) {
            BigButton("−", enabled = value > 0) { onDelta(-1) }
            Text(
                "$value/$max", color = color, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center, modifier = Modifier.weight(1f)
            )
            BigButton("+", enabled = value < max) { onDelta(+1) }
        }
    }
}
