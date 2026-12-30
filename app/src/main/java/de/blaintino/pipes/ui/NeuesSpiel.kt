package de.blaintino.pipes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val SCHNELLWAHL = listOf(5, 9, 15, 25)

/** Was für das nächste Rätsel ausgewählt ist. */
data class Wahl(
    val zweiFarben: Boolean,
    val rundum: Boolean,
    val wechsler: Boolean,
    val mischer: Boolean,
    val breite: Int,
    val hoehe: Int,
)

/**
 * Blatt von unten mit allem rund um ein neues Spiel. [weiterspielen] ist null, wenn im gewählten
 * Modus nichts anderes läuft; [loesungZeigen] ist null, wenn es nichts zu zeigen gibt.
 */
@Composable
fun NeuesSpiel(
    wahl: Wahl,
    waehlen: (Wahl) -> Unit,
    eigeneGroesse: () -> Unit,
    starten: () -> Unit,
    weiterspielen: (() -> Unit)?,
    loesungZeigen: (() -> Unit)?,
    anleitung: () -> Unit,
    schliessen: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xBF05080C))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = schliessen)
            .statusBarsPadding(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .background(Farben.kachel, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                // Tippen auf das Blatt schließt es nicht.
                .pointerInput(Unit) {}
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Neues Spiel", color = Farben.schrift, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                TextButton(onClick = anleitung, modifier = Modifier.align(Alignment.CenterEnd)) {
                    Text("Anleitung", color = Farben.rohrVerbunden, fontSize = 15.sp)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip("Klassisch", !wahl.zweiFarben, Modifier.weight(1f)) { waehlen(wahl.copy(zweiFarben = false)) }
                Chip("Zwei Farben", wahl.zweiFarben, Modifier.weight(1f)) { waehlen(wahl.copy(zweiFarben = true)) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (k in SCHNELLWAHL) {
                    Chip("$k×$k", wahl.breite == k && wahl.hoehe == k, Modifier.weight(1f)) {
                        waehlen(wahl.copy(breite = k, hoehe = k))
                    }
                }
                val schnell = wahl.breite == wahl.hoehe && wahl.breite in SCHNELLWAHL
                val name = if (schnell) "Eigene" else "${wahl.breite}×${wahl.hoehe}"
                Chip(name, !schnell, Modifier.weight(1f), eigeneGroesse)
            }
            // Kein dritter Modus, sondern Zusätze: deshalb abgesetzt und als Schalter.
            Zusatz("Rundum", "Feld ohne Rand, für beide Modi", wahl.rundum) { waehlen(wahl.copy(rundum = it)) }
            if (wahl.zweiFarben) {
                Zusatz("Farbwechsler", "Tauscht Türkis und Violett, nur bei Zwei Farben", wahl.wechsler) {
                    waehlen(wahl.copy(wechsler = it))
                }
                Zusatz("Mischer", "Aus Türkis und Violett wird Gold, ab 5×5", wahl.mischer) {
                    waehlen(wahl.copy(mischer = it))
                }
            }
            Button(onClick = starten, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text("Starten", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            if (weiterspielen != null) {
                OutlinedButton(onClick = weiterspielen, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text("Weiterspielen", color = Farben.schrift, fontSize = 15.sp)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = { loesungZeigen?.invoke() }, enabled = loesungZeigen != null) {
                    Text("Lösung zeigen", color = Farben.schriftLeise, fontSize = 15.sp)
                }
                TextButton(onClick = schliessen) {
                    Text("Abbrechen", color = Farben.schriftLeise, fontSize = 15.sp)
                }
            }
        }
    }
}

@Composable
private fun Zusatz(name: String, erklaerung: String, an: Boolean, setzen: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .border(1.dp, Farben.rand, RoundedCornerShape(16.dp))
            .toggleable(an, role = Role.Switch, onValueChange = setzen)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(name, color = Farben.schrift, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(erklaerung, color = Farben.schriftLeise, fontSize = 13.sp)
        }
        Switch(checked = an, onCheckedChange = null)
    }
}
