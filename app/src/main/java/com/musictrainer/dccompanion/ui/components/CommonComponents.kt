package com.musictrainer.dccompanion.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musictrainer.dccompanion.ui.theme.Brown
import com.musictrainer.dccompanion.ui.theme.Card
import com.musictrainer.dccompanion.ui.theme.Idle
import com.musictrainer.dccompanion.ui.theme.Ink

@Composable
internal fun Panel(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(Card, RoundedCornerShape(14.dp))
            .border(2.dp, Brown, RoundedCornerShape(14.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(title, color = Brown, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        content()
    }
}

@Composable
internal fun Label(text: String) = Text(text, color = Ink, fontSize = 15.sp)

@Composable
internal fun Choice(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 52.dp)
            .background(if (selected) Brown else Idle, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick).padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text, color = if (selected) Color.White else Ink, fontSize = 15.sp,
            fontWeight = FontWeight.Medium, textAlign = TextAlign.Center
        )
    }
}

@Composable
internal fun BigButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 52.dp)
            .background(if (enabled) Brown else Idle, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
}
