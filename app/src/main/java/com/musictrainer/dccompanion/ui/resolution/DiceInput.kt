package com.musictrainer.dccompanion.ui.resolution

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musictrainer.dccompanion.ui.theme.Bad
import com.musictrainer.dccompanion.ui.theme.Brown
import com.musictrainer.dccompanion.ui.theme.Good
import com.musictrainer.dccompanion.ui.theme.Idle
import com.musictrainer.dccompanion.ui.theme.Ink

@Composable
internal fun DieRow(index: Int, value: Int?, quality: Int, onPick: (Int) -> Unit) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Text("Dé $index", color = Ink, fontSize = 15.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..6).forEach { face ->
                val bg = when {
                    value != face -> Idle
                    face <= quality -> Good
                    else -> Bad
                }
                Box(
                    Modifier.weight(1f).heightIn(min = 64.dp)
                        .background(bg, RoundedCornerShape(10.dp))
                        .border(
                            BorderStroke(if (value == face) 3.dp else 1.dp, if (value == face) Ink else Brown),
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onPick(face) },
                    contentAlignment = Alignment.Center
                ) { Pips(face, if (value == face) Color.White else Ink) }
            }
        }
    }
}

// Simple pip drawing for a die face
@Composable
private fun Pips(face: Int, color: Color) {
    Canvas(Modifier.size(40.dp)) {
        val w = size.width
        val l = w * 0.22f
        val c = w * 0.5f
        val r = w * 0.78f
        val spots = when (face) {
            1 -> listOf(c to c)
            2 -> listOf(l to l, r to r)
            3 -> listOf(l to l, c to c, r to r)
            4 -> listOf(l to l, r to l, l to r, r to r)
            5 -> listOf(l to l, r to l, c to c, l to r, r to r)
            else -> listOf(l to l, r to l, l to c, r to c, l to r, r to r)
        }
        spots.forEach { (x, y) -> drawCircle(color, radius = w * 0.09f, center = Offset(x, y)) }
    }
}
