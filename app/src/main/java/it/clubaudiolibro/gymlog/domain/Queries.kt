package it.clubaudiolibro.gymlog.domain

import it.clubaudiolibro.gymlog.data.*
import java.time.Instant
import java.time.LocalDate

const val BACKUP_MAX_DAYS = 30
const val WEIGHT_REMIND_DAYS = 15
const val WEIGHT_MIN = 20.0
const val WEIGHT_MAX = 400.0

// ------------------------------------------------------------------ Elenchi

fun AppData.sortedMuscles() = muscles.sortedWith(compareBy<Muscle> { it.sortOrder }.thenComparing({ it.name }, byNameComparator))
fun AppData.sortedEquipment() = equipment.sortedWith(compareBy<Equipment> { it.sortOrder }.thenComparing({ it.name }, byNameComparator))

fun AppData.exercise(id: String?) = exercises.firstOrNull { it.id == id }
fun AppData.group(id: String?) = groups.firstOrNull { it.id == id }
fun AppData.workout(id: String?) = workouts.firstOrNull { it.id == id }
fun AppData.equipmentById(id: String?) = equipment.firstOrNull { it.id == id }

/** Unità del peso di un esercizio (kg se non ne ha una sua). */
fun AppData.unitOf(e: Exercise): WeightUnit = units.firstOrNull { it.id == e.unitId } ?: KG
fun AppData.sortedUnits() = units.sortedWith(compareBy(byNameComparator) { it.symbol })

fun AppData.activeExercises() = exercises.filter { it.deletedAt == null }.sortedWith(compareBy(byNameComparator) { it.name })
fun AppData.activeGroups() = groups.filter { it.deletedAt == null }.sortedWith(compareBy(byNameComparator) { it.name })
fun AppData.activeActivities() = activityTypes.filter { it.deletedAt == null }.sortedWith(compareBy(byNameComparator) { it.name })

/** Allenamenti non nel cestino, nell'ordine della lista (vale anche per il suggerimento di oggi). */
fun AppData.activeWorkouts() = workouts.filter { it.deletedAt == null }.sortedWith(compareBy<Workout> { it.position }.thenBy { it.createdAt })

/** Gruppi muscolari di un esercizio, nell'ordine della lista. */
fun AppData.musclesOf(exerciseId: String): List<Muscle> {
    val ids = exerciseMuscles.filter { it.exerciseId == exerciseId }.map { it.muscleId }.toSet()
    return sortedMuscles().filter { it.id in ids }
}

private fun AppData.isLiveExercise(id: String?): Boolean = exercise(id)?.deletedAt == null && exercise(id) != null

/** Esercizi di un gruppo (solo quelli non nel cestino), in ordine. */
fun AppData.itemsOfGroup(groupId: String) = groupItems
    .filter { it.groupId == groupId && isLiveExercise(it.exerciseId) }
    .sortedWith(compareBy<GroupItem> { it.position }.thenBy { it.createdAt })

/** Elementi di un allenamento, in ordine, senza quelli che puntano a gruppi o esercizi nel cestino. */
fun AppData.itemsOfWorkout(workoutId: String) = workoutItems
    .filter { it.workoutId == workoutId }
    .filter { if (it.kind == KIND_GROUP) group(it.groupId)?.deletedAt == null && group(it.groupId) != null else isLiveExercise(it.exerciseId) }
    .sortedWith(compareBy<WorkoutItem> { it.position }.thenBy { it.createdAt })

/** Quanti esercizi contiene un allenamento (contando quelli dei gruppi). */
fun AppData.exerciseCount(workoutId: String): Int =
    itemsOfWorkout(workoutId).sumOf { if (it.kind == KIND_GROUP) itemsOfGroup(it.groupId!!).size else 1 }

/** Allenamenti (non nel cestino) che usano il gruppo. */
fun AppData.workoutsUsingGroup(groupId: String): List<Workout> {
    val ids = workoutItems.filter { it.groupId == groupId }.map { it.workoutId }.toSet()
    return activeWorkouts().filter { it.id in ids }
}

/** Gruppi e allenamenti (non nel cestino) che contengono l'esercizio. */
fun AppData.usageOfExercise(exerciseId: String): Pair<List<ExerciseGroup>, List<Workout>> {
    val gs = activeGroups().filter { g -> groupItems.any { it.groupId == g.id && it.exerciseId == exerciseId } }
    val ws = activeWorkouts().filter { w -> workoutItems.any { it.workoutId == w.id && it.exerciseId == exerciseId } }
    return gs to ws
}

/** Quanti esercizi (anche nel cestino) usano questa voce di una lista. */
fun AppData.listItemUsage(kind: ListKind, id: String): Int = when (kind) {
    ListKind.Equipment -> exercises.count { it.equipmentId == id }
    ListKind.Muscles -> exerciseMuscles.count { it.muscleId == id }
}

// ------------------------------------------------------------------ Cestino

enum class TrashType { Exercise, Group, Workout, Activity }

data class TrashItem(val type: TrashType, val id: String, val name: String, val deletedAt: String)

/** Elementi nel cestino, dal più recente. */
fun AppData.trashItems(): List<TrashItem> = (
    exercises.mapNotNull { e -> e.deletedAt?.let { TrashItem(TrashType.Exercise, e.id, e.name, it) } } +
        groups.mapNotNull { g -> g.deletedAt?.let { TrashItem(TrashType.Group, g.id, g.name, it) } } +
        workouts.mapNotNull { w -> w.deletedAt?.let { TrashItem(TrashType.Workout, w.id, w.name, it) } } +
        activityTypes.mapNotNull { a -> a.deletedAt?.let { TrashItem(TrashType.Activity, a.id, a.name, it) } }
    ).sortedByDescending { it.deletedAt }

