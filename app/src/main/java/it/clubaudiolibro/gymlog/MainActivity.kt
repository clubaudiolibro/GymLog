package it.clubaudiolibro.gymlog

import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import it.clubaudiolibro.gymlog.ui.AppRoot
import it.clubaudiolibro.gymlog.ui.theme.GymLogTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels {
        viewModelFactory { initializer { MainViewModel((application as GymLogApp).container) } }
    }

    private val container get() = (application as GymLogApp).container

    /** Torni nell'app: la notifica non serve più. */
    override fun onStart() {
        super.onStart()
        container.notifier.cancel()
    }

    /** Esci dall'app mentre il timer corre: notifica silenziosa con il conto alla rovescia di sistema. */
    override fun onStop() {
        super.onStop()
        container.timer.finishIfDue()
        val remaining = container.timer.remainingMs()
        if (remaining > 0) container.notifier.show(remaining)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        // «Rimuovi animazioni» nelle impostazioni di sistema: niente transizioni.
        val reduceMotion = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        setContent { GymLogTheme(reduceMotion) { AppRoot(vm) } }
    }
}
