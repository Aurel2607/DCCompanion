package com.musictrainer.dccompanion.ui.characters

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musictrainer.dccompanion.talents.CharacterTalents
import com.musictrainer.dccompanion.talents.TalentCatalog
import com.musictrainer.dccompanion.talents.selectableTalents
import com.musictrainer.dccompanion.ui.components.Choice
import com.musictrainer.dccompanion.ui.components.Label
import com.musictrainer.dccompanion.ui.components.StatValue
import com.musictrainer.dccompanion.ui.theme.Bad
import com.musictrainer.dccompanion.ui.theme.Brown
import com.musictrainer.dccompanion.ui.theme.Card
import com.musictrainer.dccompanion.ui.theme.Gold
import com.musictrainer.dccompanion.ui.theme.Ink
import com.musictrainer.dccompanion.ui.talents.TalentPickerList

/** Name and capacity chosen for the backpack of a new Chaton (the capacity is a validated, strictly positive integer). */
internal data class BackpackSettings(val name: String, val capacity: Int)

/**
 * What the creation form needs to choose the two initial talents. [catalog] is null while the reference is unavailable
 * ([unavailableMessage] says why): the Chaton can then only be created explicitly without talents. [refusal] is the
 * reason the manager gave for the last attempt, if any.
 */
internal class CreationTalents(val catalog: TalentCatalog?, val unavailableMessage: String?, val refusal: String?)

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
    /** Null hides the talents section (only shown at creation). */
    talents: CreationTalents? = null,
    /** Called when the choice of talents changes, so that a former refusal is not shown any longer. */
    onTalentsEdited: () -> Unit = {},
    /** [talents] is the pair chosen, or null: no talents section, or an explicit creation without talents. */
    onConfirm: (
        name: String, strong: Int, smart: Int, cute: Int, playerName: String, backpack: BackpackSettings?,
        talents: Pair<String, String>?,
    ) -> Unit,
) {
    // Saveable: the whole form (and the talents chosen) is kept by a rotation.
    var name by rememberSaveable { mutableStateOf(initialName) }
    var strong by rememberSaveable { mutableIntStateOf(initialStrong) }
    var smart by rememberSaveable { mutableIntStateOf(initialSmart) }
    var cute by rememberSaveable { mutableIntStateOf(initialCute) }
    var playerName by rememberSaveable { mutableStateOf(initialPlayerName.orEmpty()) }
    var backpackName by rememberSaveable { mutableStateOf(initialBackpack?.name.orEmpty()) }
    var capacityText by rememberSaveable { mutableStateOf(initialBackpack?.capacity?.toString().orEmpty()) }
    var first by rememberSaveable { mutableStateOf<String?>(null) }
    var second by rememberSaveable { mutableStateOf<String?>(null) }
    var pickingSlot by rememberSaveable { mutableIntStateOf(-1) }
    val catalog = talents?.catalog
    val capacityOk = initialBackpack == null || isValidCapacityText(capacityText)
    // With the reference available both talents are required; without it the creation without talents is explicit.
    val pair = if (catalog != null && first != null && second != null) first!! to second!! else null
    fun confirm(withTalents: Pair<String, String>?) {
        val backpack = initialBackpack?.let { BackpackSettings(backpackName.trim(), capacityText.toInt()) }
        onConfirm(name.trim(), strong, smart, cute, playerName.trim(), backpack, withTalents)
    }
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
                if (talents != null) {
                    Label("Talents initiaux")
                    if (catalog != null) {
                        Text(
                            "Choisissez les deux talents du Chaton. Une fois attribués, ils ne pourront plus être modifiés ni supprimés.",
                            color = Ink, fontSize = 15.sp
                        )
                        listOf("premier" to first, "second" to second).forEachIndexed { slot, (rank, chosen) ->
                            OutlinedButton(onClick = { pickingSlot = slot }, modifier = Modifier.fillMaxWidth()) {
                                Text(chosen?.let { catalog[it]?.name ?: it } ?: "Choisir le $rank talent")
                            }
                        }
                        talents.refusal?.let { refusal ->
                            Text(refusal, color = Bad)
                            TextButton(enabled = capacityOk, onClick = { confirm(null) }) { Text("Créer sans talents") }
                        }
                    } else {
                        Text(talents.unavailableMessage.orEmpty(), color = Bad, fontSize = 16.sp)
                        Text(
                            "Le Chaton sera créé sans talents initiaux : ils resteront à renseigner depuis son bouton Talents.",
                            color = Ink, fontSize = 15.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = capacityOk && (catalog == null || pair != null), onClick = { confirm(pair) }) {
                Text(if (talents != null && catalog == null) "Créer sans talents" else "OK")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )

    if (catalog != null && pickingSlot in 0..1) {
        val other = if (pickingSlot == 0) second else first
        AlertDialog(
            onDismissRequest = { pickingSlot = -1 },
            containerColor = Card,
            title = { Text(if (pickingSlot == 0) "Premier talent initial" else "Second talent initial") },
            text = {
                TalentPickerList(selectableTalents(catalog, CharacterTalents.EMPTY, listOfNotNull(other)), { talent ->
                    if (pickingSlot == 0) first = talent.id else second = talent.id
                    pickingSlot = -1
                    onTalentsEdited()
                })
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { pickingSlot = -1 }) { Text("Annuler") } }
        )
    }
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