// ------------------------------------------------------------------ Diario

/** Voci del diario, la più recente prima. */
fun AppData.diarySorted() = diary.sortedWith(compareByDescending<DiaryEntry> { it.day }.thenByDescending { it.createdAt })

/** Voci di un giorno, nell'ordine in cui sono state aggiunte. */
fun AppData.diaryOn(day: String) = diary.filter { it.day == day }.sortedBy { it.createdAt }

/** Ultimi n allenamenti completati (le attività non contano). */
fun AppData.lastWorkouts(n: Int = 3) = diarySorted().filter { !it.isActivity }.take(n)

/** Allenamento suggerito: quello che segue l'ultimo completato; `after` è la voce di riferimento (o null). */
data class Suggestion(val workout: Workout, val after: DiaryEntry?)

/**
 * Cosa allenare oggi: l'allenamento che segue, nell'ordine della lista, l'ultimo completato
 * (ciclico: dopo l'ultimo si riparte dal primo). Si guarda l'ultimo completato che è ancora in lista.
 */
fun AppData.suggestedWorkout(): Suggestion? {
    val list = activeWorkouts()
    if (list.isEmpty()) return null
    for (d in diarySorted().filter { !it.isActivity && it.workoutId != null }) {
        val i = list.indexOfFirst { it.id == d.workoutId }
        if (i >= 0) return Suggestion(list[(i + 1) % list.size], d)
    }
    return Suggestion(list.first(), null)
}

// ------------------------------------------------------------------ Statistiche

data class StatsKinds(val workouts: Boolean = true, val activities: Boolean = false)

data class Stats(
    val inMonth: Int,
    val perWeek: Double,
    val last4Weeks: Int,
    val avgStars: Double?,
    val ratedCount: Int,
)

/**
 * Tre numeri sulle voci scelte: sessioni del mese in corso, media a settimana (ultime 4 settimane = 28 giorni),
 * media delle stelline degli ultimi 30 giorni. Le voci con data futura non contano.
 */
fun AppData.computeStats(kinds: StatsKinds, today: LocalDate): Stats {
    val todayIso = today.toString()
    val entries = diary.filter { it.day <= todayIso && if (it.isActivity) kinds.activities else kinds.workouts }
    val month = todayIso.take(7)
    val from28 = today.minusDays(27).toString()
    val from30 = today.minusDays(29).toString()
    val rated = entries.filter { it.day >= from30 && it.stars != null }
    val last4w = entries.count { it.day >= from28 }
    return Stats(
        inMonth = entries.count { it.day.startsWith(month) },
        perWeek = last4w / 4.0,
        last4Weeks = last4w,
        avgStars = if (rated.isEmpty()) null else rated.sumOf { it.stars!! }.toDouble() / rated.size,
        ratedCount = rated.size,
    )
}

/** Voci del mese per il riquadro del Diario: (allenamenti, attività). */
fun AppData.monthCounts(today: LocalDate): Pair<Int, Int> {
    val month = today.toString().take(7)
    val inMonth = diary.filter { it.day.startsWith(month) && it.day <= today.toString() }
    return inMonth.count { !it.isActivity } to inMonth.count { it.isActivity }
}

// ------------------------------------------------------------------ Backup

/** Giorni dall'ultimo backup; null = mai fatto. */
fun daysSinceBackup(lastBackupAt: String?, now: Instant): Int? {
    if (lastBackupAt == null) return null
    val millis = now.toEpochMilli() - Instant.parse(lastBackupAt).toEpochMilli()
    return Math.floorDiv(millis, 86_400_000L).toInt()
}

/** Serve l'avviso? Solo se c'è qualcosa da salvare e il backup manca o ha più di 30 giorni. */
fun AppData.backupOverdue(now: Instant): Boolean {
    val hasData = exercises.isNotEmpty() || workouts.isNotEmpty() || diary.isNotEmpty() || measurements.isNotEmpty()
    if (!hasData) return false
    val d = daysSinceBackup(settings.lastBackupAt, now)
    return d == null || d > BACKUP_MAX_DAYS
}

/** «Ultimo backup: 15.11.26 (oggi)». */
fun AppData.backupStatusText(now: Instant): String {
    val t = settings.lastBackupAt ?: return "Nessun backup fatto finora"
    val d = daysSinceBackup(t, now)!!
    val ago = when {
        d <= 0 -> "oggi"
        d == 1 -> "ieri"
        else -> "$d giorni fa"
    }
    return "Ultimo backup: ${Fmt.dateOfInstant(t)} ($ago)"
}

// ------------------------------------------------------------------ Peso corporeo

/** Pesate, la più recente prima. */
fun AppData.measurementsSorted() = measurements.sortedByDescending { it.day }

data class WeightStatus(val lastDay: String?, val days: Int?, val due: Boolean)

/** Promemoria del peso: dopo più di 15 giorni (o se non c'è mai stato un peso). */
fun AppData.weightStatus(today: LocalDate): WeightStatus {
    val last = measurementsSorted().firstOrNull()?.day
    val days = last?.let { java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(it), today).toInt() }
    return WeightStatus(last, days, days == null || days > WEIGHT_REMIND_DAYS)
}

/** Un punto del grafico: la media di una settimana (che comincia di lunedì). */
data class WeekPoint(val mondayIso: String, val average: Double, val count: Int)

fun weeklySeries(measurements: List<Measurement>): List<WeekPoint> =
    measurements.sortedBy { it.day }
        .groupBy { LocalDate.parse(it.day).with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)).toString() }
        .map { (monday, list) -> WeekPoint(monday, list.sumOf { it.weight } / list.size, list.size) }
        .sortedBy { it.mondayIso }
