package it.clubaudiolibro.gymlog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import it.clubaudiolibro.gymlog.GymLogApp
import it.clubaudiolibro.gymlog.MainViewModel
import it.clubaudiolibro.gymlog.ui.screens.*
import it.clubaudiolibro.gymlog.ui.components.TimerSheet
import it.clubaudiolibro.gymlog.ui.theme.GymLogTheme
import it.clubaudiolibro.gymlog.ui.theme.Pista
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Prova che le schermate si disegnano e, con SHOT_DIR impostata, ne salva un'immagine
 * (serve a controllare il design senza un telefono).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h780dp-xxhdpi")
class ScreensShotTest {
    @get:Rule val rule = createComposeRule()

    private fun setup(): Pair<MainViewModel, SampleData.Ids> {
        val app = ApplicationProvider.getApplicationContext<GymLogApp>()
        val ids = SampleData.seed(app.container.repo)
        return MainViewModel(app.container) to ids
    }

    private fun show(vm: MainViewModel, content: @androidx.compose.runtime.Composable () -> Unit) {
        rule.setContent { GymLogTheme { Box(Modifier.background(Pista.Bg)) { content() } } }
        rule.waitUntil(5000) { vm.data.value != null }
    }

    @Test fun esercizi() { val (vm, _) = setup(); show(vm) { ExercisesScreen(vm, {}, {}) }; rule.shot("esercizi") }

    @Test fun esercizioScheda() {
        val (vm, ids) = setup()
        show(vm) { ExerciseEditScreen(vm, ids.exTrazioni) {} }
        rule.shot("esercizio-scheda")
    }

    @Test fun allenamenti() { val (vm, _) = setup(); show(vm) { WorkoutsScreen(vm, {}, {}, {}) }; rule.shot("allenamenti") }

    @Test fun allenamentoModifica() {
        val (vm, ids) = setup()
        show(vm) { WorkoutEditScreen(vm, ids.pull, {}, {}, {}, {}, {}) }
        rule.shot("allenamento-modifica")
    }

    @Test fun unitaDiMisura() {
        val (vm, ids) = setup()
        val repo = ApplicationProvider.getApplicationContext<GymLogApp>().container.repo
        kotlinx.coroutines.runBlocking {
            val d = repo.snapshot()
            val pulley = d.exercises.first { it.name == "Pulley basso" }
            repo.setExerciseUnit(pulley.id, "ps")
            repo.setWorkoutItemValues(d.workoutItems.first { it.exerciseId == pulley.id }.id, it.clubaudiolibro.gymlog.data.Values(3, 12, 7.0))
        }
        show(vm) { WorkoutEditScreen(vm, ids.pull, {}, {}, {}, {}, {}) }
        rule.shot("unita-card")
    }

    @Test fun unitaFoglioEModulo() {
        val (vm, _) = setup()
        show(vm) {
            WithData(vm) { d ->
                Column(Modifier.background(Pista.Surface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    UnitChoices(d, d.exercises.first { it.name == "Pulley basso" }.copy(unitId = "ps"), {}, {}, {})
                    UnitForm(d, null, {}) { _, _, _ -> }
                }
            }
        }
        rule.shot("unita-foglio")
    }

    @Test fun allenamentoConGruppo() {
        val (vm, ids) = setup()
        show(vm) { WorkoutEditScreen(vm, ids.gambe, {}, {}, {}, {}, {}) }
        rule.shot("allenamento-gruppo")
    }

    @Test fun gruppo() { val (vm, ids) = setup(); show(vm) { GroupEditScreen(vm, ids.groupGambe, {}, {}) }; rule.shot("gruppo") }

    @Test fun altro() { val (vm, _) = setup(); show(vm) { MoreScreen(vm) {} }; rule.shot("altro") }

    private fun withTimer(vm: MainViewModel, content: @androidx.compose.runtime.Composable () -> Unit): @androidx.compose.runtime.Composable () -> Unit = {
        val a = it.clubaudiolibro.gymlog.ui.components.TimerActions(
            vm.timer, listOf(60, 90, 120), {}, { s -> vm.timer.start(s) }, { s -> vm.timer.add(s) }, { vm.timer.stop() }, {},
        )
        androidx.compose.runtime.CompositionLocalProvider(it.clubaudiolibro.gymlog.ui.components.LocalTimerActions provides a) { content() }
    }

    @Test fun esecuzione() {
        val (vm, ids) = setup()
        vm.timer.start(64)
        show(vm, withTimer(vm) { RunScreen(vm, ids.pull, {}, {}, {}, {}) })
        rule.shot("esecuzione")
    }

    @Test fun timerFoglio() {
        val (vm, _) = setup()
        vm.timer.start(90)
        show(vm, withTimer(vm) { WithData(vm) { _ -> TimerSheet {} } })
        rule.waitForIdle()
        rule.shot("timer-foglio")
    }

    @Test fun diario() { val (vm, _) = setup(); show(vm, withTimer(vm) { DiaryScreen(vm, {}, {}) }); rule.shot("diario") }

    @Test fun statistiche() { val (vm, _) = setup(); show(vm, withTimer(vm) { StatsScreen(vm) }); rule.shot("statistiche") }

    @Test fun peso() {
        val (vm, _) = setup()
        val today = java.time.LocalDate.now()
        for (i in listOf(40, 33, 26, 19, 12, 5, 1)) vm.saveMeasurement(today.minusDays(i.toLong()).toString(), 82.0 - i / 10.0)
        show(vm, withTimer(vm) { WeightScreen(vm) {} })
        rule.waitForIdle()
        rule.shot("peso")
    }
}
