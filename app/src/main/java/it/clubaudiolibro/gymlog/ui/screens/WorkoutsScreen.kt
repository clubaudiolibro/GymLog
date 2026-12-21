package it.clubaudiolibro.gymlog.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.clubaudiolibro.gymlog.MainViewModel
import it.clubaudiolibro.gymlog.data.AppData
import it.clubaudiolibro.gymlog.data.KIND_GROUP
import it.clubaudiolibro.gymlog.domain.*
import it.clubaudiolibro.gymlog.ui.components.*
import it.clubaudiolibro.gymlog.ui.theme.*
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

private fun plural(n: Int, one: String, many: String) = "$n ${if (n == 1) one else many}"

/** Allenamenti (ordine trascinabile) e gruppi di esercizi. */
@Composable
fun WorkoutsScreen(
    vm: MainViewModel,
    onOpenWorkout: (String) -> Unit,
    onOpenGroup: (String) -> Unit,
    onRun: (String) -> Unit,
) = WithData(vm) { d ->
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var creating by remember { mutableStateOf(false) }
    ScreenColumn {
        ScreenHeader(
            "Allenamenti",
            actions = { TkIconButton(TkIcons.Plus, if (tab == 0) "Nuovo allenamento" else "Nuovo gruppo", { creating = true }) },
        )
        Row(Modifier.padding(horizontal = ScreenMargin).padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TkChip("Allenamenti", tab == 0, { tab = 0 }, Modifier.weight(1f))
            TkChip("Gruppi di esercizi", tab == 1, { tab = 1 }, Modifier.weight(1f))
        }
        if (tab == 0) WorkoutList(d, vm, onOpenWorkout, onRun) else GroupList(d, onOpenGroup)
    }
    if (creating) {
        PromptDialog(
            if (tab == 0) "Nuovo allenamento" else "Nuovo gruppo",
            placeholder = if (tab == 0) "Es. Allenamento A" else "Es. Gambe", confirmLabel = "Crea",
            onDismiss = { creating = false },
            onConfirm = { n ->
                creating = false
                if (tab == 0) vm.createWorkout(n, onOpenWorkout) else vm.createGroup(n, onOpenGroup)
            },
        )
    }
}

@Composable
private fun WorkoutList(d: AppData, vm: MainViewModel, onOpen: (String) -> Unit, onRun: (String) -> Unit) {
    val workouts = d.activeWorkouts()
    if (workouts.isEmpty()) {
        EmptyState("Nessun allenamento", "Un allenamento è fatto di gruppi e/o esercizi singoli. Premi + per crearne uno.", icon = TkIcons.List)
        return
    }
    var local by remember(workouts) { mutableStateOf(workouts) }
    val listState = rememberLazyListState()
    val reorder = rememberReorderableLazyListState(listState) { from, to ->
        val a = local.indexOfFirst { it.id == from.key }
        val b = local.indexOfFirst { it.id == to.key }
        if (a >= 0 && b >= 0) local = local.toMutableList().apply { add(b, removeAt(a)) }
    }
    var picking by remember { mutableStateOf(false) }
    val suggestion = d.suggestedWorkout()

    LazyColumn(
        state = listState, contentPadding = PaddingValues(start = ScreenMargin, end = ScreenMargin, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (suggestion != null) {
            item(key = "suggestion") {
                Column(Modifier.fillMaxWidth().clip(TkShape).background(Pista.Surface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("COSA ALLENARE OGGI", style = Tk.label, color = Pista.TextDim)
                    Text(suggestion.workout.name.caps(), style = Tk.title.copy(fontSize = 30.sp), color = Pista.Lime)
                    Text(
                        if (suggestion.after != null) "Dopo ${suggestion.after.name} · ${Fmt.date(suggestion.after.day)}" else "Nessun allenamento completato finora",
                        style = Tk.caption, color = Pista.TextDim,
                    )
                    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TkButton("Inizia", { onRun(suggestion.workout.id) }, Modifier.fillMaxWidth(), icon = TkIcons.Play)
                        TkButton("Scegli un altro allenamento", { picking = true }, Modifier.fillMaxWidth(), kind = BtnKind.Secondary, compact = true)
                    }
                }
            }
        }
        item(key = "hint") {
            Text(
                "Trascina dalla maniglia per cambiare l'ordine: dopo l'ultimo completato ti viene suggerito il successivo.",
                style = Tk.caption, color = Pista.TextDim, modifier = Modifier.padding(vertical = 6.dp),
            )
        }
        items(local, key = { it.id }) { w ->
            ReorderableItem(reorder, key = w.id) { _ ->
                val handle = Modifier.draggableHandle(onDragStopped = { vm.reorderWorkouts(local.map { it.id }) })
                val sub = listOfNotNull(
                    d.itemsOfWorkout(w.id).count { it.kind == KIND_GROUP }.takeIf { it > 0 }?.let { plural(it, "gruppo", "gruppi") },
                    plural(d.exerciseCount(w.id), "esercizio", "esercizi"),
                ).joinToString(" · ")
                Row(
                    Modifier.fillMaxWidth().clip(TkShape).background(Pista.Surface).heightIn(min = 64.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DragHandle(handle, "Trascina per spostare ${w.name}")
                    Column(Modifier.weight(1f).clip(TkShape).clickable(role = Role.Button) { onOpen(w.id) }.padding(vertical = 10.dp)) {
                        Text(w.name.caps(), style = Tk.name, color = Pista.Text)
                        Text(sub, style = Tk.caption, color = Pista.TextDim)
                    }
                    TkIconButton(TkIcons.Play, "Inizia ${w.name}", { onRun(w.id) }, tint = Pista.Lime)
                }
            }
        }
    }
    if (picking && suggestion != null) {
        PickSheet(
            "Quale allenamento?",
            workouts.map { PickItem(it.id, it.name, note = if (it.id == suggestion.workout.id) "suggerito" else null) },
            "Nessun allenamento.", onPick = onRun, onDismiss = { picking = false },
        )
    }
}

@Composable
private fun GroupList(d: AppData, onOpen: (String) -> Unit) {
    val groups = d.activeGroups()
    if (groups.isEmpty()) {
        EmptyState("Nessun gruppo", "Un gruppo (es. «Gambe») raccoglie esercizi in un ordine preciso e si può usare in più allenamenti.", icon = TkIcons.Folder)
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(start = ScreenMargin, end = ScreenMargin, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(groups, key = { it.id }) { g ->
            val used = d.workoutsUsingGroup(g.id)
            val sub = plural(d.itemsOfGroup(g.id).size, "esercizio", "esercizi") + " · " +
                if (used.isEmpty()) "non usato" else "in " + used.joinToString(", ") { it.name }
            ListRow(
                g.name.caps(), subtitle = sub, titleStyle = Tk.name, onClick = { onOpen(g.id) },
                leading = { TkIcon(TkIcons.Folder, tint = Pista.Lime) }, trailing = { Chevron() },
            )
        }
    }
}

