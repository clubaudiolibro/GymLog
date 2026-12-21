package it.clubaudiolibro.gymlog.backup

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import it.clubaudiolibro.gymlog.GymLogApp
import it.clubaudiolibro.gymlog.data.GymRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

// drive.file vede solo i file creati dall'app, non il resto del Drive
private val driveScope = Scope("https://www.googleapis.com/auth/drive.file")
private const val FOLDER_NAME = "GymLog backup"
private const val FOLDER_MIME = "application/vnd.google-apps.folder"
const val DRIVE_KEPT_BACKUPS = 3

// il controllo giornaliero non ha un'ora fissa: meglio qualche ora prima che un giorno dopo
private const val DUE_MILLIS = 7L * 24 * 60 * 60 * 1000 - 6L * 60 * 60 * 1000

sealed interface DriveAuthorization {
    data class Granted(val token: String) : DriveAuthorization
    data class NeedsConsent(val intent: PendingIntent) : DriveAuthorization
    data class Failed(val reason: String) : DriveAuthorization
}

/**
 * Backup automatico su Google Drive: una volta a settimana, con il Wi-Fi, il file JSON completo
 * (lo stesso del backup manuale) va nella cartella «GymLog backup»; restano solo gli ultimi 3.
 * Come in FilmShelf e ABK Player. Lo stato (acceso, ultima copia, cartella) resta solo su questo telefono.
 */
class DriveBackup(context: Context, private val repo: GymRepository, private val appVersion: String) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("drive", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val authorizationClient get() = Identity.getAuthorizationClient(app)

    val enabled: Boolean get() = prefs.getBoolean("enabled", false)
    val lastBackupMillis: Long get() = prefs.getLong("last", 0L)

    /** Perché l'ultimo backup automatico non è riuscito (null se è andato bene). */
    val lastProblem: String? get() = prefs.getString("problem", null)

    suspend fun authorize(): DriveAuthorization =
        try {
            val request = AuthorizationRequest.builder().setRequestedScopes(listOf(driveScope)).build()
            authorizationClient.authorize(request).await().toAuthorization()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            DriveAuthorization.Failed(describe(e))
        }

    fun consentResult(data: Intent?): DriveAuthorization =
        try {
            authorizationClient.getAuthorizationResultFromIntent(data).toAuthorization()
        } catch (e: Exception) {
            DriveAuthorization.Failed(describe(e))
        }

    /** Accende il backup settimanale e fa subito la prima copia; null se è riuscita. */
    suspend fun connect(token: String): String? {
        prefs.edit().putBoolean("enabled", true).apply()
        schedule(app)
        return backUp(token)
    }

    fun disconnect() {
        prefs.edit().putBoolean("enabled", false).remove("folder").remove("problem").apply()
        WorkManager.getInstance(app).cancelUniqueWork(WORK_NAME)
    }

    /** Copia fatta a mano dal pulsante; null se è su Drive, altrimenti cosa è andato storto. */
    suspend fun backUpNow(): String? =
        when (val a = authorize()) {
            is DriveAuthorization.Granted -> backUp(a.token)
            is DriveAuthorization.Failed -> a.reason
            is DriveAuthorization.NeedsConsent -> "Google chiede di nuovo il permesso: spegni e riaccendi l'interruttore."
        }

    /** Quello che fa il controllo giornaliero: niente, se non è passata una settimana. */
    suspend fun backUpIfDue() {
        if (!enabled || System.currentTimeMillis() - lastBackupMillis < DUE_MILLIS) return
        when (val a = authorize()) {
            is DriveAuthorization.Granted -> backUp(a.token)
            // senza un permesso già dato, la schermata di Google ha bisogno della persona
            is DriveAuthorization.NeedsConsent -> saveProblem("Google chiede di nuovo il permesso: spegni e riaccendi l'interruttore.")
            is DriveAuthorization.Failed -> saveProblem(a.reason)
        }
    }

    private fun saveProblem(problem: String?) {
        prefs.edit().apply { if (problem == null) remove("problem") else putString("problem", problem) }.apply()
    }

    private suspend fun backUp(token: String): String? = mutex.withLock {
        val problem = try {
            val data = repo.snapshot()
            val bytes = BackupCodec.encode(data, appVersion).toByteArray(Charsets.UTF_8)
            upload(token, bytes).also { if (it == null) repo.markBackupDone(data.settings) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: UnauthorizedException) {
            // un permesso che Google non accetta più: al prossimo giro se ne chiede uno nuovo
            clearToken(token)
            "Google ha rifiutato l'accesso: riprova."
        } catch (e: Exception) {
            "Connessione a Drive non riuscita (${e.javaClass.simpleName})."
        }
        if (problem == null) prefs.edit().putLong("last", System.currentTimeMillis()).apply()
        saveProblem(problem)
        problem
    }

    private suspend fun upload(token: String, bytes: ByteArray): String? {
        var folderProblem: String? = null
        val folder = folderId(token) { folderProblem = it } ?: return folderProblem ?: "Cartella su Drive non creata."
        val metadata = json.encodeToString(
            DriveFileMetadata.serializer(),
            DriveFileMetadata(name = "GymLog-backup-${LocalDate.now()}.json", mimeType = "application/json", parents = listOf(folder)),
        )
        val body = MultipartBody.Builder()
            .setType("multipart/related".toMediaType())
            .addPart(metadata.toRequestBody(jsonType))
            .addPart(bytes.toRequestBody("application/json".toMediaType()))
            .build()
        val problem = call(token, Request.Builder().url("$UPLOAD_URL?uploadType=multipart").post(body).build()) {
            if (it.isSuccessful) null else driveError(it)
        }
        if (problem == null) deleteOldBackups(token, folder)
        return problem
    }

    /** Le parole di Drive per un rifiuto, per esempio un'API non attivata nel progetto Google Cloud. */
    private fun driveError(response: Response): String {
        val text = runCatching { response.body?.string().orEmpty() }.getOrDefault("")
        val message = Regex("\"message\"\\s*:\\s*\"([^\"]+)\"").find(text)?.groupValues?.get(1)
        return "Drive ha risposto ${response.code}" + (message?.let { ": $it" } ?: "") + "."
    }

    private suspend fun folderId(token: String, onProblem: (String) -> Unit): String? {
        val known = prefs.getString("folder", null)
        if (known != null && exists(token, known)) return known
        val created = call(
            token,
            Request.Builder()
                .url(FILES_URL)
                .post(
                    json.encodeToString(DriveFileMetadata.serializer(), DriveFileMetadata(name = FOLDER_NAME, mimeType = FOLDER_MIME))
                        .toRequestBody(jsonType),
                )
                .build(),
        ) {
            if (it.isSuccessful) json.decodeFromString(DriveFile.serializer(), it.body!!.string()).id
            else { onProblem(driveError(it)); null }
        } ?: return null
        prefs.edit().putString("folder", created).apply()
        return created
    }

    // la cartella potrebbe essere stata cancellata da Drive
    private suspend fun exists(token: String, id: String): Boolean =
        call(token, Request.Builder().url("$FILES_URL/$id?fields=id,trashed").build()) {
            it.isSuccessful && !json.decodeFromString(DriveFile.serializer(), it.body!!.string()).trashed
        }

    private suspend fun deleteOldBackups(token: String, folder: String) {
        val url = FILES_URL.toHttpUrl().newBuilder()
            .addQueryParameter("q", "'$folder' in parents and trashed = false")
            .addQueryParameter("orderBy", "createdTime desc")
            .addQueryParameter("fields", "files(id)")
            .addQueryParameter("pageSize", "100")
            .build()
        val files = call(token, Request.Builder().url(url).build()) {
            if (it.isSuccessful) json.decodeFromString(DriveFileList.serializer(), it.body!!.string()).files else emptyList()
        }
        files.drop(DRIVE_KEPT_BACKUPS).forEach { file ->
            call(token, Request.Builder().url("$FILES_URL/${file.id}").delete().build()) {}
        }
    }

    private suspend fun <T> call(token: String, request: Request, block: (Response) -> T): T =
        withContext(Dispatchers.IO) {
            val authorized = request.newBuilder().header("Authorization", "Bearer $token").build()
            client.newCall(authorized).execute().use { response ->
                if (response.code == 401) throw UnauthorizedException()
                block(response)
            }
        }

    private suspend fun clearToken(token: String) {
        try {
            authorizationClient.clearToken(ClearTokenRequest.builder().setToken(token).build()).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    private class UnauthorizedException : Exception()

    companion object {
        private const val FILES_URL = "https://www.googleapis.com/drive/v3/files"
        private const val UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files"
        private const val WORK_NAME = "driveBackup"
        private val jsonType = "application/json; charset=UTF-8".toMediaType()
        private val client by lazy { OkHttpClient() }
        private val mutex = Mutex()

        /** Una volta al giorno, solo con Wi-Fi (rete non a consumo), controlla se è ora della copia settimanale. */
        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<DriveBackupWorker>(1, TimeUnit.DAYS)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build())
                    .build(),
            )
        }
    }
}

class DriveBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        (applicationContext as GymLogApp).container.drive.backUpIfDue()
        return Result.success()
    }
}

private fun AuthorizationResult.toAuthorization(): DriveAuthorization {
    val consent = pendingIntent
    val token = accessToken
    return when {
        hasResolution() && consent != null -> DriveAuthorization.NeedsConsent(consent)
        token != null -> DriveAuthorization.Granted(token)
        else -> DriveAuthorization.Failed("Google non ha dato il permesso.")
    }
}

/** I codici di errore di Google a parole; 10 vuol dire che l'app non è registrata come Google si aspetta. */
private fun describe(e: Exception): String {
    val api = e as? ApiException
    return when (api?.statusCode) {
        10 -> "Google non riconosce l'app (errore 10): controlla nome pacchetto e SHA-1 nel client OAuth Android."
        16 -> "Collegamento annullato."
        7 -> "Nessuna connessione a internet."
        null -> "Errore: ${e.javaClass.simpleName}${e.message?.let { " – $it" } ?: ""}"
        else -> "Errore Google ${api.statusCode}${api.message?.let { " – $it" } ?: ""}"
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { continuation.resume(it) }
    addOnFailureListener { continuation.resumeWithException(it) }
    addOnCanceledListener { continuation.cancel() }
}

@Serializable
private data class DriveFileMetadata(val name: String, val mimeType: String, val parents: List<String>? = null)

@Serializable private data class DriveFile(val id: String = "", val trashed: Boolean = false)

@Serializable private data class DriveFileList(val files: List<DriveFile> = emptyList())
