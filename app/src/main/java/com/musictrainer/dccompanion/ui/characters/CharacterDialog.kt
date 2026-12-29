package com.musictrainer.dccompanion.ui.characters

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musictrainer.dccompanion.ui.components.Choice
import com.musictrainer.dccompanion.ui.components.Label
import com.musictrainer.dccompanion.ui.components.StatValue
import com.musictrainer.dccompanion.ui.theme.Bad
import com.musictrainer.dccompanion.ui.theme.Brown
import com.musictrainer.dccompanion.ui.theme.Card
import com.musictrainer.dccompanion.ui.theme.Gold

/** Name and capacity chosen for the backpack of a new Chaton (the capacity is a validated, strictly positive integer). */
internal data class BackpackSettings(val name: String, val capacity: Int)

@Composable
internal fun CharacterDialog(
    title: String,
    onDismiss: () -> Unit,
    initialName: String = "",
    initialStrong: Int = 3,
    initialSmart: Int = 3,
    initialCute: Int = 3,
    /** Null hides the "Joueuse" field (library sheets have no player); otherwise it is shown with this initial value. */
    initialPlayerName: String? = null,
    /** Null hides the backpack fields (only shown at creation, pre-filled with this value). */
    initialBackpack: BackpackSettings? = null,
    onConfirm: (name: String, strong: Int, smart: Int, cute: Int, playerName: String, backpack: BackpackSettings?) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var strong by remember { mutableIntStateOf(initialStrong) }
    var smart by remember { mutableIntStateOf(initialSmart) }
    var cute by remember { mutableIntStateOf(initialCute) }
    var playerName by remember { mutableStateOf(initialPlayerName.orEmpty()) }
    var backpackName by remember { mutableStateOf(initialBackpack?.name.orEmpty()) }
    var capacityText by remember { mutableStateOf(initialBackpack?.capacity?.toString().orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Card,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Nom") }, singleLine = true)
                if (initialPlayerName != null) PlayerNameField(playerName) { playerName = it }
                Label("Costaud"); ValueRow(strong) { strong = it }
                Label("Malin"); ValueRow(smart) { smart = it }
                Label("Mignon"); ValueRow(cute) { cute = it }
                // Mêmes icônes et couleurs que les maximums de la bibliothèque.
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatValue(
                        true, Bad, "${strong + smart}", "Cœur max ${strong + smart}", Brown, 14.sp, 18.dp
                    )
                    StatValue(false, Gold, "$cute", "Amitié max $cute", Brown, 14.sp, 18.dp)
                }
                if (initialBackpack != null) {
                    OutlinedTextField(backpackName, { backpackName = it }, label = { Text("Nom du contenant") }, singleLine = true)
                    CapacityField(capacityText, { capacityText = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = initialBackpack == null || isValidCapacityText(capacityText),
                onClick = {
                    val backpack = initialBackpack?.let { BackpackSettings(backpackName.trim(), capacityText.toInt()) }
                    onConfirm(name.trim(), strong, smart, cute, playerName.trim(), backpack)
                }
            ) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
internal fun PlayerNameField(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, label = { Text("Joueuse") }, singleLine = true)
}

@Composable
private fun ValueRow(selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        (1..6).forEach { v -> Choice(v.toString(), selected == v, Modifier.weight(1f)) { onSelect(v) } }
    }
}
