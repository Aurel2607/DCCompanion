package com.musictrainer.dccompanion.ui.talents

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musictrainer.dccompanion.talents.TalentDefinition
import com.musictrainer.dccompanion.ui.theme.Brown

/**
 * The talents to choose from, in the order they are given (the order of the reference file), each described by
 * [TalentDescription]. Shared by the talents window of a Chaton and by the creation form. Touching a talent picks it.
 */
@Composable
internal fun TalentPickerList(options: List<TalentDefinition>, onPick: (TalentDefinition) -> Unit, modifier: Modifier = Modifier) {
    if (options.isEmpty()) {
        Text("Aucun talent disponible.", color = Brown, fontSize = 17.sp, modifier = modifier)
        return
    }
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(options, key = { it.id }) { talent ->
            Box(
                Modifier.fillMaxWidth().border(1.dp, Brown, RoundedCornerShape(10.dp))
                    .clickable(onClickLabel = "Choisir ${talent.name}", role = Role.Button) { onPick(talent) }
                    .padding(10.dp)
            ) { TalentDescription(talent) }
        }
    }
}
