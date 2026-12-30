package it.clubaudiolibro.gymlog.backup

import it.clubaudiolibro.gymlog.data.*
import it.clubaudiolibro.gymlog.domain.Fmt
import it.clubaudiolibro.gymlog.domain.byNameComparator
import it.clubaudiolibro.gymlog.domain.unitOf
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import java.time.Instant
import java.time.LocalDate

const val BACKUP_APP = "gymlog"
/**
 * 1 = solo kg; 2 = unità di misura. I file 1 si leggono ancora; le versioni dell'app che conoscono solo l'1
 * rifiutano il 2 (altrimenti mostrerebbero come kg i numeri in altre unità).
 */
const val BACKUP_FORMAT = 2

/** Impostazioni nel file: i preset del timer (la data dell'ultimo backup resta quella del telefono). */
@Serializable
data class BackupSettings(val timerPresets: List<Int> = DEFAULT_TIMER_PRESETS)

@Serializable
data class BackupData(
    val muscles: List<Muscle> = emptyList(),
    val equipment: List<Equipment> = emptyList(),
    val activityTypes: List<ActivityType> = emptyList(),
    val exercises: List<Exercise> = emptyList(),
    val exerciseMuscles: List<ExerciseMuscle> = emptyList(),
    val groups: List<ExerciseGroup> = emptyList(),
    val groupItems: List<GroupItem> = emptyList(),
    val workouts: List<Workout> = emptyList(),
    val workoutItems: List<WorkoutItem> = emptyList(),
    val diary: List<DiaryEntry> = emptyList(),
    val measurements: List<Measurement> = emptyList(),
    val settings: BackupSettings = BackupSettings(),
    val units: List<WeightUnit> = DEFAULT_UNITS,
)

@Serializable
data class BackupFile(
    val app: String = BACKUP_APP,
    val format: Int = BACKUP_FORMAT,
    val createdAt: String,
    val appVersion: String,
    val schemaVersion: Int,
    val counts: Map<String, Int> = emptyMap(),
    val data: BackupData,
)

/** Errore con un messaggio già pronto da mostrare. */
class BackupException(message: String) : Exception(message)

@OptIn(ExperimentalSerializationApi::class)
object BackupCodec {
    private val json = Json {
        namingStrategy = JsonNamingStrategy.SnakeCase
        prettyPrint = true
        prettyPrintIndent = " "
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    fun counts(d: BackupData): Map<String, Int> = mapOf(
        "exercises" to d.exercises.size, "groups" to d.groups.size, "workouts" to d.workouts.size,
        "diary" to d.diary.size, "activity_types" to d.activityTypes.size, "measurements" to d.measurements.size,
        "muscles" to d.muscles.size, "equipment" to d.equipment.size,
    )

    fun toBackupData(a: AppData) = BackupData(
        a.muscles, a.equipment, a.activityTypes, a.exercises, a.exerciseMuscles, a.groups, a.groupItems,
        a.workouts, a.workoutItems, a.diary, a.measurements, BackupSettings(a.settings.timerPresets), a.units,
    )

    /** Dati del backup → dati dell'app. `lastBackupAt` è quello del telefono (non viene dal file). */
    fun toAppData(d: BackupData, lastBackupAt: String?) = AppData(
        muscles = d.muscles, equipment = d.equipment, exercises = d.exercises,
        exerciseMuscles = d.exerciseMuscles, groups = d.groups, groupItems = d.groupItems,
        workouts = d.workouts, workoutItems = d.workoutItems, activityTypes = d.activityTypes,
        diary = d.diary, measurements = d.measurements,
        settings = Settings(1, d.settings.timerPresets.ifEmpty { DEFAULT_TIMER_PRESETS }, lastBackupAt),
        units = d.units,
    )

    fun encode(a: AppData, appVersion: String, now: Instant = Instant.now()): String {
        val data = toBackupData(a)
        return json.encodeToString(
            BackupFile.serializer(),
            BackupFile(createdAt = now.toString(), appVersion = appVersion, schemaVersion = SCHEMA_VERSION, counts = counts(data), data = data),
        )
    }

    /** Legge e controlla un file di backup; in caso di problemi lancia BackupException con un messaggio chiaro. */
    fun decode(text: String): BackupFile {
        val file = try {
            json.decodeFromString(BackupFile.serializer(), text)
        } catch (e: SerializationException) {
            throw BackupException(
                if (looksLikeOurFile(text)) "Il file di backup è rovinato." else "Il file non è un backup di GymLog (non si riesce a leggerlo).",
            )
        } catch (e: IllegalArgumentException) {
            throw BackupException("Il file non è un backup di GymLog (non si riesce a leggerlo).")
        }
        if (file.app != BACKUP_APP) throw BackupException("Il file non è un backup di GymLog.")
        if (file.format !in 1..BACKUP_FORMAT) {
            throw BackupException("Questo backup è stato creato da una versione di GymLog più recente: aggiorna l'app e riprova.")
        }
        validate(file.data)
        return file
    }

    private fun looksLikeOurFile(text: String) = text.contains("\"gymlog\"")

    /** Controlli di coerenza: meglio rifiutare un file strano che far partire l'app con dati sbagliati. */
    private fun validate(d: BackupData) {
        fun bad(): Nothing = throw BackupException("Il file di backup è rovinato.")
        try {
            d.diary.forEach { LocalDate.parse(it.day); if (it.stars != null && it.stars !in 1..5) bad() }
            d.measurements.forEach { LocalDate.parse(it.day) }
        } catch (e: java.time.DateTimeException) {
            bad()
        }
        if (d.diary.any { it.kind != DIARY_WORKOUT && it.kind != DIARY_ACTIVITY }) bad()
        if (d.workoutItems.any { it.kind != KIND_GROUP && it.kind != KIND_EXERCISE }) bad()
        if (d.exercises.any { it.efficacy != null && it.efficacy !in setOf("bassa", "media", "alta") }) bad()
        val unitIds = d.units.map { it.id }.toSet()
        if (d.units.any { it.symbol.isBlank() || !(it.step > 0) }) bad()
        if (d.exercises.any { it.unitId != null && it.unitId !in unitIds }) bad()
        if (d.settings.timerPresets.any { it <= 0 }) bad()
    }
}

/** Tabella per Excel (solo da leggere): separatore ";", UTF-8 con BOM, numeri con la virgola. */
object CsvExport {
    private fun cell(v: Any?): String {
        if (v == null) return ""
        var s = v.toString()
        if (s.isNotEmpty() && s[0] in "=+-@") s = "'$s" // Excel non lo tratta come formula
        if (s.any { it == '"' || it == ';' || it == '\r' || it == '\n' }) s = "\"" + s.replace("\"", "\"\"") + "\""
        return s
    }

