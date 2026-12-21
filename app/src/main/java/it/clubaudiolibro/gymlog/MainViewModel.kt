package it.clubaudiolibro.gymlog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.clubaudiolibro.gymlog.data.AppData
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
}
