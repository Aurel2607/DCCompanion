package com.musictrainer.dccompanion.ui.components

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
import com.musictrainer.dccompanion.LoadStatus
import com.musictrainer.dccompanion.ui.theme.Bad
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

/** Shown instead of a screen's content while its data is loading or could not be read. */
@Composable
internal fun LoadProblem(status: LoadStatus, loadingText: String, failedText: String, onRetry: () -> Unit) {
    when (status) {
        LoadStatus.Loading -> Text(loadingText, color = Brown, fontSize = 18.sp, modifier = Modifier.padding(16.dp))
        is LoadStatus.Failed -> Banner(failedText, "Réessayer", onRetry)
        LoadStatus.Ready -> Unit
    }
}

@Composable
internal fun Banner(message: String, action: String, onAction: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).background(Bad, RoundedCornerShape(10.dp)).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(message, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
        TextButton(onClick = onAction) { Text(action, color = Color.White, fontWeight = FontWeight.Bold) }
    }
}
