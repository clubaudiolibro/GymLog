package it.clubaudiolibro.gymlog.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import it.clubaudiolibro.gymlog.MainViewModel
import it.clubaudiolibro.gymlog.data.*
import it.clubaudiolibro.gymlog.domain.*
import it.clubaudiolibro.gymlog.ui.components.*
import it.clubaudiolibro.gymlog.ui.theme.*
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/** Esercizi disponibili da aggiungere (esclusi quelli in `exclude`), con il gruppo che li usa già come nota. */
fun exercisePickItems(d: AppData, exclude: Set<String>): List<PickItem> =
    d.activeExercises().filter { it.id !in exclude }.map { e ->
        val inGroups = d.usageOfExercise(e.id).first
        PickItem(e.id, e.name, exerciseSubtitle(d, e).ifEmpty { null }, if (inGroups.isNotEmpty()) "in " + inGroups.joinToString(", ") { it.name } else null)
    }

/** Un allenamento: gruppi ed esercizi singoli in ordine trascinabile, ciascuno con i suoi valori. */
@Composable
fun WorkoutEditScreen(
    vm: MainViewModel,
    id: String,
    onBack: () -> Unit,
    onRun: (String) -> Unit,
    onOpenGroup: (String) -> Unit,
    onEditExercise: (String) -> Unit,
    onOpenWorkout: (String) -> Unit,
) = WithData(vm) { d ->
    val w = d.workout(id)
    if (w == null || w.deletedAt != null) {
        ScreenColumn {
            ScreenHeader("Allenamento", onBack = onBack)
            EmptyState("Allenamento non trovato", "Forse è nel cestino.", action = { TkButton("Indietro", onBack, kind = BtnKind.Secondary) })
        }
        return@WithData
    }
    val items = d.itemsOfWorkout(id)
    var local by remember(items) { mutableStateOf(items) }
    val listState = rememberLazyListState()
    val reorder = rememberReorderableLazyListState(listState) { from, to ->
        val a = local.indexOfFirst { it.id == from.key }
        val b = local.indexOfFirst { it.id == to.key }
        if (a >= 0 && b >= 0) local = local.toMutableList().apply { add(b, removeAt(a)) }
    }
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var duplicating by remember { mutableStateOf(false) }
    var trashing by remember { mutableStateOf(false) }
    var addingGroup by remember { mutableStateOf(false) }
    var addingExercise by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<WorkoutItem?>(null) }
    val present = items.mapNotNull { it.groupId ?: it.exerciseId }.toSet()

    ScreenColumn {
        ScreenHeader(w.name, onBack = onBack, actions = { TkIconButton(TkIcons.More, "Azioni dell'allenamento", { menu = true }) })
        LazyColumn(
            state = listState, modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = ScreenMargin, end = ScreenMargin, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (items.isEmpty()) {
                item(key = "empty") { Text("Allenamento vuoto: aggiungi un gruppo o un esercizio singolo.", style = Tk.body, color = Pista.TextDim, modifier = Modifier.padding(vertical = 8.dp)) }
            }
            items(local, key = { it.id }) { item ->
                ReorderableItem(reorder, key = item.id) { _ ->
                    val drag = Modifier.draggableHandle(onDragStopped = { vm.reorderWorkoutItems(id, local.map { x -> x.id }) })
                    if (item.kind == KIND_GROUP) {
                        GroupBlock(d, vm, item, drag, { removing = item }, onOpenGroup, onEditExercise)
                    } else {
                        val ex = d.exercise(item.exerciseId)!!
                        ExerciseValuesCard(
                            ex, item.values(), { v -> vm.setWorkoutItemValues(item.id, v) }, { onEditExercise(ex.id) },
                            unit = d.unitOf(ex), unitSheet = { UnitSheet(vm, d, ex, it) },
                            handle = { DragHandle(drag, "Trascina per spostare ${ex.name}") },
                            onRemove = { removing = item }, removeLabel = "Togli ${ex.name} dall'allenamento",
                        )
                    }
                }
            }
            item(key = "add") {
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TkButton("Gruppo", { addingGroup = true }, Modifier.weight(1f), kind = BtnKind.Secondary, icon = TkIcons.Folder)
                    TkButton("Esercizio", { addingExercise = true }, Modifier.weight(1f), kind = BtnKind.Secondary, icon = TkIcons.Dumbbell)
                }
            }
        }
    }

    if (menu) {
        ActionSheet(
            w.name,
            listOf(
                SheetAction("Inizia l'allenamento", TkIcons.Play) { onRun(id) },
                SheetAction("Rinomina", TkIcons.Edit) { renaming = true },
                SheetAction("Duplica", TkIcons.Copy) { duplicating = true },
                SheetAction("Sposta nel cestino", TkIcons.Trash, danger = true) { trashing = true },
            ),
            onDismiss = { menu = false },
        )
    }
    if (renaming) PromptDialog("Rinomina allenamento", initial = w.name, onDismiss = { renaming = false }, onConfirm = { n -> renaming = false; if (n != w.name) vm.renameWorkout(w, n) })
    if (duplicating) {
        PromptDialog(
            "Duplica allenamento", label = "Nome della copia", initial = "${w.name} (copia)", confirmLabel = "Duplica",
            onDismiss = { duplicating = false }, onConfirm = { n -> duplicating = false; vm.duplicateWorkout(w, n, onOpenWorkout) },
        )
    }
    if (trashing) {
        ConfirmDialog(
            "Spostare nel cestino?", "«${w.name}» potrà essere ripristinato dal cestino. Il diario conserva comunque le voci passate.",
            "Sposta nel cestino", danger = true, onDismiss = { trashing = false }, onConfirm = { trashing = false; vm.trashWorkout(w, onBack) },
        )
    }
    if (addingGroup) {
        PickSheet(
            "Aggiungi un gruppo",
            d.activeGroups().filter { it.id !in present }.map { g ->
                PickItem(g.id, g.name, d.itemsOfGroup(g.id).joinToString(", ") { i -> d.exercise(i.exerciseId)!!.name }.ifEmpty { "Gruppo vuoto" })
            },
            "Nessun gruppo disponibile: crealo in Allenamenti → Gruppi di esercizi.",
            onPick = { vm.addWorkoutItem(id, KIND_GROUP, it) }, onDismiss = { addingGroup = false },
        )
    }
    if (addingExercise) {
        PickSheet(
            "Aggiungi un esercizio singolo", exercisePickItems(d, present), "Nessun esercizio disponibile: creane uno nella sezione Esercizi.",
            onPick = { vm.addWorkoutItem(id, KIND_EXERCISE, it) }, onDismiss = { addingExercise = false },
        )
    }
    removing?.let { it ->
        val name = if (it.kind == KIND_GROUP) d.group(it.groupId)?.name else d.exercise(it.exerciseId)?.name
        ConfirmDialog(
            if (it.kind == KIND_GROUP) "Togliere il gruppo «$name»?" else "Togliere «$name»?",
            if (it.kind == KIND_GROUP) "Il gruppo resta disponibile con i suoi valori; viene solo tolto da questo allenamento."
            else "L'esercizio resta nel database; si perdono solo i valori in questo allenamento.",
            "Togli", danger = true, onDismiss = { removing = null }, onConfirm = { vm.removeWorkoutItem(it.id); removing = null },
        )
    }
}

