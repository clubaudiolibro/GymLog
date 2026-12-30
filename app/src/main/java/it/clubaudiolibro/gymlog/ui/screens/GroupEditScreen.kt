package it.clubaudiolibro.gymlog.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.clubaudiolibro.gymlog.MainViewModel
import it.clubaudiolibro.gymlog.data.GroupItem
import it.clubaudiolibro.gymlog.data.values
import it.clubaudiolibro.gymlog.domain.*
import it.clubaudiolibro.gymlog.ui.components.*
import it.clubaudiolibro.gymlog.ui.theme.*
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/** Un gruppo di esercizi: ordine trascinabile, valori, aggiunta e rimozione. */
@Composable
fun GroupEditScreen(vm: MainViewModel, id: String, onBack: () -> Unit, onEditExercise: (String) -> Unit) = WithData(vm) { d ->
    val g = d.group(id)
    if (g == null || g.deletedAt != null) {
        ScreenColumn {
            ScreenHeader("Gruppo", onBack = onBack)
            EmptyState("Gruppo non trovato", "Forse è nel cestino.", action = { TkButton("Indietro", onBack, kind = BtnKind.Secondary) })
        }
        return@WithData
    }
    val items = d.itemsOfGroup(id)
    var local by remember(items) { mutableStateOf(items) }
    val listState = rememberLazyListState()
    val reorder = rememberReorderableLazyListState(listState) { from, to ->
        val a = local.indexOfFirst { it.id == from.key }
        val b = local.indexOfFirst { it.id == to.key }
        if (a >= 0 && b >= 0) local = local.toMutableList().apply { add(b, removeAt(a)) }
    }
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var trashing by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<GroupItem?>(null) }
    val used = d.workoutsUsingGroup(id)

    ScreenColumn {
        ScreenHeader(g.name, onBack = onBack, actions = { TkIconButton(TkIcons.More, "Azioni del gruppo", { menu = true }) })
        LazyColumn(
            state = listState, modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = ScreenMargin, end = ScreenMargin, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "hint") {
                Text(
                    if (used.isEmpty()) "Non ancora usato in un allenamento."
                    else "Usato in: ${used.joinToString(", ") { it.name }}. I valori sono condivisi: cambiandoli qui cambiano anche lì.",
                    style = Tk.caption, color = Pista.TextDim,
                )
            }
            if (items.isEmpty()) item(key = "empty") { Text("Il gruppo è vuoto: aggiungi il primo esercizio.", style = Tk.body, color = Pista.TextDim) }
            items(local, key = { it.id }) { gi ->
                ReorderableItem(reorder, key = gi.id) { _ ->
                    val ex = d.exercise(gi.exerciseId)!!
                    val drag = Modifier.draggableHandle(onDragStopped = { vm.reorderGroupItems(id, local.map { x -> x.id }) })
                    ExerciseValuesCard(
                        ex, gi.values(), { v -> vm.setGroupItemValues(gi.id, v) }, { onEditExercise(ex.id) },
                        unit = d.unitOf(ex), unitSheet = { UnitSheet(vm, d, ex, it) },
                        handle = { DragHandle(drag, "Trascina per spostare ${ex.name}") },
                        onRemove = { removing = gi }, removeLabel = "Togli ${ex.name} dal gruppo",
                    )
                }
            }
            item(key = "add") { TkButton("Aggiungi esercizio", { adding = true }, Modifier.fillMaxWidth(), kind = BtnKind.Secondary, icon = TkIcons.Plus) }
        }
    }

    if (menu) {
        ActionSheet(
            g.name,
            listOf(
                SheetAction("Rinomina", TkIcons.Edit) { renaming = true },
                SheetAction("Sposta nel cestino", TkIcons.Trash, danger = true) { trashing = true },
            ),
            onDismiss = { menu = false },
        )
    }
    if (renaming) PromptDialog("Rinomina gruppo", initial = g.name, onDismiss = { renaming = false }, onConfirm = { n -> renaming = false; if (n != g.name) vm.renameGroup(g, n) })
    if (trashing) {
        ConfirmDialog(
            "Spostare nel cestino?",
            "«${g.name}» " + (if (used.isNotEmpty()) "sparirà anche da: ${used.joinToString(", ") { it.name }}. " else "") + "Potrai ripristinarlo dal cestino con tutti i valori.",
            "Sposta nel cestino", danger = true, onDismiss = { trashing = false }, onConfirm = { trashing = false; vm.trashGroup(g, onBack) },
        )
    }
    if (adding) {
        PickSheet(
            "Aggiungi al gruppo", exercisePickItems(d, items.map { it.exerciseId }.toSet()),
            "Nessun esercizio disponibile: creane uno nella sezione Esercizi.",
            onPick = { vm.addExerciseToGroup(id, it) }, onDismiss = { adding = false },
        )
    }
    removing?.let { gi ->
        val ex = d.exercise(gi.exerciseId)
        ConfirmDialog(
            "Togliere «${ex?.name}» dal gruppo?", "L'esercizio resta nel database; si perdono solo i valori di questo gruppo.",
            "Togli", danger = true, onDismiss = { removing = null }, onConfirm = { vm.removeGroupItem(gi.id); removing = null },
        )
    }
}
