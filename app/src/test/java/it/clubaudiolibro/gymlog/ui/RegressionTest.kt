package it.clubaudiolibro.gymlog.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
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
import it.clubaudiolibro.gymlog.data.AppData
import it.clubaudiolibro.gymlog.data.ExerciseInput
import it.clubaudiolibro.gymlog.data.KIND_EXERCISE
import it.clubaudiolibro.gymlog.data.Values
import it.clubaudiolibro.gymlog.data.values
import it.clubaudiolibro.gymlog.domain.exercise
import it.clubaudiolibro.gymlog.domain.unitOf
import it.clubaudiolibro.gymlog.ui.screens.ExerciseEditScreen
import it.clubaudiolibro.gymlog.ui.screens.RunScreen
import it.clubaudiolibro.gymlog.ui.screens.UnitForm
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

    @Test fun lUnitaSiCambiaDallaSiglaESiCreaNuova() {
        val repo = app.container.repo
        val vm = MainViewModel(app.container)
        val (ex, workout) = runBlocking {
            repo.ensureSeeded()
            val ex = repo.createExercise(ExerciseInput("Crunch ai cavi"))
            val w = repo.createWorkout("Addominali", 10)
            repo.addWorkoutItem(w, KIND_EXERCISE, ex, 10)
            repo.setWorkoutItemValues(repo.snapshot().workoutItems.first { it.workoutId == w }.id, Values(3, 30, 6.0))
            ex to w
        }
        fun snap() = runBlocking { repo.snapshot() }
        fun unit() = snap().let { d -> d.unitOf(d.exercise(ex)!!) }

        rule.setContent { GymLogTheme { WorkoutEditScreen(vm, workout, {}, {}, {}, {}, {}) } }
        rule.waitUntil(5000) { vm.data.value != null }
        rule.onNodeWithContentDescription("Unità di misura: Chilogrammi. Tocca per cambiare").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("PS").performClick()
        rule.waitUntil(5000) { unit().symbol == "PS" }
        rule.waitUntil(5000) { rule.onAllNodesWithContentDescription("Più 1 PS, Peso").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithContentDescription("Più 1 PS, Peso").performClick()
        rule.waitUntil(5000) { snap().workoutItems.first { it.workoutId == workout }.weight == 7.0 }
    }

    /** Il modulo si prova senza la sua finestra: con un campo di testo in un dialogo Robolectric non arriva mai a riposo. */
    @Test fun unaNuovaUnitaSiCreaSiAssegnaENonSiEliminaSeInUso() {
        val repo = app.container.repo
        val ex = runBlocking { repo.ensureSeeded(); repo.createExercise(ExerciseInput("Lat machine")) }
        var made: Triple<String, String, Double>? = null
        rule.setContent { GymLogTheme { UnitForm(AppData(), null, {}) { n, s, p -> made = Triple(n, s, p) } } }
        val fields = rule.onAllNodes(hasSetTextAction())
        rule.onNodeWithText("CREA").performClick()
        rule.onNodeWithText("Scrivi la sigla.").assertIsDisplayed()
        fields[0].performTextReplacement("ps")
        rule.onNodeWithText("CREA").performClick()
        rule.onNodeWithText("«ps» esiste già.").assertIsDisplayed()
        fields[0].performTextReplacement("LV")
        fields[2].performTextReplacement("0")
        rule.onNodeWithText("CREA").performClick()
        assertEquals(null, made)
        fields[2].performTextReplacement("0,5")
        rule.onNodeWithText("CREA").performClick()
        assertEquals(Triple("LV", "LV", 0.5), made)

        runBlocking {
            repo.createUnitFor(ex, "Livello", "LV", 0.5)
            val d = repo.snapshot()
            val unit = d.unitOf(d.exercise(ex)!!)
            assertEquals("LV", unit.symbol)
            assertEquals(false, repo.deleteUnit(unit.id))
            repo.setExerciseUnit(ex, null)
            assertEquals(true, repo.deleteUnit(unit.id))
        }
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
