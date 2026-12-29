package de.blaintino.pipes

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import de.blaintino.pipes.ui.PipesThema
import de.blaintino.pipes.ui.Spielbildschirm

class MainActivity : ComponentActivity() {

    private val modell: SpielViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dunkel = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = dunkel, navigationBarStyle = dunkel)
        setContent {
            PipesThema {
                Spielbildschirm(modell)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        modell.appVorne(true)
    }

    override fun onPause() {
        modell.appVorne(false)
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        modell.appFokus(hasFocus)
    }
}
