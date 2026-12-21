package it.clubaudiolibro.gymlog.backup

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import it.clubaudiolibro.gymlog.data.GymRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Legge e scrive i file di backup tramite il selettore file di Android (nessun permesso speciale). */
class BackupManager(private val context: Context, private val repo: GymRepository) {
    val appVersion: String = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "1.0.0"

    private val stamp get() = LocalDateTime.now(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))

    fun suggestedJsonName() = "GymLog-backup-$stamp.json"
    fun suggestedCsvName() = "GymLog-dati-$stamp.csv"

    /** Salva tutto (anche cestino e impostazioni) nel file scelto e segna la data dell'ultimo backup. */
    suspend fun exportJson(uri: Uri) = withContext(Dispatchers.IO) {
        val data = repo.snapshot()
        val text = BackupCodec.encode(data, appVersion)
        write(uri, text.toByteArray(Charsets.UTF_8))
        repo.markBackupDone(data.settings)
    }

    /** Tabella per Excel (non è un backup: non cambia la data dell'ultimo backup). */
    suspend fun exportCsv(uri: Uri) = withContext(Dispatchers.IO) {
        var text = CsvExport.build(repo.snapshot())
        if (!text.startsWith("\uFEFF")) text = "\uFEFF$text"
        write(uri, text.toByteArray(Charsets.UTF_8))
    }

    /** Legge e controlla un file: non cambia nulla finché non si conferma. */
    suspend fun read(uri: Uri): BackupFile = withContext(Dispatchers.IO) {
        val bytes = try {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: throw BackupException("Non riesco ad aprire il file.")
        } catch (e: java.io.IOException) {
            throw BackupException("Non riesco a leggere il file.")
        }
        if (bytes.size > MAX_BYTES) throw BackupException("Il file è troppo grande per essere un backup di GymLog.")
        BackupCodec.decode(bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF"))
    }

    /**
     * Ripristino: 1) copia di sicurezza automatica dei dati attuali (se non riesce, ci si ferma e non cambia nulla),
     * 2) sostituzione di tutti i dati in un'unica operazione (se fallisce, restano quelli di prima).
     * Restituisce il nome del file con la copia di sicurezza.
     */
    suspend fun restore(file: BackupFile): String = withContext(Dispatchers.IO) {
        val current = repo.snapshot()
        val name = "GymLog-copia-di-sicurezza-" + LocalDateTime.now(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss")) + ".json"
        try {
            saveToDownloads(name, BackupCodec.encode(current, appVersion).toByteArray(Charsets.UTF_8))
        } catch (e: Exception) {
            throw BackupException("Non riesco a salvare la copia di sicurezza dei dati attuali, quindi non ho cambiato nulla.")
        }
        try {
            repo.replaceAll(BackupCodec.toAppData(file.data, current.settings.lastBackupAt))
        } catch (e: Exception) {
            throw BackupException("Il ripristino non è riuscito: i tuoi dati sono rimasti com'erano.")
        }
        name
    }

    private fun write(uri: Uri, bytes: ByteArray) {
        try {
            val out = context.contentResolver.openOutputStream(uri, "wt") ?: throw BackupException("Non riesco a scrivere il file.")
            out.use { it.write(bytes) }
        } catch (e: java.io.IOException) {
            throw BackupException("Non riesco a scrivere il file.")
        }
    }

    private fun saveToDownloads(name: String, bytes: ByteArray) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: throw java.io.IOException("insert")
        try {
            resolver.openOutputStream(uri)?.use { it.write(bytes) } ?: throw java.io.IOException("open")
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }

    private companion object { const val MAX_BYTES = 64 * 1024 * 1024 }
}
