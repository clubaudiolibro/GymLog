package it.clubaudiolibro.gymlog.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import it.clubaudiolibro.gymlog.MainViewModel
import it.clubaudiolibro.gymlog.data.*
import it.clubaudiolibro.gymlog.domain.*
import it.clubaudiolibro.gymlog.ui.components.*
import it.clubaudiolibro.gymlog.ui.theme.*
import java.time.LocalDate

private sealed interface RunRow {
    data class Heading(val key: String, val name: String) : RunRow
    data class Ex(val key: String, val exercise: Exercise, val values: Values, val save: (Values) -> Unit) : RunRow
}

/** Allenamento in corso: schede con spunta, peso, recupero sempre visibile e «Allenamento completato». */
@Composable
fun RunScreen(vm: MainViewModel, workoutId: String, onBack: () -> Unit, onEditWorkout: (String) -> Unit, onEditExercise: (String) -> Unit, onFinished: () -> Unit) {
    // Lo schermo resta acceso solo qui.
    val ctx = LocalContext.current
    DisposableEffect(Unit) {
        val window = (ctx as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    WithData(vm) { d ->
        val w = d.workout(workoutId)
        if (w == null || w.deletedAt != null) {
            ScreenColumn {
                ScreenHeader("Allenamento", onBack = onBack, showTimer = false)
                EmptyState("Allenamento non trovato", "Potrebbe essere nel cestino.")
            }
            return@WithData
        }
        val rows = buildList {
            for (it in d.itemsOfWorkout(w.id)) {
                if (it.kind == KIND_GROUP) {
                    val g = d.group(it.groupId)!!
                    add(RunRow.Heading("h:${it.id}", g.name))
                    for (gi in d.itemsOfGroup(g.id)) {
                        add(RunRow.Ex("g:${gi.id}", d.exercise(gi.exerciseId)!!, gi.values()) { v -> vm.setGroupItemValues(gi.id, v) })
                    }
                } else {
                    add(RunRow.Ex("w:${it.id}", d.exercise(it.exerciseId)!!, it.values()) { v -> vm.setWorkoutItemValues(it.id, v) })
                }
            }
        }
        val keys = rows.filterIsInstance<RunRow.Ex>().map { it.key }
        var checked by remember(w.id) { mutableStateOf(vm.prefs.checked(w.id)) }
        val done = keys.count { it in checked }
        fun setChecked(n: Set<String>) { checked = n; vm.prefs.setChecked(w.id, n) }

        var menu by remember { mutableStateOf(false) }
        var clearing by remember { mutableStateOf(false) }
        var starsFor by remember { mutableStateOf<String?>(null) }
        var completing by remember { mutableStateOf(false) } // un doppio tocco non crea due voci nel diario

        ScreenColumn {
            ScreenHeader(
                w.name, onBack = onBack, showTimer = false,
                actions = { TkIconButton(TkIcons.More, "Altre azioni", { menu = true }) },
            )
            Column(Modifier.padding(horizontal = ScreenMargin), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("$done/${keys.size}", style = Tk.number, color = Pista.Text)
                    Spacer(Modifier.width(8.dp))
                    Text("ESERCIZI FATTI", style = Tk.label, color = Pista.TextDim)
                }
                Box(Modifier.fillMaxWidth().height(6.dp).clip(TkShapeSmall).background(Pista.Line)) {
                    if (keys.isNotEmpty()) Box(Modifier.fillMaxWidth(done / keys.size.toFloat()).fillMaxHeight().background(Pista.Lime))
                }
            }
            Spacer(Modifier.height(12.dp))
            if (rows.isEmpty()) {
                Box(Modifier.weight(1f)) { EmptyState("Allenamento vuoto", "Aggiungi un gruppo o un esercizio dalla scheda dell'allenamento.") }
            } else {
                LazyColumn(
                    Modifier.weight(1f),
                    contentPadding = PaddingValues(start = ScreenMargin, end = ScreenMargin, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(rows, key = { if (it is RunRow.Ex) it.key else (it as RunRow.Heading).key }) { r ->
                        when (r) {
                            is RunRow.Heading -> Text(r.name.caps(), style = Tk.label, color = Pista.TextDim, modifier = Modifier.padding(top = 6.dp))
                            is RunRow.Ex -> RunCard(
                                r, d, r.key in checked,
                                onToggle = { setChecked(if (r.key in checked) checked - r.key else checked + r.key) },
                                onEditExercise = { onEditExercise(r.exercise.id) },
                                onNotes = { vm.updateExerciseNotes(r.exercise.id, it) },
                            )
                        }
                    }
                }
            }
            Column(Modifier.fillMaxWidth().background(Pista.Bg).padding(horizontal = ScreenMargin).padding(top = 8.dp).navigationBarsPadding().padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RecoveryPanel()
                TkButton("Allenamento completato", {
                    completing = true
                    vm.completeWorkout(w, LocalDate.now().toString(), onError = { completing = false }) { id ->
                        setChecked(emptySet())
                        starsFor = id
                    }
                }, Modifier.fillMaxWidth(), icon = TkIcons.Check, enabled = !completing)
            }
        }
        if (menu) ActionSheet(
            "Allenamento",
            listOf(
                SheetAction("Togli tutte le spunte", TkIcons.Restore) { clearing = true },
                SheetAction("Modifica l'allenamento", TkIcons.Edit) { onEditWorkout(w.id) },
            ),
            onDismiss = { menu = false },
        )
        if (clearing) ConfirmDialog("Togliere le spunte?", "Tutte le spunte di questo allenamento vengono tolte.", "Togli", { setChecked(emptySet()); clearing = false }, { clearing = false })
        starsFor?.let { entryId ->
            StarsSheet(
                "Com'è andata?", "Allenamento salvato nel diario. Dai da 1 a 5 stelle (se vuoi).", null,
                onSelect = { n -> if (n != null) vm.setDiaryStars(entryId, n) },
                onDismiss = { starsFor = null; onFinished() },
            )
        }
    }
}

@Composable
private fun RunCard(r: RunRow.Ex, d: AppData, checked: Boolean, onToggle: () -> Unit, onEditExercise: () -> Unit, onNotes: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val ex = r.exercise
    // Un'unica copia dei valori per tutta la scheda: il peso in alto e il riquadro aperto non possono divergere.
    var v by remember { mutableStateOf(r.values) }
    val save = { n: Values -> v = n; r.save(n) }
    val unit = d.unitOf(ex)
    val equipment = d.equipmentById(ex.equipmentId)?.name
    val bodyweight = equipment?.equals("Corpo libero", ignoreCase = true) == true
    val summary = listOfNotNull(
        if (v.sets != null || v.reps != null) "${v.sets ?: "–"} × ${v.reps ?: "–"}" else null,
        equipment,
    ).joinToString(" · ")
    Column(
        Modifier.fillMaxWidth().clip(TkShape).background(Pista.Surface).padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.alpha(if (checked) 0.55f else 1f), verticalAlignment = Alignment.CenterVertically) {
            SquareCheck(checked, onToggle, (if (checked) "Fatto: " else "Da fare: ") + ex.name, dimmed = checked)
            Column(
                Modifier.weight(1f).clip(TkShape).clickable(role = Role.Button) { open = !open }.padding(horizontal = 6.dp, vertical = 4.dp),
            ) {
                Text(ex.name.caps(), style = Tk.name, color = Pista.Text)
                if (summary.isNotEmpty()) Text(summary, style = Tk.caption, color = Pista.TextDim)
            }
        }
        WeightStepper(
            v.weight, { save(v.copy(weight = it)) }, Modifier.alpha(if (checked) 0.55f else 1f).padding(start = 4.dp),
            name = "Peso di " + ex.name, prefix = if (bodyweight) "+" else "", showUnit = unit.id != KG.id, unit = unit,
        )
        if (open) {
            ValuesEditor(v, save, Modifier.padding(start = 4.dp, top = 6.dp), unit)
            ExerciseInfo(ex, onEditExercise)
        }
    }
}
