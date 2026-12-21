package it.clubaudiolibro.gymlog.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.clubaudiolibro.gymlog.MainViewModel
import it.clubaudiolibro.gymlog.ui.components.*
import it.clubaudiolibro.gymlog.ui.theme.*

/** Impostazioni: preset del timer di riposo e versione dell'app. */
@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit) = WithData(vm) { d ->
    ScreenColumn {
        ScreenHeader("Impostazioni", onBack = onBack, showTimer = false)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ScreenMargin).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("Timer di riposo", Modifier.padding(top = 4.dp))
            Text("I tempi (in secondi) che trovi sui pulsanti del timer. Il timer è solo visivo: niente suoni né vibrazione.", style = Tk.caption, color = Pista.TextDim)
            PresetEditor(d.settings.timerPresets, { vm.saveTimerPresets(it) })
            SectionLabel("Informazioni")
            ListRow("GymLog", subtitle = "Versione ${vm.appVersion}")
            Text("Funziona senza internet: i dati restano sul telefono (internet serve solo al backup su Google Drive, se lo accendi). Font Barlow (licenza SIL Open Font).", style = Tk.caption, color = Pista.TextDim)
        }
    }
}
