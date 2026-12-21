package it.clubaudiolibro.gymlog.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.clubaudiolibro.gymlog.data.Exercise
import it.clubaudiolibro.gymlog.data.Values
import it.clubaudiolibro.gymlog.domain.Fmt
import it.clubaudiolibro.gymlog.ui.theme.*

/** Numero intero piccolo (serie, ripetizioni): salva a ogni modifica valida. */
@Composable
fun NumField(label: String, value: Int?, onChange: (Int?) -> Unit, modifier: Modifier = Modifier) {
    var text by remember { mutableStateOf(value?.toString() ?: "") }
    Column(modifier) {
        Text(label.caps(), style = Tk.label.copy(fontSize = 12.sp), color = Pista.TextDim, modifier = Modifier.padding(bottom = 4.dp))
        BasicTextField(
            value = text,
            onValueChange = { raw ->
                val t = raw.filter { it.isDigit() }.take(3)
                text = t
                onChange(t.toIntOrNull())
            },
            singleLine = true,
            textStyle = Tk.weight.copy(color = Pista.Text, textAlign = TextAlign.Center),
            cursorBrush = SolidColor(Pista.Lime),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.semantics { contentDescription = label },
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxWidth().height(48.dp).clip(TkShape).background(Pista.Bg).border(1.dp, Pista.LineStrong, TkShape),
                    contentAlignment = Alignment.Center,
                ) { inner() }
            },
        )
    }
}

private const val STEP = 2.5

/** Peso con − e + (2,5 kg); toccando il numero si scrive il valore esatto. */
@Composable
fun WeightStepper(value: Double?, onChange: (Double?) -> Unit, modifier: Modifier = Modifier, name: String = "Peso", prefix: String = "") {
    var editing by remember { mutableStateOf(false) }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        StepButton(TkIcons.Minus, "Meno 2,5 kg, $name", enabled = value != null && value > 0) { onChange(((value ?: 0.0) - STEP).coerceAtLeast(0.0)) }
        Box(
            Modifier.weight(1f).heightIn(min = 48.dp).clickable(role = Role.Button) { editing = true }
                .semantics { contentDescription = "$name: " + (if (value == null) "non impostato" else Fmt.kg(value) + " chilogrammi") + ". Tocca per cambiare" },
            contentAlignment = Alignment.Center,
        ) {
            Text(if (value == null) "–" else prefix + Fmt.kg(value), style = Tk.weight, color = Pista.Text, maxLines = 1)
        }
        StepButton(TkIcons.Plus, "Più 2,5 kg, $name", enabled = (value ?: 0.0) < 9999) { onChange(((value ?: 0.0) + STEP).coerceAtMost(9999.0)) }
    }
    if (editing) {
        PromptDialog(
            "Peso (kg)", label = name, initial = Fmt.kg(value), keyboardType = KeyboardType.Decimal, confirmLabel = "Salva",
            validate = { if (it.isBlank() || Fmt.parseKg(it) != null) null else "Scrivi un numero, per esempio 22,5." },
            onConfirm = { onChange(Fmt.parseKg(it)); editing = false },
            onDismiss = { editing = false },
        )
    }
}

@Composable
private fun StepButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(TkShape).background(Pista.Line).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { TkIcon(icon, tint = if (enabled) Pista.Text else Pista.TextDim, size = 22.dp) }
}

