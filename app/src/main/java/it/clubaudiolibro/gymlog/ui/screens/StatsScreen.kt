package it.clubaudiolibro.gymlog.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.clubaudiolibro.gymlog.MainViewModel
import it.clubaudiolibro.gymlog.domain.*
import it.clubaudiolibro.gymlog.ui.components.*
import it.clubaudiolibro.gymlog.ui.theme.*
import java.time.LocalDate

private val MONTHS_LOWER = listOf("gennaio", "febbraio", "marzo", "aprile", "maggio", "giugno", "luglio", "agosto", "settembre", "ottobre", "novembre", "dicembre")

/** Statistiche: tre numeri sulle voci del diario scelte (allenamenti e/o attività, almeno un tipo sempre acceso). */
@Composable
fun StatsScreen(vm: MainViewModel) {
    WithData(vm) { d ->
        val today = remember { LocalDate.now() }
        var kinds by remember { mutableStateOf(vm.prefs.statsKinds) }
        val s = d.computeStats(kinds, today)
        val both = kinds.workouts && kinds.activities
        val noun = if (both) "sessioni" else if (kinds.activities) "attività" else "allenamenti"
        fun toggle(next: StatsKinds) {
            if (!next.workouts && !next.activities) return
            kinds = next; vm.prefs.statsKinds = next
        }
        ScreenColumn {
            ScreenHeader("Statistiche")
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ScreenMargin).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TkChip("Allenamenti", kinds.workouts, { toggle(kinds.copy(workouts = !kinds.workouts)) }, Modifier.weight(1f))
                    TkChip("Attività", kinds.activities, { toggle(kinds.copy(activities = !kinds.activities)) }, Modifier.weight(1f))
                }
                StatTile(
                    s.inMonth.toString(), noun.replaceFirstChar { it.uppercase() } + " a " + MONTHS_LOWER[today.monthValue - 1],
                    if (both) "nel mese" else "completati nel mese",
                )
                StatTile("%s".format(Fmt.decimal1(s.perWeek)), "Media a settimana", "ultime 4 settimane (${s.last4Weeks} $noun)")
                StatTile(
                    if (s.avgStars == null) "–" else Fmt.decimal1(s.avgStars) + " ★", "Media stelline",
                    if (s.ratedCount > 0) "ultimi 30 giorni (${s.ratedCount} con stelline)" else "nessuna stellina negli ultimi 30 giorni",
                )
                Text("Contano le voci del diario scelte qui sopra; deve restarne acceso almeno un tipo.", style = Tk.caption, color = Pista.TextDim)
            }
        }
    }
}

@Composable
private fun StatTile(value: String, label: String, sub: String) {
    Column(Modifier.fillMaxWidth().clip(TkShape).background(Pista.Surface).border(1.dp, Pista.Line, TkShape).padding(16.dp)) {
        Text(value, style = Tk.title.copy(fontSize = 48.sp), color = Pista.Lime)
        Text(label.caps(), style = Tk.label.copy(fontSize = 16.sp), color = Pista.Text)
        Text(sub, style = Tk.caption, color = Pista.TextDim)
    }
}