    private fun line(vararg cells: Any?) = cells.joinToString(";") { cell(it) }
    private fun num(v: Number?): String = when (v) {
        null -> ""
        is Double -> Fmt.kg(v)
        else -> v.toString()
    }

    fun build(a: AppData): String {
        val out = mutableListOf<String>()
        fun nameOf(list: List<Pair<String, String>>, id: String?) = list.firstOrNull { it.first == id }?.second ?: ""
        val exNames = a.exercises.map { it.id to it.name }
        val groupNames = a.groups.map { it.id to it.name }
        val trashed = { deleted: String? -> if (deleted != null) "sì" else "" }

        out += "DIARIO"
        out += line("Data", "Tipo", "Nome", "Stelline")
        for (d in a.diary.sortedWith(compareByDescending<DiaryEntry> { it.day }.thenByDescending { it.createdAt })) {
            out += line(Fmt.date(d.day), if (d.isActivity) "Attività" else "Allenamento", d.name, d.stars ?: "")
        }
        out += ""; out += "PESO CORPOREO"
        out += line("Data", "Peso (kg)")
        for (m in a.measurements.sortedByDescending { it.day }) out += line(Fmt.date(m.day), num(m.weight))

        out += ""; out += "ESERCIZI"
        out += line("Nome", "Gruppi muscolari", "Attrezzo", "Efficacia", "Come si esegue", "Video", "Errori da evitare", "Nel cestino")
        for (e in a.exercises.sortedWith(compareBy(byNameComparator) { it.name })) {
            val ids = a.exerciseMuscles.filter { it.exerciseId == e.id }.map { it.muscleId }.toSet()
            val muscles = a.muscles.sortedBy { it.sortOrder }.filter { it.id in ids }.joinToString(", ") { it.name }
            out += line(e.name, muscles, a.equipment.firstOrNull { it.id == e.equipmentId }?.name ?: "", e.efficacy ?: "",
                e.description, e.videoUrl, e.notes, trashed(e.deletedAt))
        }

        val head = arrayOf("Serie", "Ripetizioni", "Peso", "Unità", "Risc. serie", "Risc. ripetizioni", "Risc. peso")
        val symbols = a.exercises.associate { it.id to a.unitOf(it).symbol }
        fun values(v: HasValues, exerciseId: String?) = arrayOf(
            num(v.sets), num(v.reps), num(v.weight), if (v.weight != null || v.wuWeight != null) symbols[exerciseId] ?: "" else "",
            num(v.wuSets), num(v.wuReps), num(v.wuWeight),
        )

        out += ""; out += "GRUPPI DI ESERCIZI"
        out += line("Gruppo", "Esercizio", *head, "Nel cestino")
        for (g in a.groups.sortedWith(compareBy(byNameComparator) { it.name })) {
            for (it in a.groupItems.filter { it.groupId == g.id }.sortedBy { it.position }) {
                out += line(g.name, nameOf(exNames, it.exerciseId), *values(it, it.exerciseId), trashed(g.deletedAt))
            }
        }

        out += ""; out += "ALLENAMENTI"
        out += line("Allenamento", "Elemento", "Tipo", *head, "Nel cestino")
        for (w in a.workouts.sortedBy { it.position }) {
            for (it in a.workoutItems.filter { it.workoutId == w.id }.sortedBy { it.position }) {
                val isGroup = it.kind == KIND_GROUP
                out += line(
                    w.name, if (isGroup) nameOf(groupNames, it.groupId) else nameOf(exNames, it.exerciseId),
                    if (isGroup) "Gruppo" else "Esercizio",
                    *(if (isGroup) Array(head.size) { "" } else values(it, it.exerciseId)), trashed(w.deletedAt),
                )
            }
        }
        return "\uFEFF" + out.joinToString("\r\n") + "\r\n"
    }
}
