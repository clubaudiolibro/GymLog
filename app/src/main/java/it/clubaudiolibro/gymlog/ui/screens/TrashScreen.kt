package it.clubaudiolibro.gymlog.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.clubaudiolibro.gymlog.MainViewModel
import it.clubaudiolibro.gymlog.domain.*
import it.clubaudiolibro.gymlog.ui.components.*
import it.clubaudiolibro.gymlog.ui.theme.*

private fun TrashType.label() = when (this) {
    TrashType.Exercise -> "Esercizio"
    TrashType.Group -> "Gruppo"
    TrashType.Workout -> "Allenamento"
    TrashType.Activity -> "Attività"
}

/** Cestino: esercizi, gruppi, allenamenti e attività eliminati; si ripristinano o si eliminano per sempre. */
@Composable
fun TrashScreen(vm: MainViewModel, onBack: () -> Unit) = WithData(vm) { d ->
    val list = d.trashItems()
    var purging by remember { mutableStateOf<TrashItem?>(null) }
    var emptying by remember { mutableStateOf(false) }
    ScreenColumn {
        ScreenHeader("Cestino", onBack = onBack)
        if (list.isEmpty()) {
            EmptyState("Il cestino è vuoto", "Gli elementi eliminati restano qui finché non li elimini definitivamente.", icon = TkIcons.Trash)
        } else {
            LazyColumn(
                Modifier.weight(1f), contentPadding = PaddingValues(start = ScreenMargin, end = ScreenMargin, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item("hint") { Text("Il cestino non si svuota mai da solo. Il diario conserva comunque i nomi degli allenamenti eliminati.", style = Tk.caption, color = Pista.TextDim) }
                items(list, key = { it.type.name + it.id }) { t ->
                    ListRow(
                        t.name, subtitle = t.type.label() + " · eliminato il " + Fmt.dateOfInstant(t.deletedAt),
                        trailing = {
                            Row {
                                TkIconButton(TkIcons.Restore, "Ripristina ${t.name}", { vm.restoreTrash(t) }, tint = Pista.Lime)
                                TkIconButton(TkIcons.Trash, "Elimina definitivamente ${t.name}", { purging = t }, tint = Pista.Danger)
                            }
                        },
                    )
                }
                item("empty") {
                    TkButton("Svuota il cestino", { emptying = true }, Modifier.fillMaxWidth().padding(top = 12.dp), kind = BtnKind.Danger, icon = TkIcons.Trash)
                }
            }
        }
    }
    purging?.let { t ->
        ConfirmDialog(
            "Eliminare definitivamente?", "«${t.name}» verrà eliminato per sempre, anche da gruppi e allenamenti. Non si può annullare.", "Elimina per sempre",
            { vm.purgeTrash(t); purging = null }, { purging = null }, danger = true,
        )
    }
    if (emptying) ConfirmDialog(
        "Svuotare il cestino?", "Tutti gli elementi (${list.size}) verranno eliminati per sempre. Non si può annullare.", "Svuota il cestino",
        { vm.emptyTrash(); emptying = false }, { emptying = false }, danger = true,
    )
}
