package it.clubaudiolibro.gymlog.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.clubaudiolibro.gymlog.MainViewModel
import it.clubaudiolibro.gymlog.backup.BackupFile
import it.clubaudiolibro.gymlog.domain.*
import it.clubaudiolibro.gymlog.ui.components.*
import it.clubaudiolibro.gymlog.ui.theme.*
import java.time.Instant

/** Backup: salva tutto in un file JSON, tabella per Excel (CSV), ripristino da file. */
@Composable
fun BackupScreen(vm: MainViewModel, onBack: () -> Unit) = WithData(vm) { d ->
    val now = remember { Instant.now() }
    val overdue = d.backupOverdue(now)
    var pending by remember { mutableStateOf<BackupFile?>(null) }
    var safetyCopy by remember { mutableStateOf<String?>(null) }

    val saveJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> if (uri != null) vm.exportBackup(uri) }
    val saveCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> if (uri != null) vm.exportCsv(uri) }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.readBackup(uri) { pending = it } }

    ScreenColumn {
        ScreenHeader("Backup", onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ScreenMargin).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TkBanner(
                TkIcons.Download, if (overdue) "Backup da fare" else "Backup", d.backupStatusText(now), amber = overdue,
                sub = if (overdue) "Ti consiglio di farne uno almeno ogni $BACKUP_MAX_DAYS giorni." else null,
            )
            Text(
                "Il backup è un file con tutti i tuoi dati (esercizi, allenamenti, diario, pesi, cestino e impostazioni). Scegli dove salvarlo, per esempio nel cloud, e conservalo al sicuro.",
                style = Tk.body, color = Pista.TextDim,
            )
            TkButton("Salva il backup", { saveJson.launch(vm.backupJsonName()) }, Modifier.fillMaxWidth(), icon = TkIcons.Download)
            TkButton("Tabella per Excel (CSV)", { saveCsv.launch(vm.backupCsvName()) }, Modifier.fillMaxWidth(), kind = BtnKind.Secondary, icon = TkIcons.Download)
            Text("La tabella serve solo per guardare i dati in Excel: non si può usare per ripristinare e non conta come backup.", style = Tk.caption, color = Pista.TextDim)
            SectionLabel("Ripristino")
            Text("Ripristinando, i dati attuali vengono sostituiti da quelli del file. Prima di farlo salvo da solo una copia di sicurezza nella cartella Download.", style = Tk.body, color = Pista.TextDim)
            TkButton("Ripristina da un file", { open.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth(), kind = BtnKind.Secondary, icon = TkIcons.Restore)
        }
    }

    pending?.let { f ->
        val c = f.counts
        val summary = buildString {
            append("File creato il ${Fmt.dateOfInstant(f.createdAt)}.\n")
            append("Contiene ${c["exercises"] ?: 0} esercizi, ${c["workouts"] ?: 0} allenamenti, ${c["diary"] ?: 0} voci di diario e ${c["measurements"] ?: 0} pesi.\n\n")
            append("I dati attuali verranno sostituiti. Prima salvo una copia di sicurezza in Download.")
        }
        ConfirmDialog(
            "Ripristinare i dati?", summary, "Ripristina",
            onConfirm = { pending = null; vm.restoreBackup(f) { safetyCopy = it } },
            onDismiss = { pending = null }, danger = true,
        )
    }
    safetyCopy?.let { name ->
        ConfirmDialog("Ripristino completato", "Ho salvato i dati di prima in Download: $name", "Ok", { safetyCopy = null }, { safetyCopy = null }, dismissLabel = "Chiudi")
    }
}
