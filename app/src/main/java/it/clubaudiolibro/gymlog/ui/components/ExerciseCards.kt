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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.clubaudiolibro.gymlog.data.Exercise
import it.clubaudiolibro.gymlog.data.KG
import it.clubaudiolibro.gymlog.data.Values
import it.clubaudiolibro.gymlog.data.WeightUnit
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

/**
 * Peso con − e + (il passo è quello dell'unità, 2,5 per i kg); toccando il numero si scrive il valore esatto.
 * Con `onUnit` anche la sigla dell'unità si può toccare, per cambiarla.
 */
@Composable
fun WeightStepper(
    value: Double?, onChange: (Double?) -> Unit, modifier: Modifier = Modifier, name: String = "Peso", prefix: String = "",
    buttonSize: Dp = 48.dp, style: TextStyle = Tk.weight, showUnit: Boolean = false, unit: WeightUnit = KG, onUnit: (() -> Unit)? = null,
) {
    var editing by remember { mutableStateOf(false) }
    val step = Fmt.kg(unit.step) + " " + unit.symbol
    val unitSize = style.fontSize * 0.6f
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        StepButton(TkIcons.Minus, "Meno $step, $name", enabled = value != null && value > 0, size = buttonSize) { onChange(((value ?: 0.0) - unit.step).coerceAtLeast(0.0)) }
        Row(
            Modifier.weight(1f).heightIn(min = buttonSize).clickable(role = Role.Button) { editing = true }
                .semantics { contentDescription = "$name: " + (if (value == null) "non impostato" else Fmt.kg(value) + " " + unit.name.lowercase()) + ". Tocca per cambiare" },
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
        ) {
            if (value == null) Text("–", style = style, color = Pista.Text, maxLines = 1)
            else Text(
                buildAnnotatedString {
                    append(prefix + Fmt.kg(value))
                    if (showUnit && onUnit == null) withStyle(SpanStyle(color = Pista.TextDim, fontSize = unitSize)) { append(" " + unit.symbol) }
                },
                style = style, color = Pista.Text, maxLines = 1,
            )
            if (onUnit != null) {
                Row(
                    Modifier.height(buttonSize).clickable(role = Role.Button, onClick = onUnit).padding(horizontal = 5.dp)
                        .semantics { contentDescription = "Unità di misura: ${unit.name}. Tocca per cambiare" },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(unit.symbol, style = style.copy(fontSize = unitSize), color = Pista.TextDim, maxLines = 1)
                    TkIcon(TkIcons.ChevronDown, tint = Pista.TextDim, size = 12.dp)
                }
            }
        }
        StepButton(TkIcons.Plus, "Più $step, $name", enabled = (value ?: 0.0) < 9999, size = buttonSize) { onChange(((value ?: 0.0) + unit.step).coerceAtMost(9999.0)) }
    }
    if (editing) {
        PromptDialog(
            "Peso (${unit.symbol})", label = name, initial = Fmt.kg(value), keyboardType = KeyboardType.Decimal, confirmLabel = "Salva",
            validate = { if (it.isBlank() || Fmt.parseKg(it) != null) null else "Scrivi un numero, per esempio ${if (unit.id == KG.id) "22,5" else "7"}." },
            onConfirm = { onChange(Fmt.parseKg(it)); editing = false },
            onDismiss = { editing = false },
        )
    }
}

