package it.clubaudiolibro.gymlog.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.clubaudiolibro.gymlog.MainViewModel
import it.clubaudiolibro.gymlog.data.AppData

/** Mostra la schermata quando i dati sono stati letti dal database (pochi millisecondi). */
@Composable
fun WithData(vm: MainViewModel, content: @Composable (AppData) -> Unit) {
    val d by vm.data.collectAsStateWithLifecycle()
    val data = d
    if (data == null) Box(Modifier.fillMaxSize()) else content(data)
}

/** Colonna a tutto schermo sotto la barra di stato. */
@Composable
fun ScreenColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding(), content = content)
}
