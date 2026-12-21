package it.clubaudiolibro.gymlog.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import it.clubaudiolibro.gymlog.MainViewModel
import it.clubaudiolibro.gymlog.domain.*
import it.clubaudiolibro.gymlog.ui.components.*
import it.clubaudiolibro.gymlog.ui.theme.*

private fun count(n: Int) = if (n == 1) "1 voce" else "$n voci"

/** «Altro»: liste personali, dati e impostazioni. */
@Composable
fun MoreScreen(vm: MainViewModel, onOpen: (String) -> Unit) = WithData(vm) { d ->
    @Composable
    fun Row(icon: ImageVector, title: String, sub: String?, route: String) = ListRow(
        title, subtitle = sub, onClick = { onOpen(route) },
        leading = { TkIcon(icon, tint = Pista.Lime) }, trailing = { Chevron() },
    )
    ScreenColumn {
        ScreenHeader("Altro")
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = ScreenMargin).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SectionLabel("Liste personali", Modifier.padding(top = 4.dp))
            Row(TkIcons.List, "Gruppi muscolari", count(d.muscles.size), "altro/muscoli")
            Row(TkIcons.Dumbbell, "Attrezzi", count(d.equipment.size), "altro/attrezzi")
            Row(TkIcons.Calendar, "Attività (es. Corsa)", count(d.activeActivities().size), "altro/attivita")
            SectionLabel("Dati")
            val w = d.weightStatus(java.time.LocalDate.now())
            Row(
                TkIcons.Scale, "Peso corporeo",
                if (w.days == null) "Nessun peso inserito" else if (w.due) "Da aggiornare" else "Ultimo: ${Fmt.kg(d.measurementsSorted().first().weight)} kg, con il grafico",
                "altro/peso",
            )
            val now = java.time.Instant.now()
            Row(TkIcons.Download, "Backup", if (d.backupOverdue(now)) "Da fare · " + d.backupStatusText(now) else d.backupStatusText(now), "altro/backup")
            Row(TkIcons.Trash, "Cestino", count(d.trashItems().size), "altro/cestino")
            SectionLabel("App")
            Row(TkIcons.Sliders, "Impostazioni", "Timer di riposo e versione", "altro/impostazioni")
        }
    }
}
