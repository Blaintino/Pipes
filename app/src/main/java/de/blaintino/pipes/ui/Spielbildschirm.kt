package de.blaintino.pipes.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.blaintino.pipes.SpielViewModel
import de.blaintino.pipes.logik.Spiel

private val SCHNELLWAHL = listOf(5, 9, 15, 25)

@Composable
fun Spielbildschirm(modell: SpielViewModel) {
    val spiel = modell.spiel
    var eigeneOffen by rememberSaveable { mutableStateOf(false) }
    var nachfrage by remember { mutableStateOf<(() -> Unit)?>(null) }
    var gehalten by remember { mutableStateOf(false) }
    val feld = remember { FeldZustand() }
    val dichte = LocalDensity.current.density

    // Solange etwas über dem Spielfeld liegt, spielt niemand.
    val verdeckt = eigeneOffen || nachfrage != null
    LaunchedEffect(verdeckt) { modell.spielfeldVerdeckt(verdeckt) }

    // Vor dem Verwerfen eines begonnenen Rätsels nachfragen.
    fun verwerfen(aktion: () -> Unit) {
        if (spiel?.angefangen == true) nachfrage = aktion else aktion()
    }

    fun zoomen(faktor: Float) {
        val s = spiel ?: return
        val r = feld.rechner(s, dichte) ?: return
        val jetzt = modell.ansicht?.let(r::begrenzt) ?: r.start()
        modell.ansicht = r.gezoomt(jetzt, faktor, feld.groesse.width / 2f, feld.groesse.height / 2f)
    }

    val brett: @Composable (Modifier) -> Unit = { modifier ->
        Box(
            modifier
                .border(1.dp, Farben.quellkachel, RoundedCornerShape(8.dp))
                .padding(1.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (spiel != null) {
                Spielfeld(
                    spiel = spiel,
                    zustand = feld,
                    ansicht = modell.ansicht,
                    ansichtSetzen = { modell.ansicht = it },
                    wirdGehalten = { gehalten },
                    antippen = modell::antippen,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (spiel != null && spiel.geloest && !spiel.aufgedeckt &&
                !modell.gewinnAusgeblendet && !modell.erzeugtGerade
            ) {
                Gewinnanzeige(
                    spiel = spiel,
                    neu = { modell.neu(spiel.breite, spiel.hoehe) },
                    ansehen = { modell.gewinnAusgeblendet = true },
                )
            }
            if (modell.erzeugtGerade) {
                Text(
                    "Rätsel wird erzeugt …",
                    Modifier
                        .background(Farben.quellkachel, RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    color = Farben.schrift,
                )
            }
        }
    }

    val kopf: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                "Pipes",
                Modifier.alignByBaseline(),
                color = Farben.schrift,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "Züge: ${spiel?.zuege ?: 0}",
                Modifier.alignByBaseline(),
                color = Farben.schriftLeise,
                fontSize = 15.sp,
            )
        }
    }

    val groessen: @Composable () -> Unit = {
        // Jeder Modus behält sein Rätsel, Umschalten verwirft nichts.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip("Klassisch", !modell.zweiFarben, Modifier.weight(1f)) { modell.modus(false) }
            Chip("Zwei Farben", modell.zweiFarben, Modifier.weight(1f)) { modell.modus(true) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val schnell = spiel != null && spiel.breite == spiel.hoehe && spiel.breite in SCHNELLWAHL
            for (k in SCHNELLWAHL) {
                Chip("$k×$k", spiel?.breite == k && spiel.hoehe == k, Modifier.weight(1f)) {
                    verwerfen { modell.neu(k, k) }
                }
            }
            val name = if (spiel == null || schnell) "Eigene" else "${spiel.breite}×${spiel.hoehe}"
            Chip(name, spiel != null && !schnell, Modifier.weight(1f)) { eigeneOffen = true }
        }
    }

    val bedienung: @Composable () -> Unit = {
        // Nach "Ansehen" holt ein Tipp auf "Gelöst!" die Anzeige zurück.
        Status(spiel) { modell.gewinnAusgeblendet = false }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FixierKnopf(gehalten, { gehalten = it }, Modifier.weight(1f))
            ZoomKnopf("−", "Verkleinern") { zoomen(1 / 1.3f) }
            ZoomKnopf("+", "Vergrößern") { zoomen(1.3f) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { spiel?.let { verwerfen { modell.neu(it.breite, it.hoehe) } } },
                modifier = Modifier.weight(1f).height(48.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) {
                Text("Neues Rätsel", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = { verwerfen(modell::loesungZeigen) },
                modifier = Modifier.weight(1f).height(48.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) {
                Text("Lösung zeigen", color = Farben.schrift, fontSize = 15.sp)
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Farben.hintergrund)) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
            if (maxWidth > maxHeight) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    brett(Modifier.weight(1f).fillMaxHeight())
                    Seitenspalte {
                        kopf()
                        groessen()
                        bedienung()
                    }
                }
            } else {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    kopf()
                    groessen()
                    brett(Modifier.weight(1f).fillMaxWidth())
                    bedienung()
                }
            }
        }

        if (eigeneOffen) {
            BackHandler { eigeneOffen = false }
            EigeneGroesse(
                startBreite = spiel?.breite ?: 15,
                startHoehe = spiel?.hoehe ?: 15,
                erstellen = { b, h ->
                    eigeneOffen = false
                    verwerfen { modell.neu(b, h) }
                },
                schliessen = { eigeneOffen = false },
            )
        }
    }

    nachfrage?.let { aktion ->
        AlertDialog(
            onDismissRequest = { nachfrage = null },
            title = { Text("Rätsel verwerfen?") },
            text = { Text("Der bisherige Fortschritt geht verloren.") },
            confirmButton = {
                TextButton(onClick = {
                    nachfrage = null
                    aktion()
                }) { Text("Verwerfen") }
            },
            dismissButton = {
                TextButton(onClick = { nachfrage = null }) { Text("Weiterspielen") }
            },
        )
    }
}

