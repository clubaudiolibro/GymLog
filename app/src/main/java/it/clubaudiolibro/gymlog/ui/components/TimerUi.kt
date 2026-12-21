package it.clubaudiolibro.gymlog.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import it.clubaudiolibro.gymlog.data.DEFAULT_TIMER_PRESETS
import it.clubaudiolibro.gymlog.domain.Fmt
import it.clubaudiolibro.gymlog.timer.RestTimer
import it.clubaudiolibro.gymlog.timer.TimerState
import it.clubaudiolibro.gymlog.ui.theme.*
import kotlinx.coroutines.delay

/** Tutto ciò che serve alle schermate per usare il timer di riposo. */
class TimerActions(
    val timer: RestTimer,
    val presets: List<Int>,
    val openSheet: () -> Unit,
    val start: (Int) -> Unit,
    val add: (Int) -> Unit,
    val stop: () -> Unit,
    val savePresets: (List<Int>) -> Unit,
)

val LocalTimerActions = compositionLocalOf<TimerActions?> { null }

/** Secondi che mancano, aggiornati UNA volta al secondo e solo mentre la schermata è visibile. */
class TimerView(val state: TimerState, val seconds: Int)

@Composable
fun rememberTimerView(timer: RestTimer): TimerView {
    val st by timer.state.collectAsStateWithLifecycle()
    var secs by remember { mutableIntStateOf(((timer.remainingMs(st) + 999) / 1000).toInt()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(st) {
        secs = ((timer.remainingMs(st) + 999) / 1000).toInt()
        if (st.running) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    val rem = timer.remainingMs(st)
                    secs = ((rem + 999) / 1000).toInt()
                    if (rem <= 0) { timer.finishIfDue(); break }
                    delay((rem - 1) % 1000 + 1) // fino al prossimo secondo intero
                }
            }
        }
    }
    return TimerView(st, secs)
}

/** Pulsante del timer di riposo (lime, in alto a destra di ogni schermata): mostra il tempo che manca. */
@Composable
fun TimerButton(modifier: Modifier = Modifier) {
    val actions = LocalTimerActions.current
    val view = actions?.let { rememberTimerView(it.timer) }
    val running = view?.state?.running == true
    val finished = view?.state?.finished == true
    val label = when {
        running -> Fmt.time(view!!.seconds)
        finished -> "FINE"
        else -> null
    }
    Row(
        modifier.heightIn(min = 48.dp).widthIn(min = 48.dp).clip(TkShape).background(Pista.Lime)
            .clickable(role = Role.Button) { actions?.openSheet?.invoke() }
            .semantics { contentDescription = if (running) "Timer di riposo: mancano ${Fmt.time(view!!.seconds)}" else "Timer di riposo" }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        TkIcon(TkIcons.Timer, tint = Pista.OnLime)
        if (label != null) {
            Spacer(Modifier.width(8.dp))
            Text(label, style = Tk.weight, color = Pista.OnLime, maxLines = 1)
        }
    }
}

private const val TACCHE = 20

