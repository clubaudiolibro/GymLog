package it.clubaudiolibro.gymlog.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import it.clubaudiolibro.gymlog.MainViewModel
import it.clubaudiolibro.gymlog.data.Measurement
import it.clubaudiolibro.gymlog.domain.*
import it.clubaudiolibro.gymlog.ui.components.*
import it.clubaudiolibro.gymlog.ui.theme.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Legge un peso scritto a mano: null se vuoto/non valido o fuori da 20–400 kg; un decimale. */
fun parseWeight(raw: String): Double? {
    val s = raw.trim().replace(',', '.')
    if (!Regex("^\\d{1,3}(\\.\\d{1,2})?$").matches(s)) return null
    val n = Math.round(s.toDouble() * 10) / 10.0
    return n.takeIf { it in WEIGHT_MIN..WEIGHT_MAX }
}

/** Peso corporeo: una pesata al giorno, grafico della media settimanale, storico. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeightScreen(vm: MainViewModel, onBack: () -> Unit) {
    WithData(vm) { d ->
        val today = rememberToday()
        var chosenDay by rememberSaveable { mutableStateOf<String?>(null) } // null = oggi
        val day = chosenDay ?: today.toString()
        val existing = d.measurements.firstOrNull { it.day == day }
        var text by remember(day, existing?.id) { mutableStateOf(existing?.weight?.let { Fmt.kg(it) } ?: "") }
        var error by remember { mutableStateOf<String?>(null) }
        var picking by remember { mutableStateOf(false) }
        var deleting by remember { mutableStateOf<Measurement?>(null) }
        var showAll by remember { mutableStateOf(false) }
        val all = d.measurementsSorted()
        val shown = if (showAll) all else all.take(15)

        ScreenColumn {
            ScreenHeader("Peso corporeo", onBack = onBack)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ScreenMargin).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.fillMaxWidth().clip(TkShape).background(Pista.Surface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("NUOVA PESATA", style = Tk.label, color = Pista.TextDim)
                    TkButton(Fmt.date(day), { picking = true }, Modifier.fillMaxWidth(), kind = BtnKind.Secondary, icon = TkIcons.Calendar, compact = true)
                    if (existing != null) Text("Per questo giorno c'è già un peso: stai modificando quello.", style = Tk.caption, color = Pista.TextDim)
                    TkField(text, { text = it; error = null }, label = "Peso (kg)", placeholder = "kg", keyboardType = KeyboardType.Decimal, error = error != null)
                    if (error != null) Text(error!!, style = Tk.caption, color = Pista.Danger)
                    Text("Pesati sempre nelle stesse condizioni (per esempio al mattino, a digiuno): conta la tendenza, non il singolo valore.", style = Tk.caption, color = Pista.TextDim)
                    TkButton("Salva peso", {
                        val v = parseWeight(text)
                        if (v == null) error = "Peso: scrivi un numero tra ${WEIGHT_MIN.toInt()} e ${WEIGHT_MAX.toInt()} (kg)."
                        else vm.saveMeasurement(day, v)
                    }, Modifier.fillMaxWidth(), icon = TkIcons.Check)
                }

                Chart(d.measurements)

                if (all.isNotEmpty()) {
                    SectionLabel("Storico", Modifier.padding(top = 8.dp, bottom = 0.dp))
                    for (m in shown) {
                        ListRow(
                            Fmt.date(m.day), subtitle = Fmt.kg(m.weight) + " kg", onClick = { chosenDay = m.day },
                            trailing = { TkIconButton(TkIcons.Trash, "Elimina il peso del ${Fmt.date(m.day)}", { deleting = m }, tint = Pista.TextDim) },
                        )
                    }
                    if (all.size > 15 && !showAll) TkButton("Mostra tutte (${all.size})", { showAll = true }, Modifier.fillMaxWidth(), kind = BtnKind.Secondary, compact = true)
                }
            }
        }

        if (picking) {
            val todayMs = today.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
            val state = rememberDatePickerState(
                initialSelectedDateMillis = LocalDate.parse(day).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
                selectableDates = object : SelectableDates { override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayMs },
            )
            DatePickerDialog(
                onDismissRequest = { picking = false },
                confirmButton = {
                    TkButton("OK", {
                        state.selectedDateMillis?.let { chosenDay = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString() }
                        picking = false
                    }, compact = true, modifier = Modifier.padding(end = 8.dp, bottom = 8.dp))
                },
                dismissButton = { TkButton("Annulla", { picking = false }, kind = BtnKind.Secondary, compact = true, modifier = Modifier.padding(bottom = 8.dp)) },
            ) { DatePicker(state) }
        }
        deleting?.let { m ->
            ConfirmDialog("Eliminare questo peso?", "${Fmt.date(m.day)}: ${Fmt.kg(m.weight)} kg.", "Elimina", { vm.deleteMeasurement(m); deleting = null }, { deleting = null }, danger = true)
        }
    }
}

/** Grafico semplice: la media di ogni settimana (lunedì–domenica); si tocca un punto per leggerlo. */
@Composable
private fun Chart(measurements: List<Measurement>) {
    val pts = remember(measurements) { weeklySeries(measurements) }
    var selected by remember { mutableIntStateOf(-1) }
    Column(Modifier.fillMaxWidth().clip(TkShape).background(Pista.Surface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("ANDAMENTO", style = Tk.label, color = Pista.TextDim)
        if (pts.size < 2) {
            Text(if (pts.isEmpty()) "Nessun peso inserito." else "Servono pesate in almeno due settimane diverse per vedere l'andamento.", style = Tk.body, color = Pista.TextDim)
            if (pts.size == 1) Text(readout(pts[0]), style = Tk.bodyMedium, color = Pista.Text)
            return@Column
        }
        val sel = if (selected in pts.indices) selected else pts.lastIndex
        val min = pts.minOf { it.average }
        val max = pts.maxOf { it.average }
        val pad = ((max - min) * 0.15).coerceAtLeast(0.5)
        val lo = min - pad
        val hi = max + pad
        val lime = Pista.Lime
        val line = Pista.Line
        Canvas(
            Modifier.fillMaxWidth().height(160.dp)
                .semantics { contentDescription = "Grafico dell'andamento del peso, media settimanale. " + readout(pts[sel]) }
                .pointerInput(pts) {
                    detectTapGestures { o ->
                        val step = size.width / (pts.size - 1).toFloat()
                        selected = (o.x / step).let { Math.round(it) }.coerceIn(0, pts.lastIndex)
                    }
                },
        ) {
            fun x(i: Int) = size.width * i / (pts.size - 1)
            fun y(v: Double) = (size.height * (1 - (v - lo) / (hi - lo))).toFloat()
            for (g in 0..2) drawLine(line, Offset(0f, size.height * g / 2f), Offset(size.width, size.height * g / 2f), strokeWidth = 1.dp.toPx())
            val path = Path()
            pts.forEachIndexed { i, p -> if (i == 0) path.moveTo(x(i), y(p.average)) else path.lineTo(x(i), y(p.average)) }
            drawPath(path, lime, style = Stroke(width = 2.5.dp.toPx()))
            pts.forEachIndexed { i, p -> drawCircle(lime, if (i == sel) 7.dp.toPx() else 3.5.dp.toPx(), Offset(x(i), y(p.average))) }
        }
        Text(readout(pts[sel]), style = Tk.bodyMedium, color = Pista.Text)
        val a = pts.first(); val b = pts.last()
        val diff = Math.round((b.average - a.average) * 10) / 10.0
        val sign = if (diff > 0) "+" else if (diff < 0) "−" else ""
        Text(
            "Da ${Fmt.decimal1(a.average)} kg (${Fmt.date(a.mondayIso)}) a ${Fmt.decimal1(b.average)} kg (${Fmt.date(b.mondayIso)}): $sign${Fmt.decimal1(Math.abs(diff))} kg. Il grafico mostra la media di ogni settimana.",
            style = Tk.caption, color = Pista.TextDim,
        )
    }
}

private fun readout(p: WeekPoint) = "Settimana dal ${Fmt.date(p.mondayIso)} · ${Fmt.decimal1(p.average)} kg · media di ${p.count} " + if (p.count == 1) "pesata" else "pesate"
