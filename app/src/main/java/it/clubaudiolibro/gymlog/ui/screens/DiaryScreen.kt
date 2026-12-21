package it.clubaudiolibro.gymlog.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.clubaudiolibro.gymlog.MainViewModel
import it.clubaudiolibro.gymlog.data.AppData
import it.clubaudiolibro.gymlog.data.DiaryEntry
import it.clubaudiolibro.gymlog.domain.*
import it.clubaudiolibro.gymlog.ui.components.*
import it.clubaudiolibro.gymlog.ui.theme.*
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

private val MONTHS = listOf("Gennaio", "Febbraio", "Marzo", "Aprile", "Maggio", "Giugno", "Luglio", "Agosto", "Settembre", "Ottobre", "Novembre", "Dicembre")
private val DAYS = listOf("Lunedì", "Martedì", "Mercoledì", "Giovedì", "Venerdì", "Sabato", "Domenica")

private fun longDay(day: String): String {
    val d = LocalDate.parse(day)
    return DAYS[d.dayOfWeek.value - 1] + " " + Fmt.date(day)
}

private fun monthTitle(m: YearMonth) = MONTHS[m.monthValue - 1] + " " + m.year

/** Diario: calendario (predefinito) o elenco; ultime 3 sedute; aggiunta di voci per giorno. */
@Composable
fun DiaryScreen(vm: MainViewModel, onOpenBackup: () -> Unit, onOpenWeight: () -> Unit) {
    WithData(vm) { d ->
        val today = rememberToday()
        val now = remember(today, d.settings.lastBackupAt) { Instant.now() }
        var asList by remember { mutableStateOf(vm.prefs.diaryAsList) }
        var chosenMonth by rememberSaveable { mutableStateOf<String?>(null) } // null = mese corrente
        var daySheet by rememberSaveable { mutableStateOf<String?>(null) }
        var entrySheet by remember { mutableStateOf<DiaryEntry?>(null) }
        val ym = chosenMonth?.let { YearMonth.parse(it) } ?: YearMonth.from(today)
        val (wk, act) = d.monthCounts(today)
        val overdue = d.backupOverdue(now)
        val weight = d.weightStatus(today)
        val backupDays = daysSinceBackup(d.settings.lastBackupAt, now)

        ScreenColumn {
            ScreenHeader("Diario", actions = {
                TkButton("Oggi", { daySheet = today.toString() }, icon = TkIcons.Plus, compact = true, kind = BtnKind.Secondary, modifier = Modifier.padding(end = 8.dp))
            })
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(start = ScreenMargin, end = ScreenMargin, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item("tiles") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Tile("Allenamenti", wk.toString(), "questo mese", Modifier.weight(1f))
                        Tile("Attività", act.toString(), "questo mese", Modifier.weight(1f), valueColor = Pista.Cyan)
                        Tile(
                            "Backup", backupDays?.toString() ?: "–", if (backupDays == null) "mai fatto" else "giorni fa", Modifier.weight(1f),
                            amber = overdue, onClick = onOpenBackup,
                        )
                    }
                }
                if (overdue) item("backup") {
                    TkBanner(
                        TkIcons.Download, "Backup da fare", d.backupStatusText(now),
                        sub = "Ti consiglio di farne uno almeno ogni $BACKUP_MAX_DAYS giorni.", actionLabel = "Fai il backup", onClick = onOpenBackup,
                    )
                }
                if (weight.due) item("peso") {
                    TkBanner(
                        TkIcons.Scale, "Peso da inserire",
                        if (weight.days == null) "Nessun peso inserito finora" else "Ultimo inserito " + (if (weight.days == 1) "ieri" else "${weight.days} giorni fa"),
                        sub = "Promemoria dopo $WEIGHT_REMIND_DAYS giorni.", actionLabel = "Inserisci", onClick = onOpenWeight,
                    )
                }
                item("switch") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TkChip("Calendario", !asList, { asList = false; vm.prefs.diaryAsList = false }, Modifier.weight(1f), icon = TkIcons.Calendar)
                        TkChip("Elenco", asList, { asList = true; vm.prefs.diaryAsList = true }, Modifier.weight(1f), icon = TkIcons.List)
                    }
                }
                if (!asList) {
                    item("cal") {
                        Calendar(d, ym, today, { m -> chosenMonth = m.toString().takeIf { m != YearMonth.from(today) } }, { daySheet = it })
                    }
                    item("lastTitle") { SectionLabel("Ultimi 3 allenamenti", Modifier.padding(top = 4.dp, bottom = 0.dp)) }
                    val last = d.lastWorkouts(3)
                    if (last.isEmpty()) item("lastEmpty") { Text("Ancora nessun allenamento completato.", style = Tk.body, color = Pista.TextDim) }
                    items(last, key = { "l" + it.id }) { e -> LastCard(e) { entrySheet = e } }
                } else {
                    val all = d.diarySorted()
                    if (all.isEmpty()) item("empty") { EmptyState("Diario vuoto", "Le voci arrivano da «Allenamento completato» o toccando un giorno del calendario.", icon = TkIcons.Calendar) }
                    var current = ""
                    for (e in all) {
                        val key = e.day.take(7)
                        if (key != current) {
                            current = key
                            item("m$key") { SectionLabel(MONTHS[key.substring(5).toInt() - 1] + " " + key.take(4), Modifier.padding(top = 8.dp, bottom = 0.dp)) }
                        }
                        item("e" + e.id) {
                            ListRow(
                                e.name, subtitle = Fmt.date(e.day), onClick = { entrySheet = e },
                                leading = { KindDot(e.isActivity) },
                                trailing = { if (e.stars != null) StarsRow(e.stars, size = 16.dp) },
                            )
                        }
                    }
                }
            }
        }

        daySheet?.let { day ->
            DaySheet(vm, d, day, onEdit = { entrySheet = it }, onDismiss = { daySheet = null })
        }
        entrySheet?.let { e ->
            val live = d.diary.firstOrNull { it.id == e.id }
            if (live == null) entrySheet = null else EntrySheet(vm, live, onDismiss = { entrySheet = null })
        }
    }
}

