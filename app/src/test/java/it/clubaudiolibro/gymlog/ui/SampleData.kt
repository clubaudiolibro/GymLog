package it.clubaudiolibro.gymlog.ui

import it.clubaudiolibro.gymlog.data.*
import kotlinx.coroutines.runBlocking

/** Dati di esempio (quelli del disegno di riferimento) per le immagini di prova delle schermate. */
object SampleData {
    class Ids(val pull: String, val gambe: String, val push: String, val groupGambe: String, val exTrazioni: String, val corsa: String)

    fun seed(repo: GymRepository, diaryMonth: String = "2026-12"): Ids = runBlocking {
        repo.ensureSeeded()
        val d = repo.snapshot()
        fun muscle(n: String) = d.muscles.first { it.name == n }.id
        fun equip(n: String) = d.equipment.first { it.name == n }.id
        val cavi = repo.addListItem(ListKind.Equipment, "Cavi", 100)
        val trazioni = repo.createExercise(ExerciseInput("Trazioni prone", setOf(muscle("Dorso")), equip("Sbarra per trazioni"), "alta", "Presa prona, scapole giù e indietro, sali fino al mento.", "https://youtube.com/watch?v=x", "Dondolare con il busto."))
        val rematore = repo.createExercise(ExerciseInput("Rematore manubrio", setOf(muscle("Dorso")), equip("Manubri"), "alta"))
        val pulley = repo.createExercise(ExerciseInput("Pulley basso", setOf(muscle("Dorso")), cavi, "media"))
        val curl = repo.createExercise(ExerciseInput("Curl bilanciere", setOf(muscle("Bicipiti")), equip("Bilanciere EZ"), "media"))
        val squat = repo.createExercise(ExerciseInput("Squat", setOf(muscle("Quadricipiti"), muscle("Glutei")), equip("Bilanciere dritto"), "alta"))
        val affondi = repo.createExercise(ExerciseInput("Affondi", setOf(muscle("Quadricipiti")), equip("Manubri"), "media"))
        val legExt = repo.createExercise(ExerciseInput("Leg extension", setOf(muscle("Quadricipiti")), equip("Leg extension"), "bassa"))
        val calf = repo.createExercise(ExerciseInput("Calf in piedi", setOf(muscle("Polpacci")), equip("Corpo libero"), "bassa"))
        val panca = repo.createExercise(ExerciseInput("Panca piana", setOf(muscle("Petto")), equip("Panca multifunzione"), "alta"))

        val pull = repo.createWorkout("Pull", 10)
        val gambe = repo.createWorkout("Gambe", 20)
        val push = repo.createWorkout("Push", 30)
        val g = repo.createGroup("Gambe")
        var pos = 10
        for (e in listOf(squat, affondi, legExt, calf)) repo.addExerciseToGroup(g, e, pos.also { pos += 10 })
        pos = 10
        for (e in listOf(trazioni, rematore, pulley, curl)) repo.addWorkoutItem(pull, KIND_EXERCISE, e, pos.also { pos += 10 })
        repo.addWorkoutItem(gambe, KIND_GROUP, g, 10)
        repo.addWorkoutItem(push, KIND_EXERCISE, panca, 10)
        val s = repo.snapshot()
        fun wi(ex: String) = s.workoutItems.first { it.exerciseId == ex }.id
        repo.setWorkoutItemValues(wi(trazioni), Values(4, 8, 0.0))
        repo.setWorkoutItemValues(wi(rematore), Values(4, 10, 22.5, 2, 12, 10.0))
        repo.setWorkoutItemValues(wi(pulley), Values(3, 12, 35.0))
        repo.setWorkoutItemValues(wi(curl), Values(3, 10, 25.0))
        s.groupItems.forEachIndexed { i, gi -> repo.setGroupItemValues(gi.id, Values(4, 10 - i, 60.0 - i * 10)) }
        repo.setWorkoutItemValues(wi(panca), Values(5, 5, 80.0))

        val corsa = repo.createActivity("Corsa")
        val workouts = repo.snapshot()
        val pullW = workouts.workouts.first { it.id == pull }
        val gambeW = workouts.workouts.first { it.id == gambe }
        val pushW = workouts.workouts.first { it.id == push }
        val corsaA = workouts.activityTypes.first { it.id == corsa }
        for (day in listOf(1, 3, 5, 8, 10, 12, 15, 17, 19)) {
            val w = when (day) { 19 -> gambeW; 17 -> pullW; else -> when (day % 3) { 0 -> pullW; 1 -> gambeW; else -> pushW } }
            val stars = when (day) { 19 -> 5; 17 -> 3; else -> null }
            repo.addDiaryEntry("$diaryMonth-" + day.toString().padStart(2, '0'), workout = w, stars = stars)
        }
        for (day in listOf(6, 13, 20)) repo.addDiaryEntry("$diaryMonth-" + day.toString().padStart(2, '0'), activity = corsaA)
        Ids(pull, gambe, push, g, trazioni, corsa)
    }
}
