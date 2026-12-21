package it.clubaudiolibro.gymlog.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.clubaudiolibro.gymlog.data.DEFAULT_TIMER_PRESETS
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import it.clubaudiolibro.gymlog.MainViewModel
import it.clubaudiolibro.gymlog.data.ListKind
import it.clubaudiolibro.gymlog.ui.screens.*
import it.clubaudiolibro.gymlog.ui.components.*
import it.clubaudiolibro.gymlog.ui.theme.*

object Routes {
    const val Diario = "diario"
    const val Allenamenti = "allenamenti"
    const val Esercizi = "esercizi"
    const val Statistiche = "statistiche"
    const val Altro = "altro"
    const val Muscoli = "altro/muscoli"
    const val Attrezzi = "altro/attrezzi"
    const val Attivita = "altro/attivita"
    const val Cestino = "altro/cestino"
    const val Backup = "altro/backup"
    const val Peso = "altro/peso"
    const val Impostazioni = "altro/impostazioni"
    const val EsercizioNuovo = "esercizio/nuovo"
    fun esercizio(id: String) = "esercizio/$id"
    fun allenamento(id: String) = "allenamento/$id"
    fun gruppo(id: String) = "gruppo/$id"
    fun esegui(id: String) = "esegui/$id"
}

private class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.Diario, "Diario", TkIcons.Calendar),
    Tab(Routes.Allenamenti, "Allenamenti", TkIcons.List),
    Tab(Routes.Esercizi, "Esercizi", TkIcons.Dumbbell),
    Tab(Routes.Statistiche, "Statistiche", TkIcons.Bars),
    Tab(Routes.Altro, "Altro", TkIcons.More),
)

