package it.clubaudiolibro.gymlog.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import it.clubaudiolibro.gymlog.MainViewModel
import it.clubaudiolibro.gymlog.data.AppData
import it.clubaudiolibro.gymlog.data.Exercise
import it.clubaudiolibro.gymlog.data.KG
import it.clubaudiolibro.gymlog.data.WeightUnit
import it.clubaudiolibro.gymlog.domain.Fmt
import it.clubaudiolibro.gymlog.domain.sortedUnits
import it.clubaudiolibro.gymlog.domain.unitOf
import it.clubaudiolibro.gymlog.ui.components.*
import it.clubaudiolibro.gymlog.ui.theme.*

private const val SYMBOL_MAX = 4

/** Unità di misura di un esercizio: sceglierla, crearne una nuova, modificarla o eliminarla. */
@Composable
fun UnitSheet(vm: MainViewModel, d: AppData, exercise: Exercise, onDismiss: () -> Unit) {
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<WeightUnit?>(null) }
    val current = d.unitOf(exercise)

    // Il dialogo prende il posto del foglio (mai uno sopra l'altro).
    if (creating) {
        Dialog(onDismissRequest = { creating = false }) { UnitForm(d, null, onDismiss = { creating = false }) { name, symbol, step ->
            vm.createUnitFor(exercise.id, name, symbol, step)
            onDismiss()
        } }
        return
    }
    editing?.let { u ->
        Dialog(onDismissRequest = { editing = null }) { UnitForm(d, u, onDismiss = { editing = null }, onDelete = { editing = null; vm.deleteUnit(u) }) { name, symbol, step ->
            editing = null
            vm.updateUnit(u.copy(name = name, symbol = symbol, step = step))
        } }
        return
    }
    TkSheet(onDismiss) { close ->
        UnitChoices(
            d, exercise,
            onPick = { u -> if (u.id != current.id) vm.setExerciseUnit(exercise.id, u.id.takeIf { it != KG.id }); close() },
            onEdit = { editing = it }, onNew = { creating = true },
        )
    }
}

/** Contenuto del foglio: kg, le unità create e «Nuova unità». */
@Composable
fun ColumnScope.UnitChoices(d: AppData, exercise: Exercise, onPick: (WeightUnit) -> Unit, onEdit: (WeightUnit) -> Unit, onNew: () -> Unit) {
    val current = d.unitOf(exercise)
    SheetTitle("Unità di misura")
    Text(
        "Vale per «${exercise.name}» in tutti gli allenamenti. I numeri già scritti restano uguali: non vengono convertiti.",
        style = Tk.caption, color = Pista.TextDim,
    )
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
        for (u in listOf(KG) + d.sortedUnits()) {
            val selected = u.id == current.id
            ListRow(
                u.symbol, subtitle = "${u.name} · − e + di ${Fmt.kg(u.step)}",
                titleColor = if (selected) Pista.Lime else Pista.Text,
                onClick = { onPick(u) },
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (selected) TkIcon(TkIcons.Check, tint = Pista.Lime)
                        if (u.id != KG.id) TkIconButton(TkIcons.Edit, "Modifica l'unità ${u.symbol}", { onEdit(u) }, tint = Pista.TextDim)
                    }
                },
            )
        }
    }
    TkButton("Nuova unità", onNew, Modifier.fillMaxWidth(), kind = BtnKind.Secondary, icon = TkIcons.Plus)
}

/** Sigla, nome e passo di un'unità. Il nome è facoltativo: senza, vale la sigla. */
@Composable
fun UnitForm(d: AppData, unit: WeightUnit?, onDismiss: () -> Unit, onDelete: (() -> Unit)? = null, onSave: (String, String, Double) -> Unit) {
    var symbol by remember { mutableStateOf(unit?.symbol ?: "") }
    var name by remember { mutableStateOf(unit?.name ?: "") }
    var step by remember { mutableStateOf(Fmt.kg(unit?.step ?: 1.0)) }
    var error by remember { mutableStateOf<String?>(null) }
    fun save() {
        val s = symbol.trim()
        val n = Fmt.parseKg(step)
        val taken = (listOf(KG) + d.units).any { it.id != unit?.id && it.symbol.equals(s, ignoreCase = true) }
        error = when {
            s.isEmpty() -> "Scrivi la sigla."
            taken -> "«$s» esiste già."
            n == null || n <= 0 -> "Il passo deve essere un numero maggiore di 0, per esempio 1 o 2,5."
            else -> null
        }
        if (error == null) onSave(name.trim().ifEmpty { s }, s, n!!)
    }
    TkDialogBody(
        if (unit == null) "Nuova unità" else "Modifica unità",
        buttons = {
            TkButton("Annulla", onDismiss, Modifier.weight(1f), kind = BtnKind.Secondary, compact = true)
            TkButton(if (unit == null) "Crea" else "Salva", ::save, Modifier.weight(1f), compact = true)
        },
    ) {
        TkField(symbol, { symbol = it.take(SYMBOL_MAX) }, label = "Sigla (massimo $SYMBOL_MAX lettere)", placeholder = "Es. LV", capitalization = KeyboardCapitalization.None)
        TkField(name, { name = it }, label = "Nome (facoltativo)", placeholder = "Es. Livello")
        TkField(step, { step = it }, label = "Passo di − e +", keyboardType = KeyboardType.Decimal)
        error?.let { Text(it, style = Tk.caption, color = Pista.Danger) }
        if (onDelete != null) TkButton("Elimina unità", onDelete, Modifier.fillMaxWidth(), kind = BtnKind.Danger, icon = TkIcons.Trash, compact = true)
    }
}
