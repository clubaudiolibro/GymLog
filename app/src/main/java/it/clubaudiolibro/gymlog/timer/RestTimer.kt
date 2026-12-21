package it.clubaudiolibro.gymlog.timer

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Stato del timer di riposo. Si basa sull'ORARIO DI FINE (SystemClock.elapsedRealtime), non su un conteggio:
 * nessun lavoro continuo, il tempo che manca si calcola solo quando serve (e l'interfaccia lo chiede una volta al secondo,
 * solo mentre è visibile).
 */
data class TimerState(
    /** Istante di fine (elapsedRealtime, ms); 0 = timer non partito. */
    val endAt: Long = 0L,
    /** Durata totale in ms (cresce con +30). */
    val totalMs: Long = 0L,
    /** Vero quando il tempo è finito e non è stato ancora chiuso. */
    val finished: Boolean = false,
) {
    val running: Boolean get() = endAt > 0L && !finished
}

class RestTimer(private val clock: () -> Long = { SystemClock.elapsedRealtime() }) {
    private val _state = MutableStateFlow(TimerState())
    val state: StateFlow<TimerState> = _state.asStateFlow()

    /** Millisecondi che mancano (0 se fermo o finito). */
    fun remainingMs(s: TimerState = _state.value): Long = if (s.running) (s.endAt - clock()).coerceAtLeast(0L) else 0L

    fun start(seconds: Int) {
        require(seconds > 0)
        _state.value = TimerState(endAt = clock() + seconds * 1000L, totalMs = seconds * 1000L)
    }

    /** Aggiunge (o toglie) secondi a un timer in corso; se è fermo o finito ne fa partire uno di `seconds`. */
    fun add(seconds: Int) {
        val s = _state.value
        if (!s.running) {
            if (seconds > 0) start(seconds)
            return
        }
        val newEnd = (s.endAt + seconds * 1000L).coerceAtLeast(clock() + 1000L)
        _state.value = s.copy(endAt = newEnd, totalMs = (s.totalMs + seconds * 1000L).coerceAtLeast(1000L))
    }

    fun stop() { _state.value = TimerState() }

    /** Segna come finito un timer scaduto (chiamato dall'interfaccia quando vede il tempo a zero). */
    fun finishIfDue() {
        val s = _state.value
        if (s.running && s.endAt - clock() <= 0L) _state.value = s.copy(finished = true)
    }
}