/** Barra a 20 tacche che si svuota. */
@Composable
fun TimerTacche(fraction: Float, modifier: Modifier = Modifier) {
    val filled = Math.ceil((fraction * TACCHE).toDouble()).toInt().coerceIn(0, TACCHE)
    Row(modifier.fillMaxWidth().height(14.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        for (i in 0 until TACCHE) {
            Box(Modifier.weight(1f).fillMaxHeight().clip(androidx.compose.foundation.shape.RoundedCornerShape(2.dp)).background(if (i < filled) Pista.Lime else Pista.Line))
        }
    }
}

/**
 * Riquadro RECUPERO: tempo grande, tacche, preset (+30). Se il timer non corre mostra 0:00 in grigio.
 * Usato nella schermata di esecuzione e nel foglio del timer.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecoveryPanel(modifier: Modifier = Modifier) {
    val actions = LocalTimerActions.current ?: return
    val view = rememberTimerView(actions.timer)
    val st = view.state
    val totalSec = (st.totalMs / 1000).toInt()
    val fraction = if (st.running && st.totalMs > 0) (view.seconds * 1000f / st.totalMs).coerceIn(0f, 1f) else 0f
    Column(
        modifier.fillMaxWidth().clip(TkShape).background(Pista.Surface).border(1.dp, Pista.Line, TkShape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (st.finished) "RECUPERO FINITO" else "RECUPERO", style = Tk.label.copy(fontSize = 16.sp), color = Pista.TextDim, modifier = Modifier.weight(1f))
            Text(
                Fmt.time(if (st.running) view.seconds else 0), style = Tk.timer,
                color = if (st.running) Pista.Lime else Pista.TextDim,
                modifier = Modifier.semantics { contentDescription = if (st.running) "Mancano ${Fmt.time(view.seconds)}" else "Timer fermo" },
            )
        }
        TimerTacche(fraction)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 4) {
            for (p in actions.presets) {
                val selected = st.running && totalSec == p
                PresetButton(p.toString(), selected, "$p secondi", Modifier.weight(1f)) { actions.start(p) }
            }
            PresetButton("+30", false, "Aggiungi 30 secondi", Modifier.weight(1f)) { actions.add(30) }
        }
    }
}

@Composable
private fun PresetButton(text: String, selected: Boolean, description: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 48.dp).widthIn(min = 64.dp).clip(TkShape)
            .background(if (selected) Pista.Lime else Color0)
            .border(1.dp, if (selected) Pista.Lime else Pista.LineStrong, TkShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Text(text, style = Tk.weight.copy(fontSize = 20.sp), color = if (selected) Pista.OnLime else Pista.Text, maxLines = 1) }
}

private val Color0 = androidx.compose.ui.graphics.Color.Transparent

/** Foglio del timer: raggiungibile da ogni schermata con un tocco sul pulsante lime; un altro tocco sul preset e parte. */
@Composable
fun TimerSheet(onDismiss: () -> Unit) {
    val actions = LocalTimerActions.current ?: return
    val view = rememberTimerView(actions.timer)
    var editing by remember { mutableStateOf(false) }
    TkSheet(
        onDismiss = {
            // chiuso dopo la fine: si torna all'icona
            if (actions.timer.state.value.finished) actions.stop()
            onDismiss()
        },
    ) { _ ->
        SheetTitle("Timer di riposo")
        RecoveryPanel()
        if (view.state.running) TkButton("Ferma", actions.stop, Modifier.fillMaxWidth(), kind = BtnKind.Danger, compact = true)
        if (editing) {
            PresetEditor(actions.presets, actions.savePresets)
            TkButton("Fatto", { editing = false }, Modifier.fillMaxWidth(), kind = BtnKind.Secondary, compact = true)
        } else {
            TkButton("Modifica preset", { editing = true }, Modifier.fillMaxWidth(), kind = BtnKind.Secondary, icon = TkIcons.Edit, compact = true)
        }
    }
}

/** Legge un tempo scritto come "75", "1:15" o "1.15" (secondi). */
fun parseTimeInput(raw: String): Int? {
    val s = raw.trim().replace(" ", "").replace('.', ':')
    Regex("^(\\d{1,2}):(\\d{1,2})$").matchEntire(s)?.let { return it.groupValues[1].toInt() * 60 + it.groupValues[2].toInt() }
    return Regex("^\\d{1,4}$").matchEntire(s)?.value?.toInt()
}

/** Preset del timer: aggiungere, cambiare, togliere (ne serve almeno uno). */
@Composable
fun PresetEditor(presets: List<Int>, onSave: (List<Int>) -> Unit, modifier: Modifier = Modifier) {
    var adding by remember { mutableStateOf(false) }
    var changing by remember { mutableStateOf<Int?>(null) }
    val validate: (String) -> String? = { raw ->
        val s = parseTimeInput(raw)
        if (s == null || s !in 1..3600) "Tempo non valido: scrivi per esempio 75 oppure 1:15 (massimo 60 minuti)." else null
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (p in presets) {
            ListRow(
                Fmt.presetLabel(p), subtitle = "$p secondi",
                trailing = {
                    Row {
                        TkIconButton(TkIcons.Edit, "Cambia il preset ${Fmt.presetLabel(p)}", { changing = p })
                        TkIconButton(TkIcons.Trash, "Elimina il preset ${Fmt.presetLabel(p)}", { if (presets.size > 1) onSave(presets - p) }, tint = Pista.Danger, enabled = presets.size > 1)
                    }
                },
            )
        }
        TkButton("Aggiungi preset", { adding = true }, Modifier.fillMaxWidth(), kind = BtnKind.Secondary, icon = TkIcons.Plus, compact = true)
    }
    if (adding) {
        PromptDialog(
            "Nuovo preset", label = "Secondi (es. 75) oppure minuti:secondi (es. 1:15)", placeholder = "1:15", confirmLabel = "Aggiungi",
            keyboardType = KeyboardType.Number, validate = validate, onDismiss = { adding = false },
            onConfirm = { onSave((presets + parseTimeInput(it)!!).distinct().sorted()); adding = false },
        )
    }
    changing?.let { old ->
        PromptDialog(
            "Cambia preset", label = "Secondi o minuti:secondi", initial = old.toString(), confirmLabel = "Salva",
            keyboardType = KeyboardType.Number, validate = validate, onDismiss = { changing = null },
            onConfirm = { onSave((presets - old + parseTimeInput(it)!!).distinct().sorted()); changing = null },
        )
    }
}

val FallbackPresets = DEFAULT_TIMER_PRESETS