@Composable
private fun StepButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, enabled: Boolean, size: Dp = 48.dp, onClick: () -> Unit) {
    Box(
        Modifier.size(size).clip(TkShape).background(Pista.Line).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { TkIcon(icon, tint = if (enabled) Pista.Text else Pista.TextDim, size = if (size < 48.dp) 20.dp else 22.dp) }
}

/**
 * Serie, ripetizioni, peso e riscaldamento facoltativo. Ogni modifica valida si salva subito.
 * I valori li tiene chi lo usa: così non può risalvare un peso vecchio cambiato altrove nella stessa scheda.
 */
@Composable
fun ValuesEditor(v: Values, onChange: (Values) -> Unit, modifier: Modifier = Modifier, unit: WeightUnit = KG) {
    var wuOpen by remember { mutableStateOf(v.wuSets != null || v.wuReps != null || v.wuWeight != null) }
    val update = onChange
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            NumField("Serie", v.sets, { update(v.copy(sets = it)) }, Modifier.width(64.dp))
            NumField("Rip.", v.reps, { update(v.copy(reps = it)) }, Modifier.width(64.dp))
            Column(Modifier.weight(1f)) {
                Text("PESO " + unit.symbol.caps(), style = Tk.label.copy(fontSize = 12.sp), color = Pista.TextDim, modifier = Modifier.padding(bottom = 4.dp, start = 4.dp))
                WeightStepper(v.weight, { update(v.copy(weight = it)) }, unit = unit)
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
                        Text("PESO " + unit.symbol.caps(), style = Tk.label.copy(fontSize = 12.sp), color = Pista.TextDim, modifier = Modifier.padding(bottom = 4.dp, start = 4.dp))
                        WeightStepper(v.wuWeight, { update(v.copy(wuWeight = it)) }, name = "Peso riscaldamento", unit = unit)
                    }
                }
            }
        }
    }
}

/** «Istruzioni»: come si esegue, errori da evitare, video. Non compare se l'esercizio non ha niente di tutto questo. */
@Composable
fun ExerciseInfo(exercise: Exercise, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    if (!exercise.hasInfo()) return
    val url = Fmt.safeUrl(exercise.videoUrl)
    var open by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clip(TkShape).clickable(role = Role.Button) { open = !open }.heightIn(min = 44.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TkIcon(if (open) TkIcons.ChevronDown else TkIcons.ChevronRight, tint = Pista.TextDim, size = 20.dp)
            Text("ISTRUZIONI", style = Tk.label, color = Pista.TextDim)
            if (url != null) TkIcon(TkIcons.External, tint = Pista.TextDim, size = 16.dp)
        }
        if (open) ExerciseInfoBody(exercise, onEdit)
    }
}

private fun Exercise.hasInfo() = !description.isNullOrBlank() || !notes.isNullOrBlank() || Fmt.safeUrl(videoUrl) != null

/** Il contenuto delle istruzioni: come si esegue, errori, pulsanti Video e Modifica. */
@Composable
private fun ExerciseInfoBody(exercise: Exercise, onEdit: () -> Unit) {
    val how = exercise.description?.trim().orEmpty()
    val mistakes = exercise.notes?.trim().orEmpty()
    val url = Fmt.safeUrl(exercise.videoUrl)
    val uri = LocalUriHandler.current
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

/** Casella numerica compatta senza etichetta visibile (l'etichetta resta per TalkBack). */
@Composable
private fun CompactNum(label: String, value: Int?, onChange: (Int?) -> Unit, width: Dp, height: Dp, fontSize: androidx.compose.ui.unit.TextUnit) {
    var text by remember { mutableStateOf(value?.toString() ?: "") }
    BasicTextField(
        value = text,
        onValueChange = { raw ->
            val t = raw.filter { it.isDigit() }.take(3)
            text = t
            onChange(t.toIntOrNull())
        },
        singleLine = true,
        textStyle = Tk.weight.copy(color = Pista.Text, textAlign = TextAlign.Center, fontSize = fontSize),
        cursorBrush = SolidColor(Pista.Lime),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.semantics { contentDescription = label },
        decorationBox = { inner ->
            Box(
                Modifier.width(width).height(height).clip(TkShape).background(Pista.Bg).border(1.dp, Pista.LineStrong, TkShape),
                contentAlignment = Alignment.Center,
            ) { inner() }
        },
    )
}

/** Una riga «3 × 30   − 11 kg +». */
@Composable
private fun CompactValuesRow(
    sets: Int?, reps: Int?, weight: Double?,
    onSets: (Int?) -> Unit, onReps: (Int?) -> Unit, onWeight: (Double?) -> Unit,
    modifier: Modifier = Modifier, height: Dp = 44.dp, warmup: Boolean = false, unit: WeightUnit = KG, onUnit: (() -> Unit)? = null,
) {
    val fs = if (height < 44.dp) 18.sp else 22.sp
    val boxW = if (height < 44.dp) 40.dp else 46.dp
    val pre = if (warmup) "riscaldamento" else ""
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        CompactNum("Serie $pre".trim(), sets, onSets, boxW, height, fs)
        Text("×", style = Tk.label.copy(fontSize = 16.sp), color = Pista.TextDim, modifier = Modifier.padding(horizontal = 5.dp))
        CompactNum("Ripetizioni $pre".trim(), reps, onReps, boxW, height, fs)
        Spacer(Modifier.width(10.dp))
        WeightStepper(
            weight, onWeight, Modifier.weight(1f, fill = false).widthIn(max = height * 2 + 100.dp),
            name = if (warmup) "Peso riscaldamento" else "Peso", buttonSize = height, style = Tk.weight.copy(fontSize = fs), showUnit = true, unit = unit, onUnit = onUnit,
        )
    }
}

