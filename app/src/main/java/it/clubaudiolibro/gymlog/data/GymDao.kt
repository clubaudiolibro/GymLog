package it.clubaudiolibro.gymlog.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface GymDao {
    // ---- Letture (si aggiornano da sole quando cambia il database) ----
    @Query("SELECT * FROM muscles") fun muscles(): Flow<List<Muscle>>
    @Query("SELECT * FROM equipment") fun equipment(): Flow<List<Equipment>>
    @Query("SELECT * FROM exercises") fun exercises(): Flow<List<Exercise>>
    @Query("SELECT * FROM exercise_muscles") fun exerciseMuscles(): Flow<List<ExerciseMuscle>>
    @Query("SELECT * FROM exercise_groups") fun groups(): Flow<List<ExerciseGroup>>
    @Query("SELECT * FROM group_items") fun groupItems(): Flow<List<GroupItem>>
    @Query("SELECT * FROM workouts") fun workouts(): Flow<List<Workout>>
    @Query("SELECT * FROM workout_items") fun workoutItems(): Flow<List<WorkoutItem>>
    @Query("SELECT * FROM activity_types") fun activityTypes(): Flow<List<ActivityType>>
    @Query("SELECT * FROM diary") fun diary(): Flow<List<DiaryEntry>>
    @Query("SELECT * FROM measurements") fun measurements(): Flow<List<Measurement>>
    @Query("SELECT * FROM settings WHERE id = 1") fun settings(): Flow<Settings?>

    @Query("SELECT * FROM units") fun units(): Flow<List<WeightUnit>>

    @Query("SELECT COUNT(*) FROM settings") suspend fun settingsCount(): Int

    // ---- Scritture ----
    @Upsert suspend fun upsert(v: Muscle)
    @Upsert suspend fun upsert(v: Equipment)
    @Upsert suspend fun upsert(v: Exercise)
    @Upsert suspend fun upsert(v: ExerciseGroup)
    @Upsert suspend fun upsert(v: GroupItem)
    @Upsert suspend fun upsert(v: Workout)
    @Upsert suspend fun upsert(v: WorkoutItem)
    @Upsert suspend fun upsert(v: ActivityType)
    @Upsert suspend fun upsert(v: DiaryEntry)
    @Upsert suspend fun upsert(v: Measurement)
    @Upsert suspend fun upsert(v: Settings)
    @Upsert suspend fun upsert(v: WeightUnit)
    @Upsert suspend fun upsertUnits(v: List<WeightUnit>)
    @Upsert suspend fun upsertGroupItems(v: List<GroupItem>)
    @Upsert suspend fun upsertWorkoutItems(v: List<WorkoutItem>)
    @Upsert suspend fun upsertWorkouts(v: List<Workout>)

    @Delete suspend fun delete(v: Muscle)
    @Delete suspend fun delete(v: Equipment)
    @Delete suspend fun delete(v: Measurement)
    @Delete suspend fun delete(v: DiaryEntry)

    @Query("DELETE FROM exercises WHERE id = :id") suspend fun deleteExercise(id: String)
    @Query("DELETE FROM exercise_groups WHERE id = :id") suspend fun deleteGroup(id: String)
    @Query("DELETE FROM workouts WHERE id = :id") suspend fun deleteWorkout(id: String)
    @Query("DELETE FROM activity_types WHERE id = :id") suspend fun deleteActivity(id: String)
    @Query("DELETE FROM group_items WHERE id = :id") suspend fun deleteGroupItem(id: String)
    @Query("DELETE FROM workout_items WHERE id = :id") suspend fun deleteWorkoutItem(id: String)
    @Query("DELETE FROM group_items WHERE exerciseId = :exerciseId") suspend fun deleteGroupItemsOfExercise(exerciseId: String)
    @Query("DELETE FROM group_items WHERE groupId = :groupId") suspend fun deleteGroupItemsOfGroup(groupId: String)
    @Query("DELETE FROM workout_items WHERE exerciseId = :exerciseId") suspend fun deleteWorkoutItemsOfExercise(exerciseId: String)
    @Query("DELETE FROM workout_items WHERE groupId = :groupId") suspend fun deleteWorkoutItemsOfGroup(groupId: String)
    @Query("DELETE FROM workout_items WHERE workoutId = :workoutId") suspend fun deleteWorkoutItemsOfWorkout(workoutId: String)
    @Query("DELETE FROM exercise_muscles WHERE exerciseId = :exerciseId") suspend fun deleteLinksOfExercise(exerciseId: String)
    @Query("DELETE FROM exercise_muscles WHERE muscleId = :muscleId") suspend fun deleteLinksOfMuscle(muscleId: String)
    @Query("UPDATE exercises SET equipmentId = NULL WHERE equipmentId = :equipmentId") suspend fun clearEquipment(equipmentId: String)
    @Query("UPDATE diary SET activityId = NULL WHERE activityId = :activityId") suspend fun clearDiaryActivity(activityId: String)
    @Query("UPDATE exercises SET unitId = :unitId, updatedAt = :at WHERE id = :id") suspend fun setExerciseUnit(id: String, unitId: String?, at: String)
    /** Elimina solo se nessun esercizio (anche nel cestino) la usa; restituisce quante righe ha tolto. */
    @Query("DELETE FROM units WHERE id = :id AND NOT EXISTS (SELECT 1 FROM exercises WHERE unitId = :id)") suspend fun deleteUnusedUnit(id: String): Int
    @Upsert suspend fun upsertLinks(v: List<ExerciseMuscle>)

    // Salvataggio dei valori: si scrivono tutti e sei insieme, partendo dai valori più recenti dell'editor.
    @Query("UPDATE group_items SET sets = :sets, reps = :reps, weight = :weight, wuSets = :wuSets, wuReps = :wuReps, wuWeight = :wuWeight WHERE id = :id")
    suspend fun setGroupItemValues(id: String, sets: Int?, reps: Int?, weight: Double?, wuSets: Int?, wuReps: Int?, wuWeight: Double?)

    @Query("UPDATE workout_items SET sets = :sets, reps = :reps, weight = :weight, wuSets = :wuSets, wuReps = :wuReps, wuWeight = :wuWeight WHERE id = :id")
    suspend fun setWorkoutItemValues(id: String, sets: Int?, reps: Int?, weight: Double?, wuSets: Int?, wuReps: Int?, wuWeight: Double?)

    @Query("UPDATE exercises SET notes = :notes, updatedAt = :at WHERE id = :id")
    suspend fun setExerciseNotes(id: String, notes: String?, at: String)

    // ---- Sostituzione completa (ripristino del backup) ----
    @Query("DELETE FROM muscles") suspend fun clearMuscles()
    @Query("DELETE FROM equipment") suspend fun clearEquipmentTable()
    @Query("DELETE FROM exercises") suspend fun clearExercises()
    @Query("DELETE FROM exercise_muscles") suspend fun clearLinks()
    @Query("DELETE FROM exercise_groups") suspend fun clearGroups()
    @Query("DELETE FROM group_items") suspend fun clearGroupItems()
    @Query("DELETE FROM workouts") suspend fun clearWorkouts()
    @Query("DELETE FROM workout_items") suspend fun clearWorkoutItems()
    @Query("DELETE FROM activity_types") suspend fun clearActivities()
    @Query("DELETE FROM diary") suspend fun clearDiary()
    @Query("DELETE FROM measurements") suspend fun clearMeasurements()
    @Query("DELETE FROM units") suspend fun clearUnits()
    @Query("DELETE FROM settings") suspend fun clearSettings()
    @Upsert suspend fun upsertMuscles(v: List<Muscle>)
    @Upsert suspend fun upsertEquipment(v: List<Equipment>)
    @Upsert suspend fun upsertExercises(v: List<Exercise>)
    @Upsert suspend fun upsertGroups(v: List<ExerciseGroup>)
    @Upsert suspend fun upsertActivities(v: List<ActivityType>)
    @Upsert suspend fun upsertDiary(v: List<DiaryEntry>)
    @Upsert suspend fun upsertMeasurements(v: List<Measurement>)
}
