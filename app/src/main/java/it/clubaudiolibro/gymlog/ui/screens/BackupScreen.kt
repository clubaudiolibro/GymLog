package it.clubaudiolibro.gymlog.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.clubaudiolibro.gymlog.MainViewModel
import it.clubaudiolibro.gymlog.backup.BackupFile
import it.clubaudiolibro.gymlog.backup.DRIVE_KEPT_BACKUPS
import it.clubaudiolibro.gymlog.backup.DriveAuthorization
import it.clubaudiolibro.gymlog.domain.*
import it.clubaudiolibro.gymlog.ui.components.*
import it.clubaudiolibro.gymlog.ui.theme.*
import kotlinx.coroutines.launch
import java.time.Instant

/** Backup: automatico su Google Drive, file JSON salvato a mano, tabella per Excel (CSV), ripristino da file. */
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
                "Il backup è un file con tutti i tuoi dati (esercizi, allenamenti, diario, pesi, cestino e impostazioni).",
                style = Tk.body, color = Pista.TextDim,
            )
            SectionLabel("Google Drive")
            DriveSection(vm)
            SectionLabel("Su file")
            Text("Solo quando lo chiedi tu: scegli dove salvare il file e conservalo al sicuro.", style = Tk.body, color = Pista.TextDim)
            TkButton("Salva il backup", { saveJson.launch(vm.backupJsonName()) }, Modifier.fillMaxWidth(), icon = TkIcons.Download)
            TkButton("Tabella per Excel (CSV)", { saveCsv.launch(vm.backupCsvName()) }, Modifier.fillMaxWidth(), kind = BtnKind.Secondary, icon = TkIcons.Download)
            Text("La tabella serve solo per guardare i dati in Excel: non si può usare per ripristinare e non conta come backup.", style = Tk.caption, color = Pista.TextDim)
            SectionLabel("Ripristino")
            Text("Ripristinando, i dati attuali vengono sostituiti da quelli del file. Prima di farlo salvo da solo una copia di sicurezza nella cartella Download.", style = Tk.body, color = Pista.TextDim)
            Text("Per un backup di Drive: tocca «Ripristina da un file», apri Drive nel menu a sinistra e scegli il file più recente nella cartella «GymLog backup».", style = Tk.caption, color = Pista.TextDim)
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

/** Interruttore del backup settimanale su Google Drive, data dell'ultima copia e copia immediata. */
@Composable
private fun DriveSection(vm: MainViewModel) {
    val drive = vm.drive
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(drive.enabled) }
    var last by remember { mutableLongStateOf(drive.lastBackupMillis) }
    var problem by remember { mutableStateOf(drive.lastProblem) }
    var busy by remember { mutableStateOf(false) }

    fun finish(result: String?) {
        busy = false
        enabled = drive.enabled
        last = drive.lastBackupMillis
        problem = result
        vm.say(if (result == null) "Backup fatto su Google Drive" else "Backup su Drive non riuscito")
    }

    suspend fun connect(authorization: DriveAuthorization) {
        when (authorization) {
            is DriveAuthorization.Granted -> finish(drive.connect(authorization.token))
            is DriveAuthorization.Failed -> { busy = false; problem = "Collegamento non riuscito. ${authorization.reason}" }
            is DriveAuthorization.NeedsConsent -> { busy = false; problem = "Collegamento non riuscito: Google non ha dato il permesso." }
        }
    }

    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        scope.launch { connect(drive.consentResult(result.data)) }
    }

    fun turnOn() {
        busy = true
        problem = null
        scope.launch {
            when (val a = drive.authorize()) {
                is DriveAuthorization.NeedsConsent -> consent.launch(IntentSenderRequest.Builder(a.intent.intentSender).build())
                else -> connect(a)
            }
        }
    }

    TkCard {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Backup automatico", style = Tk.bodyMedium, color = Pista.Text)
                    Text(
                        "Una volta a settimana, con il Wi-Fi, nella cartella «GymLog backup» del tuo Drive. Restano gli ultimi $DRIVE_KEPT_BACKUPS.",
                        style = Tk.caption, color = Pista.TextDim,
                    )
                }
                Switch(
                    checked = enabled,
                    enabled = !busy,
                    onCheckedChange = { on -> if (on) turnOn() else { drive.disconnect(); enabled = false; problem = null } },
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = Pista.Lime, checkedThumbColor = Pista.OnLime,
                        uncheckedTrackColor = Pista.Line, uncheckedThumbColor = Pista.TextDim, uncheckedBorderColor = Pista.LineStrong,
                    ),
                )
            }
            Text(
                if (last > 0) "Ultima copia su Drive: " + Fmt.dateOfInstant(Instant.ofEpochMilli(last).toString()) else "Nessuna copia su Drive ancora",
                style = Tk.caption, color = Pista.Text,
            )
            problem?.let { Text(it, style = Tk.caption, color = Pista.Amber) }
            if (enabled) {
                TkButton(
                    if (busy) "Backup in corso…" else "Fai ora il backup su Drive",
                    { busy = true; problem = null; scope.launch { finish(drive.backUpNow()) } },
                    Modifier.fillMaxWidth(), kind = BtnKind.Secondary, enabled = !busy, icon = TkIcons.Download,
                )
            }
        }
    }
}
