package de.blaintino.pipes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.blaintino.pipes.logik.BRUECKE_GERADE
import de.blaintino.pipes.logik.BRUECKE_NO
import de.blaintino.pipes.logik.GOLD
import de.blaintino.pipes.logik.MISCHER
import de.blaintino.pipes.logik.NORD
import de.blaintino.pipes.logik.OST
import de.blaintino.pipes.logik.SUED
import de.blaintino.pipes.logik.Spiel
import de.blaintino.pipes.logik.TUERKIS
import de.blaintino.pipes.logik.VIOLETT
import de.blaintino.pipes.logik.WECHSLER
import de.blaintino.pipes.logik.WEST

/** Die Spielanleitung, als eigene Seite über allem. */
@Composable
fun Anleitung(schliessen: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Farben.hintergrund)
            // Nichts darf zum Spielfeld oder Menü darunter durchgehen.
            .pointerInput(Unit) {}
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Anleitung", color = Farben.schrift, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Column(
            Modifier
                .weight(1f)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .testTag("anleitung")
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Inhalt()
        }
        Button(onClick = schliessen, modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth().height(52.dp)) {
            Text("Zurück", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ColumnScope.Inhalt() {
    Abschnitt("Ziel")
    Absatz(
        "Drehe die Rohre so, dass jede Leitung Wasser aus der Quelle bekommt. Es darf kein Rohrende " +
            "offen bleiben und kein Ring entstehen. Jedes Rätsel hat genau eine Lösung und lässt sich " +
            "ohne Raten lösen.",
    )

    Abschnitt("Bedienung")
    Punkt("Drehen", "Feld antippen, es dreht sich im Uhrzeigersinn.")
    Punkt(
        "Fixieren",
        "Einen Finger ruhig auf dem Spielfeld halten und mit einem zweiten Felder antippen. Oder " +
            "„Fixieren: an/aus“ umschalten. Fixierte Felder sind braun hinterlegt und drehen sich nicht.",
    )
    Punkt("Ansicht", "Ziehen verschiebt, zwei Finger zoomen.")
    Punkt("Neues Spiel", "Modus, Größe und „Rundum“ wählen. Dort stehen auch „Lösung zeigen“ und „Neustart“, das dasselbe Rätsel von vorn beginnt.")

    Abschnitt("Tipp")
    Absatz(
        "„Tipp“ springt zu einem Feld und lässt es aufleuchten, dreht aber nichts. Mehrfach drücken " +
            "geht die Felder der Reihe nach durch.",
    )
    Punkt("Rot", "Zuerst falsch fixierte Felder, sonst falsch gedrehte mit Wasser. Diese Tipps werden gezählt.")
    Punkt("Weiß", "Ist nichts davon falsch: eine Stelle, an der noch etwas fehlt. Wird nicht gezählt.")

    Abschnitt("Zwei Farben")
    Absatz(
        "Zwei Quellen, Türkis und Violett, speisen getrennte Netze. Die Farben dürfen sich nicht " +
            "berühren, sonst wird das Netz rot.",
    )
    Absatz(
        "Jedes Rätsel hat Farbtanks und dazu zufällig zwei der drei Bausteine Brücke, Farbwechsler " +
            "und Mischer. Unter 5×5 gibt es keinen Mischer.",
    )
    Beispiel(remember { beispielTank() }, 3, 1, "Farbtank: Das Endstück mit Ring braucht genau diese Farbe. Gefüllt ist es richtig.")

    Abschnitt("Brücke")
    Beispiel(
        remember { beispielBruecke() }, 3, 3,
        "Zwei getrennte Leitungen in einem Feld. An der Kreuzung gibt es nichts zu drehen.",
    )
    Beispiel(
        remember { beispielDoppelbogen() }, 3, 3,
        "Der Doppelbogen hat zwei Stellungen: Antippen ändert, welche Seiten verbunden sind.",
    )

    Abschnitt("Farbwechsler")
    Beispiel(
        remember { beispielWechsler() }, 3, 1,
        "Hinter der Raute fließt die andere Farbe, in beide Richtungen. Zwei hintereinander heben " +
            "sich auf. Gold bleibt Gold.",
    )

    Abschnitt("Mischer")
    Beispiel(
        remember { beispielMischer() }, 3, 2,
        "Bekommt er an den beiden gegenüberliegenden Eingängen einmal Türkis und einmal Violett, " +
            "fließt am goldenen Viereck Gold. Das goldene Netz muss ebenfalls vollständig sein, auch " +
            "mit goldenen Farbtanks.",
    )

    Abschnitt("Rundum")
    Absatz(
        "Zusatz für beide Modi: Das Feld hat keinen Rand. Was rechts hinausführt, kommt links wieder " +
            "herein, ebenso oben und unten. Der helle Bereich ist einmal das ganze Feld, die " +
            "abgedunkelten sind Wiederholungen.",
    )
}

@Composable
private fun Abschnitt(titel: String) {
    Text(titel, Modifier.padding(top = 8.dp), color = Farben.rohrVerbunden, fontSize = 17.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun Absatz(text: String) {
    Text(text, color = Farben.schrift, fontSize = 15.sp, lineHeight = 21.sp)
}

@Composable
private fun Punkt(name: String, text: String) {
    Column {
        Text(name, color = Farben.schrift, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Text(text, color = Farben.schriftLeise, fontSize = 14.sp, lineHeight = 20.sp)
    }
}

/** Kleine Abbildung, gezeichnet wie auf dem Spielfeld, mit Erklärung daneben. */
@Composable
private fun Beispiel(spiel: Spiel, spalten: Int, zeilen: Int, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box { Ausschnitt(spiel, spalten, zeilen, 40.dp) }
        Text(text, Modifier.weight(1f), color = Farben.schrift, fontSize = 14.sp, lineHeight = 20.sp)
    }
}

/** Ein Spielfeld nur zum Zeigen; gesehen wird die oberste(n) Zeile(n) davon. */
private fun beispiel(
    felder: List<Int>,
    quellen: IntArray,
    art: Map<Int, Int> = emptyMap(),
    tanks: Map<Int, Int> = emptyMap(),
): Spiel {
    val zustaende = IntArray(9) { felder.getOrElse(it) { NORD } }
    return Spiel(
        3, 3, zustaende, zustaende,
        zweiFarben = true,
        tanks = IntArray(9) { tanks[it] ?: 0 },
        startfelder = quellen,
        art = IntArray(9) { art[it] ?: 0 },
    )
}

// Türkis läuft waagerecht, Violett senkrecht über dieselbe Kreuzung.
private fun beispielBruecke() = beispiel(
    listOf(OST, SUED, WEST, OST, BRUECKE_GERADE, WEST, OST, NORD, WEST),
    intArrayOf(3, 1),
)

// Türkis biegt nach unten ab, Violett nach rechts.
private fun beispielDoppelbogen() = beispiel(
    listOf(OST, SUED, WEST, OST, BRUECKE_NO, WEST, OST, NORD, WEST),
    intArrayOf(3, 1),
)

private fun beispielTank() = beispiel(
    listOf(OST, OST or WEST, WEST, OST, WEST),
    intArrayOf(0, 3),
    tanks = mapOf(2 to TUERKIS, 4 to GOLD),
)

private fun beispielWechsler() = beispiel(
    listOf(OST, OST or WEST, WEST, OST, WEST),
    intArrayOf(0, 3),
    art = mapOf(1 to WECHSLER),
    tanks = mapOf(2 to VIOLETT),
)

private fun beispielMischer() = beispiel(
    listOf(OST, OST or SUED or WEST, WEST, OST, NORD, WEST),
    intArrayOf(0, 2),
    art = mapOf(1 to MISCHER),
    tanks = mapOf(4 to GOLD),
)
