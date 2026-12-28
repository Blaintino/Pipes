package de.blaintino.pipes

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.blaintino.pipes.logik.Ansicht
import de.blaintino.pipes.logik.Generator
import de.blaintino.pipes.logik.Spiel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val SCHLUESSEL = "spiel"

/** Hält das laufende Spiel über Drehungen und speichert es für den nächsten Start. */
class SpielViewModel(app: Application) : AndroidViewModel(app) {

    private val speicher = app.getSharedPreferences("pipes", Context.MODE_PRIVATE)

    var spiel by mutableStateOf(speicher.getString(SCHLUESSEL, null)?.let(Spiel::laden))
        private set

    var erzeugtGerade by mutableStateOf(false)
        private set

    /** null = noch keine Ansicht gewählt (neues Rätsel). */
    var ansicht by mutableStateOf<Ansicht?>(null)

    private var auftrag: Job? = null

    init {
        if (spiel == null) neu(15, 15)
    }

    fun neu(breite: Int, hoehe: Int) {
        auftrag?.cancel()
        erzeugtGerade = true
        auftrag = viewModelScope.launch {
            val neues = withContext(Dispatchers.Default) {
                Generator.erzeuge(breite, hoehe) { ensureActive() }
            }
            ansicht = null
            uebernehmen(neues)
            erzeugtGerade = false
        }
    }

    fun antippen(feld: Int, fixieren: Boolean) {
        val jetzt = spiel ?: return
        if (erzeugtGerade) return
        uebernehmen(if (fixieren) jetzt.fixierungGewechselt(feld) else jetzt.gedreht(feld))
    }

    fun loesungZeigen() {
        if (erzeugtGerade) return
        spiel?.let { uebernehmen(it.aufgeloest()) }
    }

    private fun uebernehmen(neues: Spiel) {
        if (neues === spiel) return
        spiel = neues
        speicher.edit { putString(SCHLUESSEL, neues.speichern()) }
    }
}