/** Blocco di un gruppo dentro l'allenamento: i valori sono quelli del gruppo (condivisi con gli altri allenamenti). */
@Composable
private fun GroupBlock(
    d: AppData,
    vm: MainViewModel,
    item: WorkoutItem,
    drag: Modifier,
    onRemove: () -> Unit,
    onOpenGroup: (String) -> Unit,
    onEditExercise: (String) -> Unit,
) {
    val g = d.group(item.groupId)!!
    val exItems = d.itemsOfGroup(g.id)
    val shared = d.workoutsUsingGroup(g.id).size > 1
    Column(Modifier.fillMaxWidth().clip(TkShape).background(Pista.Line).padding(bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            DragHandle(drag, "Trascina per spostare il gruppo ${g.name}")
            TkIcon(TkIcons.Folder, tint = Pista.Lime, size = 20.dp)
            Text(g.name.caps(), style = Tk.name, color = Pista.Text, modifier = Modifier.weight(1f).padding(start = 8.dp))
            TkIconButton(TkIcons.Edit, "Modifica il gruppo ${g.name}", { onOpenGroup(g.id) })
            TkIconButton(TkIcons.Close, "Togli il gruppo ${g.name} dall'allenamento", onRemove, tint = Pista.TextDim)
        }
        if (shared) Text("Valori condivisi con gli altri allenamenti che usano questo gruppo.", style = Tk.caption, color = Pista.TextDim, modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp))
        if (exItems.isEmpty()) {
            Text("Gruppo vuoto: tocca la matita per aggiungere esercizi.", style = Tk.caption, color = Pista.TextDim, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
        }
        Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (gi in exItems) {
                val ex = d.exercise(gi.exerciseId)!!
                key(gi.id) { ExerciseValuesCard(ex, gi.values(), { v -> vm.setGroupItemValues(gi.id, v) }, { onEditExercise(ex.id) }, d.unitOf(ex), { UnitSheet(vm, d, ex, it) }) }
            }
        }
    }
}
