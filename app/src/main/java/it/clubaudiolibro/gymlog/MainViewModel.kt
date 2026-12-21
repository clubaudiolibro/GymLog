package it.clubaudiolibro.gymlog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.clubaudiolibro.gymlog.data.ActivityType
import it.clubaudiolibro.gymlog.data.AppData
import it.clubaudiolibro.gymlog.data.Equipment
import it.clubaudiolibro.gymlog.data.Exercise
import it.clubaudiolibro.gymlog.data.ExerciseInput
import it.clubaudiolibro.gymlog.data.ExerciseGroup
import it.clubaudiolibro.gymlog.data.GroupItem
import it.clubaudiolibro.gymlog.data.KIND_EXERCISE
import it.clubaudiolibro.gymlog.data.KIND_GROUP
import it.clubaudiolibro.gymlog.data.ListKind
import it.clubaudiolibro.gymlog.data.Values
import it.clubaudiolibro.gymlog.data.Workout
import it.clubaudiolibro.gymlog.data.WorkoutItem
import it.clubaudiolibro.gymlog.domain.activeWorkouts
import it.clubaudiolibro.gymlog.domain.itemsOfGroup
import it.clubaudiolibro.gymlog.domain.itemsOfWorkout
import it.clubaudiolibro.gymlog.data.Muscle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

/** Stato dell'app e operazioni, condivisi da tutte le schermate. */
class MainViewModel(private val c: AppContainer) : ViewModel() {
    val data: StateFlow<AppData?> = c.repo.data
    val prefs = c.prefs

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    /** Messaggi brevi da mostrare in basso («Stelline salvate»). */
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun say(text: String) { _messages.tryEmit(text) }

    /** Esegue un'operazione sui dati; se fallisce avvisa e lascia tutto com'era. */
    fun run(ok: String? = null, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                if (ok != null) say(ok)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                say("Operazione non riuscita. Riprova.")
            }
        }
    }

    private val repo get() = c.repo

    // ---- Esercizi
    fun saveExercise(existing: Exercise?, input: ExerciseInput, onDone: () -> Unit) = run(if (existing == null) "Esercizio creato" else "Modifiche salvate") {
        if (existing == null) repo.createExercise(input) else repo.updateExercise(existing, input)
        onDone()
    }

    fun trashExercise(e: Exercise, onDone: () -> Unit) = run("Esercizio spostato nel cestino") {
        repo.trashExercise(e)
        onDone()
    }

    // ---- Liste: gruppi muscolari e attrezzi
    fun addListItem(kind: ListKind, name: String, onDone: (String) -> Unit = {}) = run {
        val d = data.value ?: return@run
        val max = if (kind == ListKind.Muscles) d.muscles.maxOfOrNull { it.sortOrder } else d.equipment.maxOfOrNull { it.sortOrder }
        onDone(repo.addListItem(kind, name, max ?: 0))
    }

    fun renameMuscle(m: Muscle, name: String) = run { repo.renameMuscle(m, name) }
    fun renameEquipment(e: Equipment, name: String) = run { repo.renameEquipment(e, name) }
    fun deleteMuscle(m: Muscle) = run("Eliminato") { repo.deleteMuscle(m) }
    fun deleteEquipment(e: Equipment) = run("Eliminato") { repo.deleteEquipment(e) }

    // ---- Attività
    fun createActivity(name: String) = run("Attività aggiunta") { repo.createActivity(name) }
    fun renameActivity(a: ActivityType, name: String) = run { repo.renameActivity(a, name) }
    fun trashActivity(a: ActivityType) = run("Attività spostata nel cestino") { repo.trashActivity(a) }

    // ---- Valori (serie, ripetizioni, peso, riscaldamento): si salvano subito
    fun setGroupItemValues(id: String, v: Values) = run { repo.setGroupItemValues(id, v) }
    fun setWorkoutItemValues(id: String, v: Values) = run { repo.setWorkoutItemValues(id, v) }
    fun updateExerciseNotes(exerciseId: String, notes: String) = run { repo.updateExerciseNotes(exerciseId, notes) }

    // ---- Gruppi di esercizi
    fun createGroup(name: String, onDone: (String) -> Unit) = run { onDone(repo.createGroup(name)) }
    fun renameGroup(g: ExerciseGroup, name: String) = run { repo.renameGroup(g, name) }
    fun trashGroup(g: ExerciseGroup, onDone: () -> Unit) = run("Gruppo spostato nel cestino") { repo.trashGroup(g); onDone() }

    fun addExerciseToGroup(groupId: String, exerciseId: String) = run {
        val d = data.value ?: return@run
        val pos = (d.groupItems.filter { it.groupId == groupId }.maxOfOrNull { it.position } ?: 0) + 10
        repo.addExerciseToGroup(groupId, exerciseId, pos)
    }

    fun removeGroupItem(id: String) = run { repo.removeGroupItem(id) }
    fun reorderGroupItems(groupId: String, orderedIds: List<String>) = run {
        val d = data.value ?: return@run
        repo.reorderGroupItems(d.itemsOfGroup(groupId), orderedIds)
    }

    // ---- Allenamenti
    fun createWorkout(name: String, onDone: (String) -> Unit) = run {
        val d = data.value ?: return@run
        onDone(repo.createWorkout(name, (d.workouts.maxOfOrNull { it.position } ?: 0) + 10))
    }

    fun renameWorkout(w: Workout, name: String) = run { repo.renameWorkout(w, name) }
    fun trashWorkout(w: Workout, onDone: () -> Unit) = run("Allenamento spostato nel cestino") { repo.trashWorkout(w); onDone() }

    fun duplicateWorkout(w: Workout, name: String, onDone: (String) -> Unit) = run("Allenamento duplicato") {
        val d = data.value ?: return@run
        val pos = (d.workouts.maxOfOrNull { it.position } ?: 0) + 10
        onDone(repo.duplicateWorkout(w, d.workoutItems.filter { it.workoutId == w.id }, name, pos))
    }

    fun reorderWorkouts(orderedIds: List<String>) = run {
        val d = data.value ?: return@run
        repo.reorderWorkouts(d.activeWorkouts(), orderedIds)
    }

    fun addWorkoutItem(workoutId: String, kind: String, refId: String) = run {
        val d = data.value ?: return@run
        val pos = (d.workoutItems.filter { it.workoutId == workoutId }.maxOfOrNull { it.position } ?: 0) + 10
        require(kind == KIND_GROUP || kind == KIND_EXERCISE)
        repo.addWorkoutItem(workoutId, kind, refId, pos)
    }

    fun removeWorkoutItem(id: String) = run { repo.removeWorkoutItem(id) }
    fun reorderWorkoutItems(workoutId: String, orderedIds: List<String>) = run {
        val d = data.value ?: return@run
        repo.reorderWorkoutItems(d.itemsOfWorkout(workoutId), orderedIds)
    }
}