fun NavHostController.goTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
fun AppRoot(vm: MainViewModel) {
    val nav = rememberNavController()
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { snack.showSnackbar(it) } }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val reduce = LocalReduceMotion.current
    val enter: () -> EnterTransition = { if (reduce) EnterTransition.None else fadeIn(tween(160)) }
    val exit: () -> ExitTransition = { if (reduce) ExitTransition.None else fadeOut(tween(100)) }

    // ---- Timer di riposo: raggiungibile da ogni schermata
    val data by vm.data.collectAsStateWithLifecycle()
    val presets = data?.settings?.timerPresets?.takeIf { it.isNotEmpty() } ?: DEFAULT_TIMER_PRESETS
    var timerSheet by remember { mutableStateOf(false) }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val ctx = LocalContext.current
    val actions = remember(presets) {
        TimerActions(
            timer = vm.timer, presets = presets,
            openSheet = { timerSheet = true },
            start = { s ->
                vm.timer.start(s)
                // Il permesso per la notifica si chiede una sola volta, al primo timer.
                if (!vm.prefs.askedNotifications) {
                    vm.prefs.askedNotifications = true
                    if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            },
            add = { vm.timer.add(it) }, stop = { vm.timer.stop() }, savePresets = { vm.saveTimerPresets(it) },
        )
    }
    CompositionLocalProvider(LocalTimerActions provides actions) {
    Scaffold(
        containerColor = Pista.Bg,
        snackbarHost = {
            SnackbarHost(snack) { d ->
                Snackbar(snackbarData = d, containerColor = Pista.Line, contentColor = Pista.Text, shape = TkShape)
            }
        },
        bottomBar = { if (tabs.any { it.route == route }) TkBottomBar(route) { nav.goTab(it) } },
    ) { pad ->
        NavHost(
            nav, startDestination = Routes.Diario, modifier = Modifier.padding(pad).fillMaxSize(),
            enterTransition = { enter() }, exitTransition = { exit() }, popEnterTransition = { enter() }, popExitTransition = { exit() },
        ) {
            composable(Routes.Diario) { DiaryScreen(vm, onOpenBackup = { nav.navigate(Routes.Backup) }, onOpenWeight = { nav.navigate(Routes.Peso) }) }
            composable(Routes.Allenamenti) {
                WorkoutsScreen(vm, onOpenWorkout = { nav.navigate(Routes.allenamento(it)) }, onOpenGroup = { nav.navigate(Routes.gruppo(it)) }, onRun = { nav.navigate(Routes.esegui(it)) })
            }
            composable("allenamento/{id}") { e ->
                WorkoutEditScreen(
                    vm, e.arguments!!.getString("id")!!, onBack = { nav.popBackStack() }, onRun = { nav.navigate(Routes.esegui(it)) },
                    onOpenGroup = { nav.navigate(Routes.gruppo(it)) }, onEditExercise = { nav.navigate(Routes.esercizio(it)) },
                    onOpenWorkout = { nav.navigate(Routes.allenamento(it)) { popUpTo(Routes.Allenamenti) } },
                )
            }
            composable("gruppo/{id}") { e ->
                GroupEditScreen(vm, e.arguments!!.getString("id")!!, onBack = { nav.popBackStack() }, onEditExercise = { nav.navigate(Routes.esercizio(it)) })
            }
            composable(Routes.Esercizi) {
                ExercisesScreen(vm, onOpen = { nav.navigate(Routes.esercizio(it)) }, onNew = { nav.navigate(Routes.EsercizioNuovo) })
            }
            composable(Routes.EsercizioNuovo) { ExerciseEditScreen(vm, null) { nav.popBackStack() } }
            composable("esercizio/{id}") { e -> ExerciseEditScreen(vm, e.arguments?.getString("id")) { nav.popBackStack() } }
            composable("esegui/{id}") { e ->
                RunScreen(
                    vm, e.arguments!!.getString("id")!!, onBack = { nav.popBackStack() },
                    onEditWorkout = { nav.navigate(Routes.allenamento(it)) }, onEditExercise = { nav.navigate(Routes.esercizio(it)) },
                    onFinished = { nav.goTab(Routes.Diario) },
                )
            }
            composable(Routes.Statistiche) { StatsScreen(vm) }
            composable(Routes.Cestino) { TrashScreen(vm) { nav.popBackStack() } }
            composable(Routes.Backup) { BackupScreen(vm) { nav.popBackStack() } }
            composable(Routes.Impostazioni) { SettingsScreen(vm) { nav.popBackStack() } }
            composable(Routes.Peso) { WeightScreen(vm) { nav.popBackStack() } }
            composable(Routes.Altro) { MoreScreen(vm) { nav.navigate(it) } }
            composable(Routes.Muscoli) { ListsScreen(vm, ListKind.Muscles) { nav.popBackStack() } }
            composable(Routes.Attrezzi) { ListsScreen(vm, ListKind.Equipment) { nav.popBackStack() } }
            composable(Routes.Attivita) { ActivitiesScreen(vm) { nav.popBackStack() } }
        }
    }
    if (timerSheet) TimerSheet(onDismiss = { timerSheet = false })
    }
}

/** Barra in basso: 5 voci con icona ed etichetta maiuscola; la voce attiva è lime con una linea lime di 3 dp in alto. */
@Composable
private fun TkBottomBar(route: String?, onSelect: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().background(Pista.Bg)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Pista.Line))
        Row(Modifier.fillMaxWidth().navigationBarsPadding()) {
            for (t in tabs) {
                val active = t.route == route
                Column(
                    Modifier.weight(1f).heightIn(min = 64.dp)
                        .clickable(role = Role.Tab) { onSelect(t.route) }
                        .semantics { selected = active },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.fillMaxWidth().height(3.dp).background(if (active) Pista.Lime else Pista.Bg))
                    Spacer(Modifier.height(9.dp))
                    TkIcon(t.icon, tint = if (active) Pista.Lime else Pista.TextDim, size = 24.dp)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        t.label.caps(), style = Tk.tab, color = if (active) Pista.Lime else Pista.TextDim,
                        maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun Placeholder(title: String) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader(title)
        EmptyState("In arrivo", "Questa schermata arriva nelle prossime tappe.")
    }
}
