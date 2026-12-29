package de.blaintino.pipes

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.blaintino.pipes.logik.Ansicht
import de.blaintino.pipes.logik.Generator
import de.blaintino.pipes.logik.GeneratorZwei
import de.blaintino.pipes.logik.Spiel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MODUS = "zwei_farben"
private const val RUNDUM = "rundum"

/** Jeder Modus behält sein eigenes laufendes Rätsel. */
private fun schluessel(zweiFarben: Boolean) = if (zweiFarben) "spiel_zwei" else "spiel"

/** Hält das laufende Spiel über Drehungen und speichert es für den nächsten Start. */
class SpielViewModel(app: Application) : AndroidViewModel(app) {

    private val speicher = app.getSharedPreferences("pipes", Context.MODE_PRIVATE)

    var zweiFarben by mutableStateOf(speicher.getBoolean(MODUS, false))
        private set

    /** Neue Rätsel haben keinen Rand. */
    var rundum by mutableStateOf(speicher.getBoolean(RUNDUM, false))
        private set

    var spiel by mutableStateOf(gespeichert(zweiFarben))
        private set

    var erzeugtGerade by mutableStateOf(false)
        private set

    /** null = noch keine Ansicht gewählt (neues Rätsel). */
    var ansicht by mutableStateOf<Ansicht?>(null)

    /** Die Gewinnanzeige wurde mit "Ansehen" weggeklickt. */
    var gewinnAusgeblendet by mutableStateOf(false)

    /** Feld, zu dem das Spielfeld gerade springen und das es hervorheben soll. */
    var sprung by mutableStateOf<Int?>(null)
        private set

    private var zuletztGefunden = -1

    private var auftrag: Job? = null

    // Die Uhr läuft nur, wenn die App vorne ist, den Fokus hat und das Spielfeld frei liegt.
    private var vorne = false
    private var fokus = false
    private var verdeckt = false

    /** Zeitpunkt, ab dem noch nicht gutgeschriebene Spielzeit läuft; null = Uhr steht. */
    private var seit: Long? = null

    init {
        if (spiel == null) neuImModus()
    }

    private fun gespeichert(zwei: Boolean): Spiel? = speicher.getString(schluessel(zwei), null)?.let(Spiel::laden)

    private fun neuImModus() {
        val seite = if (zweiFarben) 9 else 15
        neu(seite, seite)
    }

    fun modus(zwei: Boolean) {
        if (zwei == zweiFarben) return
        auftrag?.cancel()
        erzeugtGerade = true
        uhrStellen() // Zeit noch dem bisherigen Rätsel gutschreiben
        zweiFarben = zwei
        speicher.edit { putBoolean(MODUS, zwei) }
        spiel = gespeichert(zwei)
        ansicht = null
        sucheZuruecksetzen()
        gewinnAusgeblendet = false
        erzeugtGerade = false
        if (spiel == null) neuImModus() else uhrStellen()
    }

    fun rundumWechseln() {
        rundum = !rundum
        speicher.edit { putBoolean(RUNDUM, rundum) }
    }

    fun neu(breite: Int, hoehe: Int) {
        auftrag?.cancel()
        erzeugtGerade = true
        uhrStellen()
        val zwei = zweiFarben
        val rund = rundum
        auftrag = viewModelScope.launch {
            val neues = withContext(Dispatchers.Default) {
                if (zwei) {
                    GeneratorZwei.erzeuge(breite, hoehe, abbrechen = { ensureActive() }, rund = rund)
                } else {
                    Generator.erzeuge(breite, hoehe, abbrechen = { ensureActive() }, rund = rund)
                }
            }
            ansicht = null
            gewinnAusgeblendet = false
            sucheZuruecksetzen()
            uebernehmen(neues)
            erzeugtGerade = false
            uhrStellen()
        }
    }

    fun antippen(feld: Int, fixieren: Boolean) {
        if (erzeugtGerade) return
        uhrStellen() // erst die Zeit bis zu diesem Zug gutschreiben
        val jetzt = spiel ?: return
        uebernehmen(if (fixieren) jetzt.fixierungGewechselt(feld) else jetzt.gedreht(feld))
        uhrStellen()
    }

    fun loesungZeigen() {
        if (erzeugtGerade) return
        uhrStellen()
        spiel?.let { uebernehmen(it.aufgeloest()) }
        uhrStellen()
    }

    /** Springt reihum zur nächsten Stelle, an der noch etwas fehlt. */
    fun offeneStelleFinden() {
        if (erzeugtGerade) return
        val stellen = spiel?.offeneStellen().orEmpty()
        val naechste = stellen.firstOrNull { it > zuletztGefunden } ?: stellen.firstOrNull() ?: return
        zuletztGefunden = naechste
        sprung = naechste
    }

    fun sprungBeendet() {
        sprung = null
    }

    private fun sucheZuruecksetzen() {
        sprung = null
        zuletztGefunden = -1
    }

    fun appVorne(ja: Boolean) {
        vorne = ja
        uhrStellen()
    }

    fun appFokus(ja: Boolean) {
        fokus = ja
        uhrStellen()
    }

    /** Ein Blatt oder eine Nachfrage liegt über dem Spielfeld. */
    fun spielfeldVerdeckt(ja: Boolean) {
        verdeckt = ja
        uhrStellen()
    }

    /** Schreibt die gelaufene Zeit gut und startet oder stoppt die Uhr passend zum Zustand. */
    private fun uhrStellen() {
        val jetzt = SystemClock.elapsedRealtime()
        seit?.let { start -> spiel?.let { uebernehmen(it.mitZeit(jetzt - start)) } }
        val laeuft = vorne && fokus && !verdeckt && !erzeugtGerade && spiel?.geloest == false
        seit = if (laeuft) jetzt else null
    }

    private fun uebernehmen(neues: Spiel) {
        if (neues === spiel) return
        spiel = neues
        speicher.edit { putString(schluessel(neues.zweiFarben), neues.speichern()) }
    }
}