@Composable
private fun Tile(label: String, value: String, sub: String, modifier: Modifier, valueColor: androidx.compose.ui.graphics.Color = Pista.Lime, amber: Boolean = false, onClick: (() -> Unit)? = null) {
    val c = if (amber) Pista.Amber else valueColor
    Column(
        modifier.clip(TkShape).background(if (amber) Pista.AmberBg else Pista.Surface)
            .border(1.dp, if (amber) Pista.Amber.copy(alpha = 0.5f) else Pista.Line, TkShape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(12.dp).semantics(mergeDescendants = true) {},
    ) {
        Text(label.caps(), style = Tk.label.copy(fontSize = 12.sp), color = Pista.TextDim, maxLines = 1)
        Text(value, style = Tk.number, color = c)
        Text(sub, style = Tk.caption.copy(fontSize = 12.sp, lineHeight = 15.sp), color = Pista.TextDim, maxLines = 1)
    }
}

@Composable
private fun Calendar(d: AppData, ym: YearMonth, today: LocalDate, onMonth: (YearMonth) -> Unit, onDay: (String) -> Unit) {
    val byDay = remember(d.diary, ym) { d.diary.filter { it.day.startsWith(ym.toString()) }.groupBy { it.day } }
    Column(Modifier.fillMaxWidth().clip(TkShape).background(Pista.Surface).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TkIconButton(TkIcons.ChevronLeft, "Mese precedente", { onMonth(ym.minusMonths(1)) })
            Text(
                monthTitle(ym).caps(), style = Tk.heading, color = Pista.Text, textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).clip(TkShape).clickable(role = Role.Button, onClickLabel = "Torna al mese corrente") { onMonth(YearMonth.from(today)) }
                    .heightIn(min = 48.dp).wrapContentHeight(Alignment.CenterVertically),
            )
            TkIconButton(TkIcons.ChevronRight, "Mese successivo", { onMonth(ym.plusMonths(1)) })
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            for (l in listOf("L", "M", "M", "G", "V", "S", "D")) Text(l, style = Tk.label, color = Pista.TextDim, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(4.dp))
        val first = ym.atDay(1).dayOfWeek.value - 1 // lunedì = 0
        val cells = first + ym.lengthOfMonth()
        val rows = (cells + 6) / 7
        for (r in 0 until rows) {
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (c in 0 until 7) {
                    val n = r * 7 + c - first + 1
                    if (n < 1 || n > ym.lengthOfMonth()) { Spacer(Modifier.weight(1f).aspectRatio(1f)); continue }
                    val date = ym.atDay(n)
                    val iso = date.toString()
                    val entries = byDay[iso].orEmpty()
                    DayCell(n, entries, isToday = date == today, future = date.isAfter(today), longDay(iso), Modifier.weight(1f)) { onDay(iso) }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) { KindDot(false); Spacer(Modifier.width(6.dp)); Text("Allenamento", style = Tk.caption, color = Pista.TextDim) }
            Row(verticalAlignment = Alignment.CenterVertically) { KindDot(true); Spacer(Modifier.width(6.dp)); Text("Attività", style = Tk.caption, color = Pista.TextDim) }
        }
    }
}

@Composable
private fun DayCell(n: Int, entries: List<DiaryEntry>, isToday: Boolean, future: Boolean, label: String, modifier: Modifier, onClick: () -> Unit) {
    val hasW = entries.any { !it.isActivity }
    val hasA = entries.any { it.isActivity }
    val fill = when { hasW -> Pista.Lime; hasA -> Pista.Cyan; else -> androidx.compose.ui.graphics.Color.Transparent }
    val textColor = when { hasW || hasA -> Pista.OnLime; future -> Pista.FutureDay; else -> Pista.Text }
    val desc = label + (if (entries.isNotEmpty()) ": " + entries.joinToString(", ") { it.name } else "") + (if (isToday) " (oggi)" else "")
    Box(
        modifier.aspectRatio(1f).clip(TkShapeSmall).background(fill)
            .then(if (isToday) Modifier.border(2.dp, Pista.Text, TkShapeSmall) else if (!hasW && !hasA) Modifier.border(1.dp, Pista.Line, TkShapeSmall) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = desc },
        contentAlignment = Alignment.Center,
    ) {
        Text(n.toString(), style = Tk.weight.copy(fontSize = 18.sp), color = textColor)
        if (hasW && hasA) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp).width(14.dp).height(4.dp).clip(TkShapeSmall).background(Pista.Cyan))
    }
}

