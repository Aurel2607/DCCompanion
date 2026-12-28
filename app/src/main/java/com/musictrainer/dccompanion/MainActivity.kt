package com.musictrainer.dccompanion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.musictrainer.dccompanion.persistence.ICharacterStore
import com.musictrainer.dccompanion.persistence.JsonCharacterStore
import java.io.File
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Parchment palette
private val Parchment = Color(0xFFF6EBCB)
private val Card = Color(0xFFFBF4DF)
private val Ink = Color(0xFF3E2A18)
private val Brown = Color(0xFF8B5E34)
private val Good = Color(0xFF4E8A3E)
private val Bad = Color(0xFFB5453A)
private val Gold = Color(0xFFD9A441)
private val Idle = Color(0xFFEBDDB5)

class MainActivity : ComponentActivity() {
    private val resolutionVm: ResolutionViewModel by viewModels()
    private val charactersVm: CharactersViewModel by viewModels {
        CharactersViewModelFactory(JsonCharacterStore(File(filesDir, "characters.json")))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme { Root(resolutionVm, charactersVm) }
        }
    }
}

/** Simple manual assembly of [CharactersViewModel] with its store (no DI framework). */
private class CharactersViewModelFactory(private val store: ICharacterStore) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = CharactersViewModel(store) as T
}

private val qualities = listOf("Costaud", "Malin", "Mignon")
private val difficulties = listOf("Facile", "Moyenne", "Difficile", "Légendaire")
private val circumstances = listOf("Désavantage", "Normal", "Avantage")

@Composable
fun ResolutionScreen(vm: ResolutionViewModel) {
    val qualityType = vm.qualityType
    val qualityValue = vm.qualityValue
    val difficulty = vm.difficulty // difficulty = index + 1
    val circ = vm.circumstances // dice count = index + 2
    val friendship = vm.friendship
    val dice = vm.dice

    val diceCount = vm.diceCount
    val values = vm.activeDice
    val res = vm.resolution
    val allFilled = res.complete
    val natural = res.natural
    val total = res.total
    val needed = res.needed
    val success = res.success
    val triple = res.triple

    val settings = @Composable {
        Panel("Paramètres") {
            Label("Qualité")
            ChoiceRow(qualities, qualityType) { vm.onQualityTypeSelected(it) }
            Label("Valeur de ${qualities[qualityType]}")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..6).forEach { v ->
                    Choice(v.toString(), qualityValue == v, Modifier.weight(1f)) { vm.onQualityValueSelected(v) }
                }
            }
            Label("Difficulté")
            ChoiceRow(difficulties.mapIndexed { i, s -> "$s (${i + 1})" }, difficulty - 1) { vm.onDifficultySelected(it + 1) }
            Label("Circonstances")
            ChoiceRow(circumstances.mapIndexed { i, s -> "$s (${i + 2} dés)" }, circ) { vm.onCircumstancesSelected(it) }
        }
    }

    val diceInput = @Composable {
        Panel("Dés (${qualities[qualityType]} $qualityValue)") {
            for (i in 0 until diceCount) {
                DieRow(i + 1, dice[i], qualityValue) { picked -> vm.onDieSelected(i, picked) }
            }
        }
    }

    val result = @Composable {
        Panel("Résultat") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Succès amitié : ", color = Ink, fontSize = 18.sp)
                BigButton("−") { vm.onFriendshipChanged(-1) }
                Text(
                    "$friendship", color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                BigButton("+") { vm.onFriendshipChanged(+1) }
            }
            if (!allFilled) {
                Text(
                    "Saisissez tous les dés (${values.count { it != null }}/$diceCount)",
                    color = Brown, fontSize = 18.sp, modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                Text("Succès naturels : $natural", color = Ink, fontSize = 18.sp)
                Text("Succès d'amitié : +$friendship", color = Ink, fontSize = 18.sp)
                Text(
                    "Total : $total / $needed nécessaires" + if (natural + friendship > 4) " (plafonné à 4)" else "",
                    color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold
                )
                Box(
                    Modifier.fillMaxWidth().background(if (success) Good else Bad, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        if (success) "RÉUSSITE" else "ÉCHEC", color = Color.White, fontSize = 32.sp,
                        fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                    )
                }
                if (triple) {
                    Box(
                        Modifier.fillMaxWidth().background(Gold, RoundedCornerShape(12.dp)).padding(10.dp)
                    ) {
                        Text(
                            "★ TRIPLE : événement positif ! ★", color = Ink, fontSize = 20.sp,
                            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            BigButton("Nouveau test", Modifier.fillMaxWidth()) { vm.onNewTest() }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Parchment)) {
        if (maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) { settings(); result() }
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) { diceInput(); RulesPanel() }
            }
        } else {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) { settings(); diceInput(); result(); RulesPanel() }
        }
    }
}

@Composable
fun Root(resolutionVm: ResolutionViewModel, charactersVm: CharactersViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().background(Parchment).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Choice("Tirage", tab == 0, Modifier.weight(1f)) { tab = 0 }
            Choice("Suivi personnages", tab == 1, Modifier.weight(1f)) { tab = 1 }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (tab == 0) ResolutionScreen(resolutionVm) else CharactersScreen(charactersVm)
        }
    }
}