/**
 * Scheda compatta di un esercizio con i suoi valori (dentro un gruppo o un allenamento). Ogni modifica valida si salva subito.
 * Il riscaldamento compare solo se è già salvato (così si può vedere e togliere); da qui non si aggiunge.
 */
@Composable
fun ExerciseValuesCard(
    exercise: Exercise,
    values: Values,
    onValues: (Values) -> Unit,
    onEditExercise: () -> Unit,
    unit: WeightUnit,
    /** Foglio per scegliere l'unità, aperto toccando la sigla; riceve la funzione che lo chiude. */
    unitSheet: @Composable (onDismiss: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    handle: (@Composable () -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    removeLabel: String = "Togli",
    color: androidx.compose.ui.graphics.Color = Pista.Surface,
) {
    var v by remember { mutableStateOf(values) }
    var wuOpen by remember { mutableStateOf(values.wuSets != null || values.wuReps != null || values.wuWeight != null) }
    var infoOpen by remember { mutableStateOf(false) }
    var unitOpen by remember { mutableStateOf(false) }
    val update = { n: Values -> v = n; onValues(n) }
    Column(modifier.fillMaxWidth().clip(TkShape).background(color).padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 10.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
            if (handle != null) Box(Modifier.size(32.dp, 36.dp), contentAlignment = Alignment.Center) { handle() }
            Text(
                exercise.name.caps(), style = Tk.name.copy(fontSize = 18.sp, lineHeight = 20.sp), color = Pista.Text,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = 4.dp),
            )
            if (exercise.hasInfo()) {
                Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                    TkIconButton(TkIcons.Info, if (infoOpen) "Chiudi istruzioni" else "Istruzioni di ${exercise.name}", { infoOpen = !infoOpen }, tint = if (infoOpen) Pista.Lime else Pista.TextDim)
                }
            }
            if (onRemove != null) Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) { TkIconButton(TkIcons.Close, removeLabel, onRemove, tint = Pista.TextDim) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            CompactValuesRow(
                v.sets, v.reps, v.weight,
                { update(v.copy(sets = it)) }, { update(v.copy(reps = it)) }, { update(v.copy(weight = it)) },
                Modifier.weight(1f), unit = unit, onUnit = { unitOpen = true },
            )
        }
        if (wuOpen) {
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp).clip(TkShape).background(Pista.Bg).padding(start = 8.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("RISC.", style = Tk.label.copy(fontSize = 11.sp), color = Pista.TextDim, modifier = Modifier.width(40.dp))
                CompactValuesRow(
                    v.wuSets, v.wuReps, v.wuWeight,
                    { update(v.copy(wuSets = it)) }, { update(v.copy(wuReps = it)) }, { update(v.copy(wuWeight = it)) },
                    Modifier.weight(1f), height = 36.dp, warmup = true, unit = unit,
                )
                Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                    TkIconButton(TkIcons.Close, "Togli il riscaldamento", {
                        update(v.copy(wuSets = null, wuReps = null, wuWeight = null)); wuOpen = false
                    }, tint = Pista.TextDim)
                }
            }
        }
        if (infoOpen) Box(Modifier.padding(top = 8.dp)) { ExerciseInfoBody(exercise, onEditExercise) }
    }
    if (unitOpen) unitSheet { unitOpen = false }
}

/** Maniglia per trascinare. */
@Composable
fun DragHandle(modifier: Modifier, description: String) {
    Box(modifier.size(48.dp).semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        TkIcon(TkIcons.Grip, tint = Pista.TextDim)
    }
}
