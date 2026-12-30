package it.clubaudiolibro.gymlog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.clubaudiolibro.gymlog.data.ActivityType
import it.clubaudiolibro.gymlog.data.AppData
import it.clubaudiolibro.gymlog.data.DiaryEntry
import it.clubaudiolibro.gymlog.data.Equipment
import android.net.Uri
import it.clubaudiolibro.gymlog.backup.BackupException
import it.clubaudiolibro.gymlog.backup.BackupFile
import it.clubaudiolibro.gymlog.domain.TrashItem
import it.clubaudiolibro.gymlog.domain.TrashType
import it.clubaudiolibro.gymlog.domain.trashItems
import it.clubaudiolibro.gymlog.data.Measurement
import it.clubaudiolibro.gymlog.data.Exercise
import it.clubaudiolibro.gymlog.data.ExerciseInput
import it.clubaudiolibro.gymlog.data.ExerciseGroup
import it.clubaudiolibro.gymlog.data.GroupItem
import it.clubaudiolibro.gymlog.data.KIND_EXERCISE
import it.clubaudiolibro.gymlog.data.KIND_GROUP
import it.clubaudiolibro.gymlog.data.ListKind
import it.clubaudiolibro.gymlog.data.Values
import it.clubaudiolibro.gymlog.timer.RestTimer
import it.clubaudiolibro.gymlog.data.Workout
import it.clubaudiolibro.gymlog.data.WorkoutItem
import it.clubaudiolibro.gymlog.data.WeightUnit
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
    val timer: RestTimer = c.timer

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    /** Messaggi brevi da mostrare in basso («Stelline salvate»). */
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun say(text: String) { _messages.tryEmit(text) }

    /** Esegue un'operazione sui dati; se fallisce avvisa e lascia tutto com'era. */
    fun run(ok: String? = null, onError: () -> Unit = {}, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                if (ok != null) say(ok)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                say("Operazione non riuscita. Riprova.")
                onError()
            }
        }
    }

    private val repo get() = c.repo

    // ---- Esercizi
    fun saveExercise(existing: Exercise?, input: ExerciseInput, onError: () -> Unit = {}, onDone: () -> Unit) = run(if (existing == null) "Esercizio creato" else "Modifiche salvate", onError) {
        if (existing == null) repo.createExercise(input) else repo.updateExercise(existing, input)
        onDone()
    }

    fun trashExercise(e: Exercise, onError: () -> Unit = {}, onDone: () -> Unit) = run("Esercizio spostato nel cestino", onError) {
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

    // ---- Unità di misura
    fun setExerciseUnit(exerciseId: String, unitId: String?) = run { repo.setExerciseUnit(exerciseId, unitId) }
    fun createUnitFor(exerciseId: String, name: String, symbol: String, step: Double) = run { repo.createUnitFor(exerciseId, name, symbol, step) }
    fun updateUnit(u: WeightUnit) = run("Unità salvata") { repo.updateUnit(u) }
    fun deleteUnit(u: WeightUnit) = run { say(if (repo.deleteUnit(u.id)) "Unità eliminata" else "Qualche esercizio usa ancora «${u.symbol}»: cambia prima la sua unità.") }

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

    // ---- Timer di riposo: preset
    /** Salva i preset (secondi, da 1 s a 60 min, senza doppioni, in ordine). Ne serve almeno uno. */
    fun saveTimerPresets(list: List<Int>) = run {
        val d = data.value ?: return@run
        val clean = list.filter { it in 1..3600 }.distinct().sorted()
        if (clean.isEmpty()) { say("Serve almeno un preset."); return@run }
        repo.saveSettings(d.settings.copy(timerPresets = clean))
    }

    // ---- Diario (dall'esecuzione): crea la voce di oggi e dà l'id per le stelline
    fun completeWorkout(w: Workout, day: String, onError: () -> Unit = {}, onDone: (String) -> Unit) = run(onError = onError) {
        val id = repo.addDiaryEntry(day, workout = w)
        onDone(id)
    }

    fun setDiaryStars(entryId: String, stars: Int?) = run("Stelline salvate") {
        val entry = data.value?.diary?.firstOrNull { it.id == entryId } ?: repo.snapshot().diary.first { it.id == entryId }
        repo.setDiaryStars(entry, stars)
    }

    fun addActivityEntry(day: String, a: ActivityType) = run("Attività aggiunta") { repo.addDiaryEntry(day, activity = a) }

    fun deleteDiaryEntry(entry: DiaryEntry) = run("Voce eliminata") { repo.deleteDiaryEntry(entry) }

    // ---- Peso corporeo
    /** Un peso al giorno: se per quel giorno c'è già una pesata la aggiorna. */
    fun saveMeasurement(day: String, weight: Double, onDone: () -> Unit = {}) = run("Peso salvato") {
        val existing = (data.value ?: repo.snapshot()).measurements.firstOrNull { it.day == day }
        repo.saveMeasurement(existing, day, weight)
        onDone()
    }

    fun deleteMeasurement(m: Measurement) = run("Peso eliminato") { repo.deleteMeasurement(m) }

    // ---- Cestino
    fun restoreTrash(t: TrashItem) = run("«${t.name}» ripristinato") {
        val d = repo.snapshot()
        when (t.type) {
            TrashType.Exercise -> repo.restoreExercise(d.exercises.first { it.id == t.id })
            TrashType.Group -> repo.restoreGroup(d.groups.first { it.id == t.id })
            TrashType.Workout -> repo.restoreWorkout(d.workouts.first { it.id == t.id })
            TrashType.Activity -> repo.restoreActivity(d.activityTypes.first { it.id == t.id })
        }
    }

    private suspend fun purge(t: TrashItem) = when (t.type) {
        TrashType.Exercise -> repo.purgeExercise(t.id)
        TrashType.Group -> repo.purgeGroup(t.id)
        TrashType.Workout -> repo.purgeWorkout(t.id)
        TrashType.Activity -> repo.purgeActivity(t.id)
    }

    fun purgeTrash(t: TrashItem) = run("Eliminato definitivamente") { purge(t) }

    fun emptyTrash() = run("Cestino svuotato") { for (t in repo.snapshot().trashItems()) purge(t) }

    // ---- Backup
    private val backups get() = c.backups
    val appVersion: String get() = backups.appVersion
    fun backupJsonName() = backups.suggestedJsonName()
    fun backupCsvName() = backups.suggestedCsvName()

    /** Esegue un lavoro sui file: i messaggi di errore dei backup sono già scritti per l'utente. */
    private fun file(ok: String?, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                if (ok != null) say(ok)
            } catch (e: CancellationException) {
                throw e
            } catch (e: BackupException) {
                say(e.message ?: "Operazione non riuscita.")
            } catch (e: Exception) {
                say("Operazione non riuscita. Riprova.")
            }
        }
    }

    fun exportBackup(uri: Uri) = file("Backup salvato") { backups.exportJson(uri) }
    fun exportCsv(uri: Uri) = file("Tabella per Excel salvata") { backups.exportCsv(uri) }
    fun readBackup(uri: Uri, onRead: (BackupFile) -> Unit) = file(null) { onRead(backups.read(uri)) }
    fun restoreBackup(f: BackupFile, onDone: (String) -> Unit) = file(null) { onDone(backups.restore(f)) }

    /** Backup automatico su Google Drive (lo stato resta solo su questo telefono). */
    val drive get() = c.drive
}
