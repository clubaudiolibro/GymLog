package it.clubaudiolibro.gymlog.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import it.clubaudiolibro.gymlog.MainViewModel
import it.clubaudiolibro.gymlog.data.ExerciseInput
import it.clubaudiolibro.gymlog.data.ListKind
import it.clubaudiolibro.gymlog.domain.*
import it.clubaudiolibro.gymlog.ui.components.*
import it.clubaudiolibro.gymlog.ui.theme.*

private val EFFICACY = listOf("bassa" to "Bassa", "media" to "Media", "alta" to "Alta")

private val IdsSaver = listSaver<Set<String>, String>(save = { it.toList() }, restore = { it.toSet() })

/** Scheda di un esercizio, nuovo (id = null) o esistente. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExerciseEditScreen(vm: MainViewModel, id: String?, onClose: () -> Unit) = WithData(vm) { d ->
    val exercise = d.exercise(id)
    if (id != null && (exercise == null || exercise.deletedAt != null)) {
        ScreenColumn {
            ScreenHeader("Esercizio", onBack = onClose)
            EmptyState("Esercizio non trovato", "Forse è nel cestino.", action = { TkButton("Indietro", onClose, kind = BtnKind.Secondary) })
        }
        return@WithData
    }
    val initial = remember(id) {
        ExerciseInput(
            name = exercise?.name ?: "", muscleIds = if (exercise != null) d.musclesOf(exercise.id).map { it.id }.toSet() else emptySet(),
            equipmentId = exercise?.equipmentId, efficacy = exercise?.efficacy, description = exercise?.description ?: "",
            videoUrl = exercise?.videoUrl ?: "", notes = exercise?.notes ?: "",
        )
    }
    // rememberSaveable: il testo non ancora salvato resta anche ruotando il telefono o se Android chiude l'app in background
    var name by rememberSaveable(id) { mutableStateOf(initial.name) }
    var muscleIds by rememberSaveable(id, stateSaver = IdsSaver) { mutableStateOf(initial.muscleIds) }
    var equipmentId by rememberSaveable(id) { mutableStateOf(initial.equipmentId) }
    var efficacy by rememberSaveable(id) { mutableStateOf(initial.efficacy) }
    var description by rememberSaveable(id) { mutableStateOf(initial.description) }
    var videoUrl by rememberSaveable(id) { mutableStateOf(initial.videoUrl) }
    var notes by rememberSaveable(id) { mutableStateOf(initial.notes) }
    val current = ExerciseInput(name, muscleIds, equipmentId, efficacy, description, videoUrl, notes)
    var saving by remember { mutableStateOf(false) }
    val dirty = !saving && current != initial

    var askDiscard by remember { mutableStateOf(false) }
    var askTrash by remember { mutableStateOf(false) }
    var askDuplicate by remember { mutableStateOf(false) }
    var newListKind by remember { mutableStateOf<ListKind?>(null) }
    val uriHandler = LocalUriHandler.current
    val leave = { if (dirty) askDiscard = true else onClose() }
    BackHandler(onBack = leave)

    fun doSave() {
        saving = true
        vm.saveExercise(exercise, current.copy(videoUrl = Fmt.safeUrl(videoUrl) ?: ""), onError = { saving = false }, onDone = onClose)
    }

    fun trySave() {
        when {
            name.isBlank() -> vm.say("Scrivi il nome dell'esercizio.")
            videoUrl.isNotBlank() && Fmt.safeUrl(videoUrl) == null -> vm.say("Il link del video non è valido.")
            d.activeExercises().any { it.id != exercise?.id && it.name.trim().equals(name.trim(), ignoreCase = true) } -> askDuplicate = true
            else -> doSave()
        }
    }

    ScreenColumn {
        ScreenHeader(if (exercise == null) "Nuovo esercizio" else "Modifica esercizio", onBack = leave)
        Column(
            Modifier.weight(1f).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = ScreenMargin).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            if (exercise != null) {
                val (gs, ws) = d.usageOfExercise(exercise.id)
                val where = gs.map { "gruppo ${it.name}" } + ws.map { it.name }
                Text(
                    if (where.isEmpty()) "Non ancora usato in gruppi o allenamenti." else "Usato in: ${where.joinToString(", ")}.",
                    style = Tk.caption, color = Pista.TextDim,
                )
            }
            TkField(name, { name = it }, label = "Nome", placeholder = "Es. Panca piana")

            Column {
                Text("GRUPPI MUSCOLARI", style = Tk.label, color = Pista.TextDim, modifier = Modifier.padding(bottom = 8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (m in d.sortedMuscles()) {
                        TkChip(m.name, m.id in muscleIds, { muscleIds = if (m.id in muscleIds) muscleIds - m.id else muscleIds + m.id })
                    }
                    TkChip("Aggiungi", false, { newListKind = ListKind.Muscles }, icon = TkIcons.Plus)
                }
            }

            Column {
                Text("ATTREZZO", style = Tk.label, color = Pista.TextDim, modifier = Modifier.padding(bottom = 8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (q in d.sortedEquipment()) {
                        TkChip(q.name, equipmentId == q.id, { equipmentId = if (equipmentId == q.id) null else q.id })
                    }
                    TkChip("Aggiungi", false, { newListKind = ListKind.Equipment }, icon = TkIcons.Plus)
                }
            }

            Column {
                Text("EFFICACIA", style = Tk.label, color = Pista.TextDim, modifier = Modifier.padding(bottom = 2.dp))
                Text("Tocca di nuovo per togliere", style = Tk.caption, color = Pista.TextDim, modifier = Modifier.padding(bottom = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((value, label) in EFFICACY) TkChip(label, efficacy == value, { efficacy = if (efficacy == value) null else value }, Modifier.weight(1f))
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TkField(
                    videoUrl, { videoUrl = it }, label = "Video (facoltativo)", placeholder = "https://youtube.com/…",
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri,
                    capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.None,
                )
                val url = Fmt.safeUrl(videoUrl)
                if (url != null) TkButton("Apri il video", { uriHandler.openUri(url) }, kind = BtnKind.Secondary, icon = TkIcons.External, compact = true)
            }
            TkField(description, { description = it }, label = "Come si esegue", placeholder = "Posizione di partenza, movimento, respirazione…", singleLine = false, minLines = 4)
            TkField(notes, { notes = it }, label = "Errori da evitare", placeholder = "Es. dondolare con il busto, gomiti che si muovono…", singleLine = false, minLines = 3)

            TkButton(if (exercise == null) "Crea esercizio" else "Salva modifiche", ::trySave, Modifier.fillMaxWidth(), enabled = !saving)
            if (exercise != null) {
                TkButton("Sposta nel cestino", { askTrash = true }, Modifier.fillMaxWidth(), kind = BtnKind.Danger, icon = TkIcons.Trash)
            }
        }
    }

    if (askDiscard) {
        ConfirmDialog("Uscire senza salvare?", "Le modifiche fatte finora andranno perse.", "Esci", { askDiscard = false; onClose() }, { askDiscard = false }, danger = true, dismissLabel = "Resta")
    }
    if (askDuplicate) {
        ConfirmDialog("Nome già usato", "Esiste già un esercizio con questo nome. Salvare comunque?", "Salva", { askDuplicate = false; doSave() }, { askDuplicate = false })
    }
    if (askTrash && exercise != null) {
        ConfirmDialog(
            "Spostare nel cestino?",
            "«${exercise.name}» sparirà da elenchi, gruppi e allenamenti. Potrai ripristinarlo dal cestino con tutti i suoi valori.",
            "Sposta nel cestino", { askTrash = false; saving = true; vm.trashExercise(exercise, onError = { saving = false }, onDone = onClose) }, { askTrash = false }, danger = true,
        )
    }
    newListKind?.let { kind ->
        PromptDialog(
            if (kind == ListKind.Muscles) "Nuovo gruppo muscolare" else "Nuovo attrezzo",
            onConfirm = { n ->
                newListKind = null
                val existing = if (kind == ListKind.Muscles) d.muscles.firstOrNull { it.name.equals(n, true) }?.id else d.equipment.firstOrNull { it.name.equals(n, true) }?.id
                if (existing != null) {
                    if (kind == ListKind.Muscles) muscleIds = muscleIds + existing else equipmentId = existing
                } else {
                    vm.addListItem(kind, n) { newId -> if (kind == ListKind.Muscles) muscleIds = muscleIds + newId else equipmentId = newId }
                }
            },
            onDismiss = { newListKind = null },
            placeholder = if (kind == ListKind.Muscles) "Es. Avambracci" else "Es. Cavi", confirmLabel = "Aggiungi",
        )
    }
}
