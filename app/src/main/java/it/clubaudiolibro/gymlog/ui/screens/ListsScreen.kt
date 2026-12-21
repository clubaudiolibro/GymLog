package it.clubaudiolibro.gymlog.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.clubaudiolibro.gymlog.MainViewModel
import it.clubaudiolibro.gymlog.data.ListKind
import it.clubaudiolibro.gymlog.domain.*
import it.clubaudiolibro.gymlog.ui.components.*
import it.clubaudiolibro.gymlog.ui.theme.*

private class ListRowData(val id: String, val name: String)

/** Gruppi muscolari o attrezzi: aggiungi, rinomina, elimina. */
@Composable
fun ListsScreen(vm: MainViewModel, kind: ListKind, onBack: () -> Unit) = WithData(vm) { d ->
    val muscles = kind == ListKind.Muscles
    val title = if (muscles) "Gruppi muscolari" else "Attrezzi"
    val one = if (muscles) "gruppo muscolare" else "attrezzo"
    val rows = if (muscles) d.sortedMuscles().map { ListRowData(it.id, it.name) } else d.sortedEquipment().map { ListRowData(it.id, it.name) }
    var newName by remember { mutableStateOf("") }
    var renaming by remember { mutableStateOf<ListRowData?>(null) }
    var deleting by remember { mutableStateOf<ListRowData?>(null) }
    fun exists(n: String, exceptId: String? = null) = rows.any { it.id != exceptId && it.name.equals(n.trim(), ignoreCase = true) }

    ScreenColumn {
        ScreenHeader(title, onBack = onBack)
        Row(
            Modifier.padding(horizontal = ScreenMargin).padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom,
        ) {
            TkField(newName, { newName = it }, Modifier.weight(1f), placeholder = if (muscles) "Es. Avambracci" else "Es. Cavi")
            TkButton("Aggiungi", {
                val n = newName.trim()
                when {
                    n.isEmpty() -> Unit
                    exists(n) -> vm.say("«$n» è già nella lista.")
                    else -> { vm.addListItem(kind, n); newName = ""; vm.say("Aggiunto") }
                }
            }, icon = TkIcons.Plus)
        }
        LazyColumn(
            contentPadding = PaddingValues(start = ScreenMargin, end = ScreenMargin, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(rows, key = { it.id }) { r ->
                val n = d.listItemUsage(kind, r.id)
                ListRow(
                    r.name, subtitle = if (n == 0) "Non usato" else if (n == 1) "Usato da 1 esercizio" else "Usato da $n esercizi",
                    trailing = {
                        Row {
                            TkIconButton(TkIcons.Edit, "Rinomina ${r.name}", { renaming = r })
                            TkIconButton(TkIcons.Trash, "Elimina ${r.name}", { deleting = r }, tint = Pista.Danger)
                        }
                    },
                )
            }
        }
    }
    renaming?.let { r ->
        PromptDialog(
            "Rinomina", initial = r.name, onDismiss = { renaming = null },
            validate = { if (it.isBlank()) "Scrivi un nome." else if (exists(it, r.id)) "«${it.trim()}» è già nella lista." else null },
            onConfirm = { n ->
                renaming = null
                if (n != r.name) {
                    if (muscles) d.muscles.first { it.id == r.id }.let { vm.renameMuscle(it, n) }
                    else d.equipment.first { it.id == r.id }.let { vm.renameEquipment(it, n) }
                }
            },
        )
    }
    deleting?.let { r ->
        val n = d.listItemUsage(kind, r.id)
        ConfirmDialog(
            "Eliminare «${r.name}»?",
            if (n > 0) "È usato da ${if (n == 1) "1 esercizio" else "$n esercizi"}: verrà tolto da ${if (n == 1) "quell'esercizio" else "quegli esercizi"}. Gli esercizi restano."
            else "La voce verrà eliminata.",
            "Elimina", danger = true, onDismiss = { deleting = null },
            onConfirm = {
                deleting = null
                if (muscles) d.muscles.first { it.id == r.id }.let { vm.deleteMuscle(it) } else d.equipment.first { it.id == r.id }.let { vm.deleteEquipment(it) }
            },
        )
    }
}

/** Tipi di attività (es. Corsa): non sono allenamenti. Eliminare = cestino. */
@Composable
fun ActivitiesScreen(vm: MainViewModel, onBack: () -> Unit) = WithData(vm) { d ->
    val list = d.activeActivities()
    var newName by remember { mutableStateOf("") }
    var renaming by remember { mutableStateOf<String?>(null) }
    var trashing by remember { mutableStateOf<String?>(null) }
    fun exists(n: String, exceptId: String? = null) = list.any { it.id != exceptId && it.name.equals(n.trim(), ignoreCase = true) }

    ScreenColumn {
        ScreenHeader("Attività", onBack = onBack)
        Text(
            "Attività che non sono allenamenti: nel diario hanno un colore diverso e non contano per il suggerimento di oggi.",
            style = Tk.caption, color = Pista.TextDim, modifier = Modifier.padding(horizontal = ScreenMargin, vertical = 4.dp),
        )
        Row(
            Modifier.padding(horizontal = ScreenMargin).padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom,
        ) {
            TkField(newName, { newName = it }, Modifier.weight(1f), placeholder = "Es. Corsa")
            TkButton("Aggiungi", {
                val n = newName.trim()
                when {
                    n.isEmpty() -> Unit
                    exists(n) -> vm.say("«$n» è già nella lista.")
                    else -> { vm.createActivity(n); newName = "" }
                }
            }, icon = TkIcons.Plus)
        }
        if (list.isEmpty()) {
            Text("Nessuna attività. Aggiungi ad esempio «Corsa» o «Nuoto».", style = Tk.body, color = Pista.TextDim, modifier = Modifier.padding(horizontal = ScreenMargin))
        }
        LazyColumn(
            contentPadding = PaddingValues(start = ScreenMargin, end = ScreenMargin, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(list, key = { it.id }) { a ->
                val n = d.diary.count { it.activityId == a.id }
                ListRow(
                    a.name, subtitle = if (n == 0) "Mai nel diario" else if (n == 1) "1 volta nel diario" else "$n volte nel diario",
                    leading = { KindDot(activity = true) },
                    trailing = {
                        Row {
                            TkIconButton(TkIcons.Edit, "Rinomina ${a.name}", { renaming = a.id })
                            TkIconButton(TkIcons.Trash, "Sposta nel cestino ${a.name}", { trashing = a.id }, tint = Pista.Danger)
                        }
                    },
                )
            }
        }
    }
    renaming?.let { id ->
        val a = list.firstOrNull { it.id == id }
        if (a == null) renaming = null else PromptDialog(
            "Rinomina attività", initial = a.name, onDismiss = { renaming = null },
            validate = { if (it.isBlank()) "Scrivi un nome." else if (exists(it, a.id)) "«${it.trim()}» è già nella lista." else null },
            onConfirm = { n -> renaming = null; if (n != a.name) vm.renameActivity(a, n) },
        )
    }
    trashing?.let { id ->
        val a = list.firstOrNull { it.id == id }
        if (a == null) trashing = null else ConfirmDialog(
            "Spostare «${a.name}» nel cestino?", "Le voci già nel diario restano. Potrai ripristinarla dal cestino.",
            "Sposta nel cestino", danger = true, onDismiss = { trashing = null }, onConfirm = { trashing = null; vm.trashActivity(a) },
        )
    }
}
