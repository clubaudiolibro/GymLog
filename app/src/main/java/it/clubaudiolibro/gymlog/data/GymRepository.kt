package it.clubaudiolibro.gymlog.data

import androidx.room.withTransaction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.util.UUID

/** I sei valori di un esercizio dentro un gruppo o un allenamento. */
data class Values(
    val sets: Int? = null,
    val reps: Int? = null,
    val weight: Double? = null,
    val wuSets: Int? = null,
    val wuReps: Int? = null,
    val wuWeight: Double? = null,
)

fun HasValues.values() = Values(sets, reps, weight, wuSets, wuReps, wuWeight)

/** Dati del modulo «esercizio». */
data class ExerciseInput(
    val name: String,
    val muscleIds: Set<String> = emptySet(),
    val equipmentId: String? = null,
    val efficacy: String? = null,
    val description: String = "",
    val videoUrl: String = "",
    val notes: String = "",
)

enum class ListKind { Muscles, Equipment }

private fun newId() = UUID.randomUUID().toString()
private fun now() = Instant.now().toString()
private fun String.clean(): String? = trim().ifEmpty { null }

/**
 * Tutte le operazioni sui dati. Ogni scrittura va subito sul database (Room), e `data` si aggiorna da solo.
 * Il comportamento ricalca store.js della web app GymLog.
 */
class GymRepository(private val db: GymDatabase, scope: CoroutineScope) {
    private val dao = db.dao()

    private fun allFlows(): Flow<AppData> = combine(
        listOf(
            dao.muscles(), dao.equipment(), dao.exercises(), dao.exerciseMuscles(), dao.groups(),
            dao.groupItems(), dao.workouts(), dao.workoutItems(), dao.activityTypes(), dao.diary(),
            dao.measurements(), dao.settings(), dao.units(),
        ),
    ) { a ->
        @Suppress("UNCHECKED_CAST")
        AppData(
            muscles = a[0] as List<Muscle>,
            equipment = a[1] as List<Equipment>,
            exercises = a[2] as List<Exercise>,
            exerciseMuscles = a[3] as List<ExerciseMuscle>,
            groups = a[4] as List<ExerciseGroup>,
            groupItems = a[5] as List<GroupItem>,
            workouts = a[6] as List<Workout>,
            workoutItems = a[7] as List<WorkoutItem>,
            activityTypes = a[8] as List<ActivityType>,
            diary = a[9] as List<DiaryEntry>,
            measurements = a[10] as List<Measurement>,
            settings = (a[11] as Settings?) ?: Settings(),
            units = a[12] as List<WeightUnit>,
        )
    }

    /** Tutti i dati, aggiornati da soli a ogni modifica del database. */
    @OptIn(FlowPreview::class)
    val data: StateFlow<AppData?> = allFlows().debounce(20).stateIn(scope, SharingStarted.WhileSubscribed(5_000), null)

    /** Foto istantanea dei dati dal database (non dalla memoria): serve al backup. */
    suspend fun snapshot(): AppData = allFlows().first()

    /** Al primo avvio inserisce i gruppi muscolari e gli attrezzi iniziali. */
    suspend fun ensureSeeded() {
        if (dao.settingsCount() > 0) return
        db.withTransaction {
            dao.upsertMuscles(DEFAULT_MUSCLES.mapIndexed { i, n -> Muscle(newId(), n, (i + 1) * 10) })
            dao.upsertEquipment(DEFAULT_EQUIPMENT.mapIndexed { i, n -> Equipment(newId(), n, (i + 1) * 10) })
            dao.upsertUnits(DEFAULT_UNITS)
            dao.upsert(Settings())
        }
    }

    // ------------------------------------------------------------------ Esercizi

