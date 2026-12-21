package it.clubaudiolibro.gymlog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.clubaudiolibro.gymlog.data.ActivityType
import it.clubaudiolibro.gymlog.data.AppData
import it.clubaudiolibro.gymlog.data.Equipment
import it.clubaudiolibro.gymlog.data.Exercise
import it.clubaudiolibro.gymlog.data.ExerciseInput
import it.clubaudiolibro.gymlog.data.ListKind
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
}