@Composable
fun CharactersScreen(vm: CharactersViewModel) {
    val characters = vm.characters
    var editing by remember { mutableStateOf<Character?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Character?>(null) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
            val status = vm.loadStatus
            if (status != LoadStatus.Ready) {
                LoadProblem(status) { vm.onRetryLoad() }
                return@Column
            }
            if (vm.saveFailed) {
                Banner("Sauvegarde impossible : les données restent en mémoire.", "Réessayer") { vm.onRetrySave() }
            }
            BigButton("+ Ajouter un personnage", Modifier.fillMaxWidth()) { creating = true }
            if (characters.isEmpty()) {
                Text(
                    "Aucun personnage. Ajoutez-en un pour commencer.",
                    color = Brown, fontSize = 18.sp, modifier = Modifier.padding(16.dp)
                )
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(if (landscape) 2 else 1),
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(characters.toList(), key = { it.id }) { c ->
                    CharacterCard(
                        c,
                        onHeart = { vm.onHeartChanged(c.id, it) },
                        onFriendship = { vm.onFriendshipChanged(c.id, it) },
                        onEdit = { editing = c },
                        onDelete = { deleting = c }
                    )
                }
            }
        }
    }

    if (creating) {
        CharacterDialog(null, onDismiss = { creating = false }) { name, s, m, c ->
            vm.onCharacterAdded(name, s, m, c)
            creating = false
        }
    }
    editing?.let { target ->
        CharacterDialog(target, onDismiss = { editing = null }) { name, s, m, c ->
            vm.onCharacterEdited(target.id, name, s, m, c)
            editing = null
        }
    }
    deleting?.let { target ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Supprimer ?") },
            text = { Text("Supprimer le personnage « ${target.name} » ?") },
            confirmButton = {
                TextButton(onClick = { vm.onCharacterDeleted(target.id); deleting = null }) {
                    Text("Supprimer", color = Bad)
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Annuler") } }
        )
    }
}

@Composable
private fun LoadProblem(status: LoadStatus, onRetry: () -> Unit) {
    when (status) {
        LoadStatus.Loading -> Text(
            "Chargement des personnages…", color = Brown, fontSize = 18.sp, modifier = Modifier.padding(16.dp)
        )
        is LoadStatus.Failed -> Banner(
            "Impossible de lire les personnages enregistrés. Le fichier est préservé et rien n'est modifié.",
            "Réessayer", onRetry
        )
        LoadStatus.Ready -> Unit
    }
}

@Composable
private fun Banner(message: String, action: String, onAction: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).background(Bad, RoundedCornerShape(10.dp)).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(message, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
        TextButton(onClick = onAction) { Text(action, color = Color.White, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun CharacterCard(c: Character, onHeart: (Int) -> Unit, onFriendship: (Int) -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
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

@Composable
private fun CharacterDialog(
    initial: Character?, onDismiss: () -> Unit, onConfirm: (String, Int, Int, Int) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var strong by remember { mutableIntStateOf(initial?.strong ?: 3) }
    var smart by remember { mutableIntStateOf(initial?.smart ?: 3) }
    var cute by remember { mutableIntStateOf(initial?.cute ?: 3) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Card,
        title = { Text(if (initial == null) "Nouveau personnage" else "Modifier le personnage") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Nom") }, singleLine = true)
                Label("Costaud"); ValueRow(strong) { strong = it }
                Label("Malin"); ValueRow(smart) { smart = it }
                Label("Mignon"); ValueRow(cute) { cute = it }
                Text(
                    "Cœur max ${strong + smart} · Amitié max $cute", color = Brown, fontSize = 14.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name.trim(), strong, smart, cute) }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
private fun ValueRow(selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        (1..6).forEach { v -> Choice(v.toString(), selected == v, Modifier.weight(1f)) { onSelect(v) } }
    }
}

@Composable
private fun Panel(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(Card, RoundedCornerShape(14.dp))
            .border(2.dp, Brown, RoundedCornerShape(14.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(title, color = Brown, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        content()
    }
}

private val rulesActions = listOf(
    "Un dé ≤ Qualité = 1 succès.",
    "Triple : événement positif, même en cas d'échec.",
    "Avantages et désavantages ne se cumulent pas et s'annulent.",
    "Action de groupe : majorité de réussites.",
    "Talent pertinent : avantage.",
    "Objet utile : relancer un dé.",
)
private val rulesHeart = listOf(
    "Maximum : Costaud + Malin.",
    "Repos au repas de midi : +1.",
    "Nuit de sommeil : +1.",
    "Soin : +1 avec un test de Malin réussi, une tentative par demi-journée.",
    "À zéro : hors-jeu temporairement, jamais de mort.",
)
private val rulesFriendship = listOf(
    "Maximum : Mignon.",
    "Dépenser 1 point : +1 succès pour soi ou un compagnon (total plafonné à 4).",
    "Dépenser 1 point : rendre 1 Point de cœur à un compagnon.",
    "Récupération : nuit paisible en bonne compagnie, soirée agréable entre amis ou spectacle partagé.",
)

@Composable
private fun RuleSection(title: String, items: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        items.forEach { Text("• $it", color = Ink, fontSize = 14.sp) }
    }
}

@Composable
private fun RulesPanel() {
    Panel("Règles essentielles") {
        BoxWithConstraints {
            if (maxWidth >= 520.dp) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(Modifier.weight(1f)) { RuleSection("Actions", rulesActions) }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        RuleSection("Points de cœur", rulesHeart)
                        RuleSection("Points d'amitié", rulesFriendship)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RuleSection("Actions", rulesActions)
                    RuleSection("Points de cœur", rulesHeart)
                    RuleSection("Points d'amitié", rulesFriendship)
                }
            }
        }
    }
}

@Composable
private fun Label(text: String) = Text(text, color = Ink, fontSize = 15.sp)

@Composable
private fun ChoiceRow(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEachIndexed { i, s -> Choice(s, i == selected, Modifier.weight(1f)) { onSelect(i) } }
    }
}

@Composable
private fun Choice(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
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
private fun BigButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 52.dp)
            .background(if (enabled) Brown else Idle, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun DieRow(index: Int, value: Int?, quality: Int, onPick: (Int) -> Unit) {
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
