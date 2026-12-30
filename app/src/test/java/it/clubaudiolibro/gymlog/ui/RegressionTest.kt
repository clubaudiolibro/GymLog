package it.clubaudiolibro.gymlog.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import it.clubaudiolibro.gymlog.GymLogApp
import it.clubaudiolibro.gymlog.MainViewModel
import it.clubaudiolibro.gymlog.data.ExerciseInput
import it.clubaudiolibro.gymlog.data.KIND_EXERCISE
import it.clubaudiolibro.gymlog.data.Values
import it.clubaudiolibro.gymlog.data.values
import it.clubaudiolibro.gymlog.ui.screens.ExerciseEditScreen
import it.clubaudiolibro.gymlog.ui.screens.RunScreen
import it.clubaudiolibro.gymlog.ui.screens.WorkoutEditScreen
import it.clubaudiolibro.gymlog.ui.screens.rememberToday
import it.clubaudiolibro.gymlog.ui.theme.GymLogTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Difetti corretti nella 1.1.2: non devono tornare. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h780dp-xxhdpi")
class RegressionTest {
    @get:Rule val rule = createComposeRule()

    private val app get() = ApplicationProvider.getApplicationContext<GymLogApp>()

    @Test fun ilPesoCambiatoInAltoNonTornaIndietroCambiandoLeSerie() {
        val repo = app.container.repo
        val vm = MainViewModel(app.container)
        val (workout, item) = runBlocking {
            val ex = repo.createExercise(ExerciseInput("Panca"))
            val w = repo.createWorkout("Push", 10)
            repo.addWorkoutItem(w, KIND_EXERCISE, ex, 10)
            val id = repo.snapshot().workoutItems.first { it.workoutId == w }.id
            repo.setWorkoutItemValues(id, Values(3, 10, 40.0))
            w to id
        }
        fun saved() = runBlocking { repo.snapshot().workoutItems.first { it.id == item }.values() }

        rule.setContent { GymLogTheme { RunScreen(vm, workout, {}, {}, {}, {}) } }
        rule.waitUntil(5000) { vm.data.value != null }
        rule.onNodeWithText("PANCA").performClick()
        rule.onNodeWithContentDescription("Più 2,5 kg, Peso di Panca").performClick()
        rule.waitUntil(5000) { saved().weight == 42.5 }
        rule.onNodeWithContentDescription("Serie").performTextReplacement("5")
        rule.waitUntil(5000) { saved().sets == 5 }
        assertEquals(Values(5, 10, 42.5), saved())
    }

    @Test fun nellAllenamentoIlRiscaldamentoCompareSoloSeGiaSalvato() {
        val repo = app.container.repo
        val vm = MainViewModel(app.container)
        val (workout, item) = runBlocking {
            val w = repo.createWorkout("Push", 10)
            for ((i, n) in listOf("Panca", "Croci").withIndex()) repo.addWorkoutItem(w, KIND_EXERCISE, repo.createExercise(ExerciseInput(n)), i * 10)
            val id = repo.snapshot().workoutItems.filter { it.workoutId == w }.minBy { it.position }.id
            repo.setWorkoutItemValues(id, Values(3, 10, 40.0, 2, 12, 20.0))
            w to id
        }
        fun saved() = runBlocking { repo.snapshot().workoutItems.first { it.id == item }.values() }

        rule.setContent { GymLogTheme { WorkoutEditScreen(vm, workout, {}, {}, {}, {}, {}) } }
        rule.waitUntil(5000) { vm.data.value != null }
        rule.onNodeWithText("CROCI").assertIsDisplayed()
        rule.onNodeWithContentDescription("Aggiungi riscaldamento").assertDoesNotExist()
        rule.onNodeWithContentDescription("Serie riscaldamento").assertIsDisplayed() // uno solo: quello di Panca
        assertEquals(Values(3, 10, 40.0, 2, 12, 20.0), saved())
        rule.onNodeWithContentDescription("Togli il riscaldamento").performClick()
        rule.waitUntil(5000) { saved() == Values(3, 10, 40.0) }
        rule.onNodeWithContentDescription("Serie riscaldamento").assertDoesNotExist()
    }

    @Test fun laSchedaEsercizioConservaIlTestoNonSalvato() {
        val vm = MainViewModel(app.container)
        val tester = StateRestorationTester(rule)
        tester.setContent { GymLogTheme { ExerciseEditScreen(vm, null) {} } }
        rule.waitUntil(5000) { vm.data.value != null }
        rule.waitForIdle()
        rule.onAllNodes(hasSetTextAction())[0].performTextReplacement("Stacco rumeno")
        tester.emulateSavedInstanceStateRestore()
        rule.onNodeWithText("Stacco rumeno").assertIsDisplayed()
    }

    @Test fun oggiSiAggiornaTornandoNellApp() {
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
        var now = LocalDate.of(2026, 12, 21)
        rule.runOnUiThread { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        rule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) { Text(rememberToday { now }.toString()) }
        }
        rule.onNodeWithText("2026-12-21").assertIsDisplayed()
        now = now.plusDays(1)
        rule.runOnUiThread { owner.lifecycle.currentState = Lifecycle.State.CREATED }
        rule.runOnUiThread { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        rule.onNodeWithText("2026-12-22").assertIsDisplayed()
    }
}