    suspend fun createExercise(input: ExerciseInput): String {
        val id = newId()
        val t = now()
        db.withTransaction {
            dao.upsert(
                Exercise(
                    id, input.name.trim(), input.equipmentId, input.efficacy, input.description.clean(),
                    input.videoUrl.clean(), input.notes.clean(), null, t, t,
                ),
            )
            dao.upsertLinks(input.muscleIds.map { ExerciseMuscle(id, it) })
        }
        return id
    }

    suspend fun updateExercise(old: Exercise, input: ExerciseInput) {
        db.withTransaction {
            dao.upsert(
                old.copy(
                    name = input.name.trim(), equipmentId = input.equipmentId, efficacy = input.efficacy,
                    description = input.description.clean(), videoUrl = input.videoUrl.clean(),
                    notes = input.notes.clean(), updatedAt = now(),
                ),
            )
            dao.deleteLinksOfExercise(old.id)
            dao.upsertLinks(input.muscleIds.map { ExerciseMuscle(old.id, it) })
        }
    }

    /** Aggiorna solo gli errori da evitare. */
    suspend fun updateExerciseNotes(id: String, notes: String) = dao.setExerciseNotes(id, notes.clean(), now())

    suspend fun trashExercise(e: Exercise) = dao.upsert(e.copy(deletedAt = now()))
    suspend fun restoreExercise(e: Exercise) = dao.upsert(e.copy(deletedAt = null))

    /** Eliminazione definitiva: toglie l'esercizio anche da gruppi e allenamenti. */
    suspend fun purgeExercise(id: String) = db.withTransaction {
        dao.deleteExercise(id)
        dao.deleteLinksOfExercise(id)
        dao.deleteGroupItemsOfExercise(id)
        dao.deleteWorkoutItemsOfExercise(id)
    }

    // ------------------------------------------------------------------ Liste (gruppi muscolari, attrezzi)

    suspend fun addListItem(kind: ListKind, name: String, currentMaxOrder: Int): String {
        val id = newId()
        val order = currentMaxOrder + 10
        when (kind) {
            ListKind.Muscles -> dao.upsert(Muscle(id, name.trim(), order))
            ListKind.Equipment -> dao.upsert(Equipment(id, name.trim(), order))
        }
        return id
    }

    suspend fun renameMuscle(m: Muscle, name: String) = dao.upsert(m.copy(name = name.trim()))
    suspend fun renameEquipment(e: Equipment, name: String) = dao.upsert(e.copy(name = name.trim()))

    suspend fun deleteMuscle(m: Muscle) = db.withTransaction {
        dao.delete(m)
        dao.deleteLinksOfMuscle(m.id)
    }

    suspend fun deleteEquipment(e: Equipment) = db.withTransaction {
        dao.delete(e)
        dao.clearEquipment(e.id)
    }

    // ------------------------------------------------------------------ Unità di misura

    /** Crea un'unità e la assegna subito all'esercizio. */
    suspend fun createUnitFor(exerciseId: String, name: String, symbol: String, step: Double) = db.withTransaction {
        val id = newId()
        dao.upsert(WeightUnit(id, name.trim(), symbol.trim(), step))
        dao.setExerciseUnit(exerciseId, id, now())
    }

    suspend fun updateUnit(u: WeightUnit) = dao.upsert(u)

    /** I numeri salvati non cambiano: cambia solo l'unità con cui si leggono. */
    suspend fun setExerciseUnit(exerciseId: String, unitId: String?) = dao.setExerciseUnit(exerciseId, unitId, now())

    /** false se qualche esercizio la usa ancora (e allora non elimina niente). */
    suspend fun deleteUnit(id: String): Boolean = dao.deleteUnusedUnit(id) > 0

    // ------------------------------------------------------------------ Gruppi di esercizi

    suspend fun createGroup(name: String): String {
        val id = newId()
        dao.upsert(ExerciseGroup(id, name.trim(), null, now()))
        return id
    }