@Composable
private fun Seitenspalte(inhalt: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.width(320.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = inhalt,
    )
}

@Composable
private fun Status(spiel: Spiel?, antippen: () -> Unit) {
    val geloest = spiel?.geloest == true
    Text(
        when {
            spiel == null -> ""
            geloest -> "Gelöst!"
            spiel.farbkontakt -> "Die Farben berühren sich"
            // Bei zwei Farben kann alles versorgt sein und trotzdem ein Tank falsch.
            spiel.anzahlVerbunden == spiel.anzahl -> "Ein Farbtank hat die falsche Farbe"
            else -> "Verbunden: ${spiel.anzahlVerbunden} von ${spiel.anzahl}"
        },
        Modifier.fillMaxWidth().clickable(enabled = geloest, onClick = antippen),
        color = when {
            geloest -> Farben.rohrVerbunden
            spiel?.farbkontakt == true -> Farben.rohrKonflikt
            else -> Farben.schriftLeise
        },
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun Chip(name: String, gewaehlt: Boolean, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(44.dp).semantics { selected = gewaehlt },
        border = BorderStroke(1.dp, Farben.rand),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (gewaehlt) Farben.gewaehlt else Color.Transparent,
        ),
        contentPadding = PaddingValues(0.dp),
    ) {
        Text(name, color = if (gewaehlt) Color.White else Farben.schriftLeise, fontSize = 14.sp, maxLines = 1)
    }
}

/** Gilt, solange ein Finger darauf liegt; der zweite Finger tippt auf dem Spielfeld. */
@Composable
private fun FixierKnopf(gehalten: Boolean, setzen: (Boolean) -> Unit, modifier: Modifier) {
    val aktSetzen by rememberUpdatedState(setzen)
    Box(
        modifier
            .height(56.dp)
            .background(if (gehalten) Farben.fixierGehalten else Color.Transparent, CircleShape)
            .border(2.dp, Farben.fixierRand, CircleShape)
            .semantics {
                contentDescription = "Fixieren"
                stateDescription = if (gehalten) "gehalten" else "nicht gehalten"
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    aktSetzen(true)
                    try {
                        do {
                            val ereignis = awaitPointerEvent()
                            ereignis.changes.forEach { it.consume() }
                        } while (ereignis.changes.any { it.pressed })
                    } finally {
                        aktSetzen(false)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (gehalten) "Felder antippen" else "Fixieren: halten",
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun ZoomKnopf(zeichen: String, beschreibung: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.size(56.dp).semantics { contentDescription = beschreibung },
        shape = CircleShape,
        border = BorderStroke(1.dp, Farben.rand),
        contentPadding = PaddingValues(0.dp),
    ) {
        Text(zeichen, color = Farben.schrift, fontSize = 24.sp)
    }
}
