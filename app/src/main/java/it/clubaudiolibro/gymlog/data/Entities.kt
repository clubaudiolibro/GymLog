package it.clubaudiolibro.gymlog.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/*
 * Tabelle del database. Le stesse classi finiscono nel file di backup (JSON con chiavi in snake_case),
 * così database e backup non possono andare fuori sincrono.
 * Le date dei giorni sono testo "AAAA-MM-GG"; gli istanti sono testo ISO-8601 (UTC).
 */

@Entity(tableName = "muscles")
@Serializable
data class Muscle(@PrimaryKey val id: String, val name: String, val sortOrder: Int)

@Entity(tableName = "equipment")
@Serializable
data class Equipment(@PrimaryKey val id: String, val name: String, val sortOrder: Int)

/** Unità di misura creata da te (es. «PS», il numero del peso sulla macchina). I chilogrammi non sono in tabella: sono [KG]. */
@Entity(tableName = "units")
@Serializable
data class WeightUnit(
    @PrimaryKey val id: String,
    val name: String,
    /** Sigla mostrata accanto al numero. */
    val symbol: String,
    /** Di quanto cambiano − e +. */
    val step: Double,
)

/** Unità di partenza, usata dagli esercizi con `unitId` nullo. */
val KG = WeightUnit("kg", "Chilogrammi", "kg", 2.5)

/** Unità già pronte (anche per chi aggiorna l'app o ripristina un backup precedente alle unità). */
val DEFAULT_UNITS = listOf(WeightUnit("ps", "Peso", "PS", 1.0))

@Entity(tableName = "exercises")
@Serializable
data class Exercise(
    @PrimaryKey val id: String,
    val name: String,
    val equipmentId: String? = null,
    /** "bassa", "media" o "alta". */
    val efficacy: String? = null,
    /** Come si esegue. */
    val description: String? = null,
    val videoUrl: String? = null,
    /** Errori da evitare. */
    val notes: String? = null,
    val deletedAt: String? = null,
    val createdAt: String,
    val updatedAt: String,
    /** Unità del peso in tutti i gruppi e allenamenti; null = kg. */
    val unitId: String? = null,
)

@Entity(tableName = "exercise_muscles", primaryKeys = ["exerciseId", "muscleId"])
@Serializable
data class ExerciseMuscle(val exerciseId: String, val muscleId: String)

@Entity(tableName = "exercise_groups")
@Serializable
data class ExerciseGroup(
    @PrimaryKey val id: String,
    val name: String,
    val deletedAt: String? = null,
    val createdAt: String,
)

/** Serie, ripetizioni, peso (uno solo per tutte le serie) e riscaldamento facoltativo. */
interface HasValues {
    val sets: Int?
    val reps: Int?
    val weight: Double?
    val wuSets: Int?
    val wuReps: Int?
    val wuWeight: Double?
}

val HasValues.hasWarmup: Boolean get() = wuSets != null || wuReps != null || wuWeight != null

@Entity(tableName = "group_items")
@Serializable
data class GroupItem(
    @PrimaryKey val id: String,
    val groupId: String,
    val exerciseId: String,
    val position: Int,
    override val sets: Int? = null,
    override val reps: Int? = null,
    override val weight: Double? = null,
    override val wuSets: Int? = null,
    override val wuReps: Int? = null,
    override val wuWeight: Double? = null,
    val createdAt: String,
) : HasValues

@Entity(tableName = "workouts")
@Serializable
data class Workout(
    @PrimaryKey val id: String,
    val name: String,
    val position: Int,
    val deletedAt: String? = null,
    val createdAt: String,
)

const val KIND_GROUP = "group"
const val KIND_EXERCISE = "exercise"

/** Elemento di un allenamento: un gruppo (valori condivisi) oppure un esercizio singolo (valori propri). */
@Entity(tableName = "workout_items")
@Serializable
data class WorkoutItem(
    @PrimaryKey val id: String,
    val workoutId: String,
    val kind: String,
    val groupId: String? = null,
    val exerciseId: String? = null,
    val position: Int,
    override val sets: Int? = null,
    override val reps: Int? = null,
    override val weight: Double? = null,
    override val wuSets: Int? = null,
    override val wuReps: Int? = null,
    override val wuWeight: Double? = null,
    val createdAt: String,
) : HasValues

@Entity(tableName = "activity_types")
@Serializable
data class ActivityType(
    @PrimaryKey val id: String,
    val name: String,
    val deletedAt: String? = null,
    val createdAt: String,
)

const val DIARY_WORKOUT = "workout"
const val DIARY_ACTIVITY = "activity"

@Entity(tableName = "diary")
@Serializable
data class DiaryEntry(
    @PrimaryKey val id: String,
    /** "AAAA-MM-GG" */
    val day: String,
    val workoutId: String? = null,
    val activityId: String? = null,
    /** Nome salvato al momento: resta anche se l'allenamento viene eliminato. */
    val name: String,
    val stars: Int? = null,
    /** "workout" o "activity". */
    val kind: String,
    val createdAt: String,
) {
    val isActivity: Boolean get() = kind == DIARY_ACTIVITY
}

@Entity(tableName = "measurements")
@Serializable
data class Measurement(
    @PrimaryKey val id: String,
    val day: String,
    val weight: Double,
    val createdAt: String,
    val updatedAt: String,
)

/** Impostazioni: una sola riga (id = 1). */
@Entity(tableName = "settings")
@Serializable
data class Settings(
    @PrimaryKey val id: Int = 1,
    val timerPresets: List<Int> = DEFAULT_TIMER_PRESETS,
    /** Istante dell'ultimo backup (ISO-8601) o null. */
    val lastBackupAt: String? = null,
)

val DEFAULT_TIMER_PRESETS = listOf(60, 90, 120)

val DEFAULT_MUSCLES = listOf(
    "Petto", "Dorso", "Spalle", "Bicipiti", "Tricipiti", "Quadricipiti", "Femorali",
    "Glutei", "Adduttori", "Abduttori", "Polpacci", "Addome", "Lombari",
)
val DEFAULT_EQUIPMENT = listOf(
    "Manubri", "Kettlebell", "Bilanciere dritto", "Bilanciere EZ", "Panca multifunzione",
    "Lat machine", "Leg extension", "Panca inclinabile", "Sbarra per trazioni", "Corpo libero",
)

/** Tutti i dati dell'app in memoria: è anche il contenuto del backup. */
data class AppData(
    val muscles: List<Muscle> = emptyList(),
    val equipment: List<Equipment> = emptyList(),
    val exercises: List<Exercise> = emptyList(),
    val exerciseMuscles: List<ExerciseMuscle> = emptyList(),
    val groups: List<ExerciseGroup> = emptyList(),
    val groupItems: List<GroupItem> = emptyList(),
    val workouts: List<Workout> = emptyList(),
    val workoutItems: List<WorkoutItem> = emptyList(),
    val activityTypes: List<ActivityType> = emptyList(),
    val diary: List<DiaryEntry> = emptyList(),
    val measurements: List<Measurement> = emptyList(),
    val settings: Settings = Settings(),
    val units: List<WeightUnit> = DEFAULT_UNITS,
)