/** Serie, ripetizioni, peso e riscaldamento facoltativo. Ogni modifica valida si salva subito. */
@Composable
fun ValuesEditor(initial: Values, onChange: (Values) -> Unit, modifier: Modifier = Modifier) {
    var v by remember { mutableStateOf(initial) }
    var wuOpen by remember { mutableStateOf(initial.wuSets != null || initial.wuReps != null || initial.wuWeight != null) }
    val update = { n: Values -> v = n; onChange(n) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            NumField("Serie", v.sets, { update(v.copy(sets = it)) }, Modifier.width(64.dp))
            NumField("Rip.", v.reps, { update(v.copy(reps = it)) }, Modifier.width(64.dp))
            Column(Modifier.weight(1f)) {
                Text("PESO KG", style = Tk.label.copy(fontSize = 12.sp), color = Pista.TextDim, modifier = Modifier.padding(bottom = 4.dp, start = 4.dp))
                WeightStepper(v.weight, { update(v.copy(weight = it)) })
            }
        }
        if (!wuOpen) {
            Row(
                Modifier.clip(TkShape).clickable(role = Role.Button) { wuOpen = true }.heightIn(min = 44.dp).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TkIcon(TkIcons.Plus, tint = Pista.Lime, size = 18.dp)
                Spacer(Modifier.width(6.dp))
                Text("RISCALDAMENTO", style = Tk.label, color = Pista.Lime)
            }
        } else {
            Column(Modifier.fillMaxWidth().clip(TkShape).background(Pista.Bg).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("RISCALDAMENTO", style = Tk.label, color = Pista.TextDim, modifier = Modifier.weight(1f))
                    Text(
                        "TOGLI", style = Tk.label, color = Pista.TextDim,
                        modifier = Modifier.clip(TkShape).clickable(role = Role.Button) {
                            update(v.copy(wuSets = null, wuReps = null, wuWeight = null)); wuOpen = false
                        }.heightIn(min = 44.dp).padding(horizontal = 8.dp).wrapContentHeight(Alignment.CenterVertically),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                    NumField("Serie", v.wuSets, { update(v.copy(wuSets = it)) }, Modifier.width(64.dp))
                    NumField("Rip.", v.wuReps, { update(v.copy(wuReps = it)) }, Modifier.width(64.dp))
                    Column(Modifier.weight(1f)) {
                        Text("PESO KG", style = Tk.label.copy(fontSize = 12.sp), color = Pista.TextDim, modifier = Modifier.padding(bottom = 4.dp, start = 4.dp))
                        WeightStepper(v.wuWeight, { update(v.copy(wuWeight = it)) }, name = "Peso riscaldamento")
                    }
                }
            }
        }
    }
}

/** «Istruzioni»: come si esegue, errori da evitare, video. Non compare se l'esercizio non ha niente di tutto questo. */
@Composable
fun ExerciseInfo(exercise: Exercise, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    val how = exercise.description?.trim().orEmpty()
    val mistakes = exercise.notes?.trim().orEmpty()
    val url = Fmt.safeUrl(exercise.videoUrl)
    if (how.isEmpty() && mistakes.isEmpty() && url == null) return
    var open by remember { mutableStateOf(false) }
    val uri = LocalUriHandler.current
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clip(TkShape).clickable(role = Role.Button) { open = !open }.heightIn(min = 44.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TkIcon(if (open) TkIcons.ChevronDown else TkIcons.ChevronRight, tint = Pista.TextDim, size = 20.dp)
            Text("ISTRUZIONI", style = Tk.label, color = Pista.TextDim)
            if (url != null) TkIcon(TkIcons.External, tint = Pista.TextDim, size = 16.dp)
        }
        if (open) {
            Column(Modifier.padding(start = 4.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (how.isNotEmpty()) {
                    Text("COME SI ESEGUE", style = Tk.label, color = Pista.TextDim)
                    Text(how, style = Tk.body, color = Pista.Text)
                }
                if (mistakes.isNotEmpty()) {
                    Text("ERRORI DA EVITARE", style = Tk.label, color = Pista.Amber)
                    Text(mistakes, style = Tk.body, color = Pista.Text)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (url != null) TkButton("Video", { uri.openUri(url) }, kind = BtnKind.Secondary, icon = TkIcons.External, compact = true)
                    TkButton("Modifica", onEdit, kind = BtnKind.Secondary, icon = TkIcons.Edit, compact = true)
                }
            }
        }
    }
}

/** Scheda di un esercizio con i suoi valori (dentro un gruppo o un allenamento). */
@Composable
fun ExerciseValuesCard(
    exercise: Exercise,
    values: Values,
    onValues: (Values) -> Unit,
    onEditExercise: () -> Unit,
    modifier: Modifier = Modifier,
    handle: (@Composable () -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    removeLabel: String = "Togli",
    color: androidx.compose.ui.graphics.Color = Pista.Surface,
) {
    Column(modifier.fillMaxWidth().clip(TkShape).background(color).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            handle?.invoke()
            Text(exercise.name.caps(), style = Tk.name, color = Pista.Text, modifier = Modifier.weight(1f).padding(start = if (handle != null) 4.dp else 0.dp))
            if (onRemove != null) TkIconButton(TkIcons.Close, removeLabel, onRemove, tint = Pista.TextDim)
        }
        ValuesEditor(values, onValues)
        ExerciseInfo(exercise, onEditExercise)
    }
}

/** Maniglia per trascinare. */
@Composable
fun DragHandle(modifier: Modifier, description: String) {
    Box(modifier.size(48.dp).semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        TkIcon(TkIcons.Grip, tint = Pista.TextDim)
    }
}
