package de.blaintino.pipes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.blaintino.pipes.logik.Spiel
import de.blaintino.pipes.logik.zeitText

/** Karte über dem Spielfeld, wenn das Rätsel selbst gelöst wurde. */
@Composable
fun Gewinnanzeige(spiel: Spiel, neu: () -> Unit, ansehen: () -> Unit) {
    Column(
        Modifier
            .testTag("gewinn")
            .padding(16.dp)
            .widthIn(max = 280.dp)
            .fillMaxWidth()
            .background(Farben.kachel, RoundedCornerShape(24.dp))
            .border(2.dp, Farben.rohrVerbunden, RoundedCornerShape(24.dp))
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Gelöst!", color = Farben.rohrVerbunden, fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Text("Zeit: ${zeitText(spiel.zeit)}", color = Farben.schrift, fontSize = 20.sp)
        Text("Züge: ${spiel.zuege}", color = Farben.schriftLeise, fontSize = 16.sp)
        if (spiel.tipps > 0) Text("Tipps: ${spiel.tipps}", color = Farben.schriftLeise, fontSize = 16.sp)
        Button(onClick = neu, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Text("Neues Rätsel", fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = ansehen, modifier = Modifier.fillMaxWidth()) {
            Text("Ansehen", color = Farben.schriftLeise, fontSize = 15.sp)
        }
    }
}
