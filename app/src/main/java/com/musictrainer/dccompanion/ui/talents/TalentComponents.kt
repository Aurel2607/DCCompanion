package com.musictrainer.dccompanion.ui.talents

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musictrainer.dccompanion.R
import com.musictrainer.dccompanion.talents.TalentCatalog
import com.musictrainer.dccompanion.talents.TalentLine
import com.musictrainer.dccompanion.talents.label
import com.musictrainer.dccompanion.talents.resolveTalentLines
import com.musictrainer.dccompanion.ui.theme.Bad
import com.musictrainer.dccompanion.ui.theme.Brown
import com.musictrainer.dccompanion.ui.theme.Card
import com.musictrainer.dccompanion.ui.theme.Ink

// Pieces shared by the window of one Chaton's talents and the group window: one way to show a held talent, to ask for
// its description and to display it.

/**
 * A held talent: its name, or its bare identifier when it has no definition. [compact] is the group view (one plain
 * line); otherwise the name is a bold title and an identifier is introduced by "Identifiant". [showReason] adds why
 * a definition is missing (the group view says it once for all when the whole reference is unavailable).
 */
@Composable
internal fun TalentLabel(line: TalentLine, modifier: Modifier = Modifier, compact: Boolean = false, showReason: Boolean = true) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        when (line) {
            is TalentLine.Defined ->
                if (compact) Text(line.definition.name, color = Ink, fontSize = 17.sp)
                else Text(line.definition.name, color = Brown, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            is TalentLine.Unresolved -> {
                Text(
                    if (compact) line.id else "Identifiant : ${line.id}",
                    color = Ink, fontSize = 17.sp, fontFamily = FontFamily.Monospace
                )
                if (showReason) Text(line.reason.message, color = Bad, fontSize = 14.sp)
            }
        }
    }
}

/** The "i" icon that asks for the description of a talent; 48 dp touch area, like the other icons of the lists. */
@Composable
internal fun TalentInfoButton(line: TalentLine, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(InfoTouchSize)) {
        Image(
            painterResource(R.drawable.ic_action_info), "Description du talent ${line.label}",
            colorFilter = ColorFilter.tint(Brown), modifier = Modifier.size(26.dp)
        )
    }
}

internal val InfoTouchSize = 48.dp

/**
 * The description of the talent [id], resolved from [catalog] at each composition (the current state of the reference;
 * nothing of the definition is kept): its [TalentDescription], or the bare identifier and why it has no definition.
 */
@Composable
internal fun TalentInfoDialog(id: String, catalog: TalentCatalog?, onDismiss: () -> Unit) {
    val line = resolveTalentLines(listOf(id), catalog).single()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Card,
        text = {
            when (line) {
                is TalentLine.Defined -> TalentDescription(line.definition)
                is TalentLine.Unresolved -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Identifiant : ${line.id}", color = Brown, fontSize = 18.sp, fontFamily = FontFamily.Monospace)
                    Text(line.reason.message, color = Ink, fontSize = 17.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fermer") } }
    )
}
