package com.musictrainer.dccompanion.ui.talents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musictrainer.dccompanion.talents.TalentDefinition
import com.musictrainer.dccompanion.ui.theme.Brown
import com.musictrainer.dccompanion.ui.theme.Ink

/**
 * The name of a talent (bold) and its description: the one way a talent is described, shared by the Talents tab and, to
 * come, by the group information window. No frame or background: the caller decides where it sits. An identifier that
 * is not in the catalog is the caller's concern (it has no [TalentDefinition] to show).
 */
@Composable
internal fun TalentDescription(talent: TalentDefinition, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            talent.name, color = Brown, fontSize = 20.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() }
        )
        Text(talent.description, color = Ink, fontSize = 17.sp)
    }
}