    suspend fun renameGroup(g: ExerciseGroup, name: String) = dao.upsert(g.copy(name = name.trim()))
    suspend fun trashGroup(g: ExerciseGroup) = dao.upsert(g.copy(deletedAt = now()))
    suspend fun restoreGroup(g: ExerciseGroup) = dao.upsert(g.copy(deletedAt = null))

    suspend fun purgeGroup(id: String) = db.withTransaction {
        dao.deleteGroup(id)
        dao.deleteGroupItemsOfGroup(id)
        dao.deleteWorkoutItemsOfGroup(id)
    }

    suspend fun addExerciseToGroup(groupId: String, exerciseId: String, nextPosition: Int) =
        dao.upsert(GroupItem(newId(), groupId, exerciseId, nextPosition, createdAt = now()))

    suspend fun removeGroupItem(id: String) = dao.deleteGroupItem(id)

    suspend fun setGroupItemValues(id: String, v: Values) =
        dao.setGroupItemValues(id, v.sets, v.reps, v.weight, v.wuSets, v.wuReps, v.wuWeight)

    suspend fun reorderGroupItems(items: List<GroupItem>, orderedIds: List<String>) {
        val byId = items.associateBy { it.id }
        val changed = orderedIds.mapIndexedNotNull { i, id ->
            byId[id]?.takeIf { it.position != (i + 1) * 10 }?.copy(position = (i + 1) * 10)
        }
        if (changed.isNotEmpty()) dao.upsertGroupItems(changed)
    }

    // ------------------------------------------------------------------ Allenamenti

    suspend fun createWorkout(name: String, nextPosition: Int): String {
        val id = newId()
        dao.upsert(Workout(id, name.trim(), nextPosition, null, now()))
        return id
    }

    suspend fun renameWorkout(w: Workout, name: String) = dao.upsert(w.copy(name = name.trim()))
    suspend fun trashWorkout(w: Workout) = dao.upsert(w.copy(deletedAt = now()))
    suspend fun restoreWorkout(w: Workout) = dao.upsert(w.copy(deletedAt = null))

    suspend fun purgeWorkout(id: String) = db.withTransaction {
        dao.deleteWorkout(id)
        dao.deleteWorkoutItemsOfWorkout(id)
    }

    suspend fun reorderWorkouts(workouts: List<Workout>, orderedIds: List<String>) {
        val byId = workouts.associateBy { it.id }
        val changed = orderedIds.mapIndexedNotNull { i, id ->
            byId[id]?.takeIf { it.position != (i + 1) * 10 }?.copy(position = (i + 1) * 10)
        }
        if (changed.isNotEmpty()) dao.upsertWorkouts(changed)
    }

    /** Duplica: stessi gruppi (condivisi) e copie degli esercizi singoli con i loro valori. */
    suspend fun duplicateWorkout(source: Workout, sourceItems: List<WorkoutItem>, name: String, nextPosition: Int): String {
        val copyId = newId()
        db.withTransaction {
            dao.upsert(Workout(copyId, name.trim(), nextPosition, null, now()))
            dao.upsertWorkoutItems(sourceItems.map { it.copy(id = newId(), workoutId = copyId, createdAt = now()) })
        }
        return copyId
    }

    suspend fun addWorkoutItem(workoutId: String, kind: String, refId: String, nextPosition: Int) = dao.upsert(
        WorkoutItem(
            id = newId(), workoutId = workoutId, kind = kind,
            groupId = if (kind == KIND_GROUP) refId else null,
            exerciseId = if (kind == KIND_EXERCISE) refId else null,
            position = nextPosition, createdAt = now(),
        ),
    )

    suspend fun removeWorkoutItem(id: String) = dao.deleteWorkoutItem(id)

    suspend fun setWorkoutItemValues(id: String, v: Values) =
        dao.setWorkoutItemValues(id, v.sets, v.reps, v.weight, v.wuSets, v.wuReps, v.wuWeight)