@Composable
private fun LastCard(e: DiaryEntry, onClick: () -> Unit) {
    val d = LocalDate.parse(e.day)
    Row(
        Modifier.fillMaxWidth().clip(TkShape).background(Pista.Surface).clickable(role = Role.Button, onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(48.dp)) {
            Text(d.dayOfMonth.toString(), style = Tk.number, color = Pista.Text)
            Text(d.month.getDisplayName(TextStyle.SHORT, Locale.ITALIAN).uppercase().trimEnd('.'), style = Tk.label.copy(fontSize = 12.sp), color = Pista.TextDim)
        }
        Column(Modifier.weight(1f)) {
            Text(e.name.caps(), style = Tk.name, color = Pista.Text, maxLines = 2)
            Text(longDay(e.day), style = Tk.caption, color = Pista.TextDim)
        }
        if (e.stars != null) StarsRow(e.stars, size = 18.dp)
    }
}

/** Voci di un giorno + aggiunta di un allenamento o di un'attività. */
@Composable
private fun DaySheet(vm: MainViewModel, d: AppData, day: String, onEdit: (DiaryEntry) -> Unit, onDismiss: () -> Unit) {
    var picking by remember { mutableStateOf<String?>(null) }
    var starsFor by remember { mutableStateOf<DiaryEntry?>(null) }
    var added by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) } // tra la scelta dell'allenamento e le stelline il foglio non si chiude
    val entries = d.diaryOn(day)
    if (picking == null && added == null && !saving) {
        TkSheet(onDismiss) { close ->
            SheetTitle(longDay(day))
            if (entries.isEmpty()) Text("Nessuna voce in questo giorno.", style = Tk.body, color = Pista.TextDim)
            for (e in entries) {
                ListRow(
                    e.name, onClick = { close(); onEdit(e) }, leading = { KindDot(e.isActivity) },
                    trailing = { if (e.stars != null) StarsRow(e.stars, size = 16.dp); Chevron() },
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TkButton("Allenamento", { picking = "workout" }, Modifier.weight(1f), kind = BtnKind.Secondary, compact = true, icon = TkIcons.Plus)
                TkButton("Attività", { picking = "activity" }, Modifier.weight(1f), kind = BtnKind.Secondary, compact = true, icon = TkIcons.Plus)
            }
        }
    }
    when (picking) {
        "workout" -> PickSheet(
            "Quale allenamento?", d.activeWorkouts().map { PickItem(it.id, it.name) }, "Nessun allenamento: crealo nella sezione Allenamenti.",
            onPick = { id ->
                val w = d.workout(id)!!
                saving = true
                vm.completeWorkout(w, day, onError = { saving = false }) { entryId -> added = entryId; saving = false }
                picking = null
            },
            onDismiss = { if (added == null && !saving) { picking = null; onDismiss() } },
        )
        "activity" -> PickSheet(
            "Quale attività?", d.activeActivities().map { PickItem(it.id, it.name) }, "Nessuna attività: creala in Altro → Attività (per esempio Corsa).",
            onPick = { id -> vm.addActivityEntry(day, d.activityTypes.first { it.id == id }); picking = null; onDismiss() },
            onDismiss = { picking = null; onDismiss() },
        )
    }
    added?.let { entryId ->
        StarsSheet(
            "Com'è andata?", longDay(day), null,
            onSelect = { n -> if (n != null) vm.setDiaryStars(entryId, n) },
            onDismiss = { added = null; onDismiss() },
        )
    }
}

/** Una voce: stelline (anche dopo) ed eliminazione. */
@Composable
private fun EntrySheet(vm: MainViewModel, e: DiaryEntry, onDismiss: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    TkSheet(onDismiss) { close ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KindDot(e.isActivity)
            Text(e.name.caps(), style = Tk.heading, color = Pista.Text)
        }
        Text(longDay(e.day) + if (e.isActivity) " · attività" else " · allenamento", style = Tk.body, color = Pista.TextDim)
        Text("STELLINE", style = Tk.label, color = Pista.TextDim)
        StarsInput(e.stars, { n -> vm.setDiaryStars(e.id, n); close() })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (e.stars != null) TkButton("Togli stelle", { vm.setDiaryStars(e.id, null); close() }, Modifier.weight(1f), kind = BtnKind.Secondary, compact = true)
            TkButton("Elimina voce", { confirm = true }, Modifier.weight(1f), kind = BtnKind.Danger, compact = true, icon = TkIcons.Trash)
        }
    }
    if (confirm) ConfirmDialog(
        "Eliminare la voce?", "«${e.name}» del ${Fmt.date(e.day)} verrà tolta dal diario.", "Elimina",
        onConfirm = { confirm = false; vm.deleteDiaryEntry(e); onDismiss() }, onDismiss = { confirm = false }, danger = true,
    )
}
