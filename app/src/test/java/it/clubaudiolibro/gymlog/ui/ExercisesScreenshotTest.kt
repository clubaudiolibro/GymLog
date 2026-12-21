package it.clubaudiolibro.gymlog.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import it.clubaudiolibro.gymlog.GymLogApp
import it.clubaudiolibro.gymlog.MainViewModel
import it.clubaudiolibro.gymlog.data.ExerciseInput
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import it.clubaudiolibro.gymlog.ui.screens.ExercisesScreen
import it.clubaudiolibro.gymlog.ui.theme.GymLogTheme
import it.clubaudiolibro.gymlog.ui.theme.Pista
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h780dp-xxhdpi")
class ExercisesScreenshotTest {
    @get:Rule val rule = createComposeRule()

    @Test fun exercises() {
        val app = ApplicationProvider.getApplicationContext<GymLogApp>()
        val repo = app.container.repo
        runBlocking {
            repo.ensureSeeded()
            val d = repo.snapshot()
            repo.createExercise(ExerciseInput("Panca piana", setOf(d.muscles[0].id, d.muscles[3].id), d.equipment[4].id, "alta"))
            repo.createExercise(ExerciseInput("Trazioni prone", setOf(d.muscles[1].id), d.equipment[8].id, "media"))
            repo.createExercise(ExerciseInput("Curl bilanciere", setOf(d.muscles[3].id), d.equipment[3].id, "bassa"))
        }
        val vm = MainViewModel(app.container)
        rule.setContent { GymLogTheme { Box(Modifier.background(Pista.Bg)) { ExercisesScreen(vm, {}, {}) } } }
        rule.waitUntil(5000) { vm.data.value?.exercises?.size == 3 }
        rule.shot("esercizi")
    }
}