    suspend fun reorderWorkoutItems(items: List<WorkoutItem>, orderedIds: List<String>) {
        val byId = items.associateBy { it.id }
        val changed = orderedIds.mapIndexedNotNull { i, id ->
            byId[id]?.takeIf { it.position != (i + 1) * 10 }?.copy(position = (i + 1) * 10)
        }
        if (changed.isNotEmpty()) dao.upsertWorkoutItems(changed)
    }

    // ------------------------------------------------------------------ Attività

    suspend fun createActivity(name: String): String {
        val id = newId()
        dao.upsert(ActivityType(id, name.trim(), null, now()))
        return id
    }

    suspend fun renameActivity(a: ActivityType, name: String) = dao.upsert(a.copy(name = name.trim()))
    suspend fun trashActivity(a: ActivityType) = dao.upsert(a.copy(deletedAt = now()))
    suspend fun restoreActivity(a: ActivityType) = dao.upsert(a.copy(deletedAt = null))

    /** Il diario conserva il nome della voce. */
    suspend fun purgeActivity(id: String) = db.withTransaction {
        dao.deleteActivity(id)
        dao.clearDiaryActivity(id)
    }

    // ------------------------------------------------------------------ Diario

    suspend fun addDiaryEntry(day: String, workout: Workout? = null, activity: ActivityType? = null, stars: Int? = null): String {
        require((workout == null) != (activity == null)) { "Serve un allenamento oppure un'attività." }
        val id = newId()
        dao.upsert(
            DiaryEntry(
                id = id, day = day, workoutId = workout?.id, activityId = activity?.id,
                name = workout?.name ?: activity!!.name, stars = stars,
                kind = if (activity != null) DIARY_ACTIVITY else DIARY_WORKOUT, createdAt = now(),
            ),
        )
        return id
    }

    suspend fun setDiaryStars(entry: DiaryEntry, stars: Int?) = dao.upsert(entry.copy(stars = stars))
    suspend fun deleteDiaryEntry(entry: DiaryEntry) = dao.delete(entry)

    // ------------------------------------------------------------------ Peso corporeo

    /** Un peso al giorno: se per quel giorno c'è già una pesata, la aggiorna. */
    suspend fun saveMeasurement(existing: Measurement?, day: String, weight: Double) {
        val t = now()
        dao.upsert(existing?.copy(weight = weight, updatedAt = t) ?: Measurement(newId(), day, weight, t, t))
    }

    suspend fun deleteMeasurement(m: Measurement) = dao.delete(m)

    // ------------------------------------------------------------------ Impostazioni e backup

    suspend fun saveSettings(s: Settings) = dao.upsert(s)

    suspend fun markBackupDone(current: Settings, at: Instant = Instant.now()) =
        dao.upsert(current.copy(lastBackupAt = at.toString()))

    /**
     * Sostituisce tutti i dati con quelli del backup, in un'unica operazione:
     * se qualcosa va storto, Room annulla tutto e i dati restano quelli di prima.
     */
    suspend fun replaceAll(d: AppData) = db.withTransaction {
        dao.clearMuscles(); dao.clearEquipmentTable(); dao.clearExercises(); dao.clearLinks(); dao.clearGroups()
        dao.clearGroupItems(); dao.clearWorkouts(); dao.clearWorkoutItems(); dao.clearActivities()
        dao.clearDiary(); dao.clearMeasurements(); dao.clearSettings(); dao.clearUnits()
        dao.upsertMuscles(d.muscles); dao.upsertEquipment(d.equipment); dao.upsertExercises(d.exercises)
        dao.upsertLinks(d.exerciseMuscles); dao.upsertGroups(d.groups); dao.upsertGroupItems(d.groupItems)
        dao.upsertWorkouts(d.workouts); dao.upsertWorkoutItems(d.workoutItems); dao.upsertActivities(d.activityTypes)
        dao.upsertDiary(d.diary); dao.upsertMeasurements(d.measurements)
        dao.upsertUnits(d.units)
        dao.upsert(d.settings.copy(id = 1))
    }
}
