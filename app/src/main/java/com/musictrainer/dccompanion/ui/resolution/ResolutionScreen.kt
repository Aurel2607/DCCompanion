package com.musictrainer.dccompanion.ui.resolution

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musictrainer.dccompanion.ResolutionViewModel
import com.musictrainer.dccompanion.ui.components.BigButton
import com.musictrainer.dccompanion.ui.components.Choice
import com.musictrainer.dccompanion.ui.components.Label
import com.musictrainer.dccompanion.ui.components.Panel
import com.musictrainer.dccompanion.ui.theme.Bad
import com.musictrainer.dccompanion.ui.theme.Brown
import com.musictrainer.dccompanion.ui.theme.Gold
import com.musictrainer.dccompanion.ui.theme.Good
import com.musictrainer.dccompanion.ui.theme.Ink
import com.musictrainer.dccompanion.ui.theme.Parchment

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
private fun ChoiceRow(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEachIndexed { i, s -> Choice(s, i == selected, Modifier.weight(1f)) { onSelect(i) } }
    }
}
