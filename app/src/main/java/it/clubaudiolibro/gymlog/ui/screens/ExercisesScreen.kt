package it.clubaudiolibro.gymlog.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.clubaudiolibro.gymlog.MainViewModel
import it.clubaudiolibro.gymlog.data.AppData
import it.clubaudiolibro.gymlog.data.Exercise
import it.clubaudiolibro.gymlog.domain.*
import it.clubaudiolibro.gymlog.ui.components.*
import it.clubaudiolibro.gymlog.ui.theme.*
import androidx.compose.foundation.lazy.LazyRow

/** Muscoli e attrezzo di un esercizio, per il sottotitolo dell'elenco. */
fun exerciseSubtitle(d: AppData, e: Exercise): String =
    listOfNotNull(
        d.musclesOf(e.id).joinToString(", ") { it.name }.ifEmpty { null },
        d.equipmentById(e.equipmentId)?.name,
    ).joinToString(" · ")

@Composable
fun ExercisesScreen(vm: MainViewModel, onOpen: (String) -> Unit, onNew: () -> Unit) = WithData(vm) { d ->
    var query by rememberSaveable { mutableStateOf("") }
    var muscleFilter by rememberSaveable { mutableStateOf<String?>(null) }
    // Si ricalcolano solo quando cambiano i dati o il filtro, non a ogni lettera scritta nella ricerca.
    val all = remember(d) { d.activeExercises() }
    val searchNames = remember(all) { all.associate { it.id to normalizeForSearch(it.name) } }
    val used = remember(d) {
        val live = all.mapTo(HashSet()) { it.id }
        val ids = d.exerciseMuscles.filter { it.exerciseId in live }.mapTo(HashSet()) { it.muscleId }
        d.sortedMuscles().filter { it.id in ids }
    }
    if (muscleFilter != null && used.none { it.id == muscleFilter }) muscleFilter = null
    val q = normalizeForSearch(query.trim())
    val inMuscle = remember(d, muscleFilter) {
        muscleFilter?.let { m -> d.exerciseMuscles.filter { it.muscleId == m }.mapTo(HashSet()) { it.exerciseId } }
    }
    val shown = all.filter { e -> (inMuscle == null || e.id in inMuscle) && (q.isEmpty() || searchNames.getValue(e.id).contains(q)) }
    ScreenColumn {
        ScreenHeader("Esercizi", actions = { TkIconButton(TkIcons.Plus, "Nuovo esercizio", onNew) })
        if (all.isEmpty()) {
            EmptyState(
                "Nessun esercizio", "Crea il primo esercizio del tuo database.", icon = TkIcons.Dumbbell,
                action = { TkButton("Nuovo esercizio", onNew, icon = TkIcons.Plus) },
            )
            return@ScreenColumn
        }
        TkField(query, { query = it }, Modifier.padding(horizontal = ScreenMargin), placeholder = "Cerca esercizio")
        if (used.isNotEmpty()) {
            LazyRow(
                Modifier.padding(top = 10.dp), contentPadding = PaddingValues(horizontal = ScreenMargin),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { TkChip("Tutti", muscleFilter == null, { muscleFilter = null }) }
                items(used, key = { it.id }) { m -> TkChip(m.name, muscleFilter == m.id, { muscleFilter = if (muscleFilter == m.id) null else m.id }) }
            }
        }
        Text(
            if (shown.size == 1) "1 esercizio" else "${shown.size} esercizi", style = Tk.caption, color = Pista.TextDim,
            modifier = Modifier.padding(horizontal = ScreenMargin, vertical = 10.dp),
        )
        if (shown.isEmpty()) {
            Text("Nessun esercizio trovato.", style = Tk.body, color = Pista.TextDim, modifier = Modifier.padding(horizontal = ScreenMargin))
        } else {
            LazyColumn(
                state = rememberLazyListState(), contentPadding = PaddingValues(start = ScreenMargin, end = ScreenMargin, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(shown, key = { it.id }) { e ->
                    ListRow(
                        e.name.caps(), subtitle = exerciseSubtitle(d, e).ifEmpty { null }, titleStyle = Tk.name,
                        onClick = { onOpen(e.id) },
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                EfficacyBadge(e.efficacy)
                                Chevron()
                            }
                        },
                    )
                }
            }
        }
    }
}
