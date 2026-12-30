package it.clubaudiolibro.gymlog.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import it.clubaudiolibro.gymlog.domain.normalizeForSearch
import it.clubaudiolibro.gymlog.ui.theme.*
import kotlinx.coroutines.launch

/** Finestra di dialogo con i colori Pista (al posto di AlertDialog). */
@Composable
fun TkDialog(
    title: String,
    onDismiss: () -> Unit,
    buttons: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    Dialog(onDismissRequest = onDismiss) { TkDialogBody(title, buttons, content) }
}

/** Il riquadro di [TkDialog], senza la finestra. */
@Composable
fun TkDialogBody(title: String, buttons: @Composable RowScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Pista.Surface, RoundedCornerShape(12.dp))
            .border(1.dp, Pista.Line, RoundedCornerShape(12.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title.caps(), style = Tk.heading, color = Pista.Text)
        content()
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), content = buttons)
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    danger: Boolean = false,
    dismissLabel: String = "Annulla",
) {
    TkDialog(
        title, onDismiss,
        buttons = {
            TkButton(dismissLabel, onDismiss, Modifier.weight(1f), kind = BtnKind.Secondary, compact = true)
            TkButton(confirmLabel, { onConfirm() }, Modifier.weight(1f), kind = if (danger) BtnKind.Danger else BtnKind.Primary, compact = true)
        },
    ) { Text(text, style = Tk.body, color = Pista.TextDim) }
}

/** Dialogo con un campo di testo (nome, numero…). `validate` restituisce il messaggio di errore o null. */
@Composable
fun PromptDialog(
    title: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    label: String? = null,
    initial: String = "",
    placeholder: String = "",
    confirmLabel: String = "Salva",
    keyboardType: KeyboardType = KeyboardType.Text,
    validate: (String) -> String? = { if (it.isBlank()) "Scrivi qualcosa." else null },
) {
    var value by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val submit = {
        val e = validate(value)
        if (e == null) onConfirm(value.trim()) else error = e
    }
    TkDialog(
        title, onDismiss,
        buttons = {
            TkButton("Annulla", onDismiss, Modifier.weight(1f), kind = BtnKind.Secondary, compact = true)
            TkButton(confirmLabel, submit, Modifier.weight(1f), compact = true)
        },
    ) {
        TkField(
            value, { value = it; error = null }, Modifier.focusRequester(focus), label = label, placeholder = placeholder,
            keyboardType = keyboardType, error = error != null,
            capitalization = if (keyboardType == KeyboardType.Text) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
        )
        if (error != null) Text(error!!, style = Tk.caption, color = Pista.Danger)
    }
}

/** Foglio che sale dal basso. `content` riceve una funzione `close` che lo chiude con l'animazione. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TkSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.(close: () -> Unit) -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { state.hide() }.invokeOnCompletion { onDismiss() } }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = Pista.Surface,
        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
        dragHandle = {
            Box(Modifier.padding(top = 10.dp, bottom = 4.dp).size(width = 36.dp, height = 4.dp).background(Pista.LineStrong, RoundedCornerShape(2.dp)))
        },
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = ScreenMargin, end = ScreenMargin, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) { content(close) }
    }
}

@Composable
fun SheetTitle(title: String, modifier: Modifier = Modifier) = Text(title.caps(), style = Tk.heading, color = Pista.Text, modifier = modifier)

data class SheetAction(val label: String, val icon: ImageVector, val danger: Boolean = false, val onClick: () -> Unit)

/** Menu di azioni in un foglio. */
@Composable
fun ActionSheet(title: String, actions: List<SheetAction>, onDismiss: () -> Unit) {
    TkSheet(onDismiss) { close ->
        SheetTitle(title)
        for (a in actions) {
            ListRow(
                a.label, onClick = { close(); a.onClick() },
                leading = { TkIcon(a.icon, tint = if (a.danger) Pista.Danger else Pista.Text) },
                titleColor = if (a.danger) Pista.Danger else Pista.Text,
            )
        }
    }
}

data class PickItem(val id: String, val name: String, val sub: String? = null, val note: String? = null)

/** Scelta da un elenco, con ricerca quando le voci sono più di 6. */
@Composable
fun PickSheet(
    title: String,
    items: List<PickItem>,
    empty: String,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
    footer: (@Composable (close: () -> Unit) -> Unit)? = null,
) {
    TkSheet(onDismiss) { close ->
        var query by remember { mutableStateOf("") }
        var picked by remember { mutableStateOf(false) } // un doppio tocco sceglie una volta sola
        SheetTitle(title)
        if (items.size > 6) TkField(query, { query = it }, placeholder = "Cerca")
        val q = normalizeForSearch(query.trim())
        val shown = items.filter { q.isEmpty() || normalizeForSearch(it.name).contains(q) }
        if (shown.isEmpty()) {
            Text(if (items.isEmpty()) empty else "Nessun risultato.", style = Tk.body, color = Pista.TextDim, modifier = Modifier.padding(vertical = 12.dp))
        } else {
            LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(shown, key = { it.id }) { it ->
                    ListRow(
                        it.name, subtitle = it.sub, onClick = { if (!picked) { picked = true; close(); onPick(it.id) } },
                        trailing = if (it.note != null) ({ Text(it.note, style = Tk.caption, color = Pista.TextDim) }) else null,
                    )
                }
            }
        }
        footer?.invoke(close)
    }
}

/** «Com'è andata?»: stelline da 1 a 5, con «Salta». */
@Composable
fun StarsSheet(title: String, text: String?, value: Int?, onSelect: (Int?) -> Unit, onDismiss: () -> Unit, skipLabel: String = "Salta", allowClear: Boolean = false) {
    TkSheet(onDismiss) { close ->
        SheetTitle(title)
        if (text != null) Text(text, style = Tk.body, color = Pista.TextDim)
        StarsInput(value, { n -> close(); onSelect(n) })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (allowClear && value != null) TkButton("Togli stelle", { close(); onSelect(null) }, Modifier.weight(1f), kind = BtnKind.Secondary, compact = true)
            TkButton(skipLabel, { close() }, Modifier.weight(1f), kind = BtnKind.Secondary, compact = true)
        }
    }
}
