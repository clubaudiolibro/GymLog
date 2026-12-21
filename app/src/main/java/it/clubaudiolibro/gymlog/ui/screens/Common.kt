package it.clubaudiolibro.gymlog.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.clubaudiolibro.gymlog.MainViewModel
import it.clubaudiolibro.gymlog.data.AppData
import java.time.LocalDate

/** Mostra la schermata quando i dati sono stati letti dal database (pochi millisecondi). */
@Composable
fun WithData(vm: MainViewModel, content: @Composable (AppData) -> Unit) {
    val d by vm.data.collectAsStateWithLifecycle()
    val data = d
    if (data == null) Box(Modifier.fillMaxSize()) else content(data)
}

/** Il giorno di oggi, ricontrollato ogni volta che si torna nell'app (può essere rimasta aperta da ieri). */
@Composable
fun rememberToday(clock: () -> LocalDate = LocalDate::now): LocalDate {
    var today by remember { mutableStateOf(clock()) }
    LifecycleStartEffect(Unit) {
        today = clock()
        onStopOrDispose { }
    }
    return today
}

/** Colonna a tutto schermo sotto la barra di stato. */
@Composable
fun ScreenColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding(), content = content)
}
