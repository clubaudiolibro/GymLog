package it.clubaudiolibro.gymlog.domain

import it.clubaudiolibro.gymlog.data.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class QueriesTest {
    private val ts = "2026-01-01T00:00:00Z"
    private fun w(id: String, pos: Int, deleted: Boolean = false) = Workout(id, id.uppercase(), pos, if (deleted) ts else null, ts)
    private fun wk(id: String, day: String, workout: String?, stars: Int? = null, created: String = ts) =
        DiaryEntry(id, day, workoutId = workout, name = workout ?: "x", stars = stars, kind = DIARY_WORKOUT, createdAt = created)
    private fun ac(id: String, day: String, stars: Int? = null) =
        DiaryEntry(id, day, activityId = "a", name = "Corsa", stars = stars, kind = DIARY_ACTIVITY, createdAt = ts)

    // ---- Cosa allenare oggi
    @Test fun senzaAllenamentiNessunSuggerimento() {
        assertNull(AppData().suggestedWorkout())
    }

    @Test fun senzaStoricoSiParteDalPrimo() {
        val d = AppData(workouts = listOf(w("b", 2), w("a", 1)))
        assertEquals("a", d.suggestedWorkout()!!.workout.id)
        assertNull(d.suggestedWorkout()!!.after)
    }

    @Test fun seguePerOrdineDopoLUltimoFatto() {
        val d = AppData(workouts = listOf(w("a", 1), w("b", 2), w("c", 3)), diary = listOf(wk("1", "2026-12-01", "a"), wk("2", "2026-12-03", "b")))
        assertEquals("c", d.suggestedWorkout()!!.workout.id)
    }

    @Test fun dopoLUltimoRipartDalPrimo() {
        val d = AppData(workouts = listOf(w("a", 1), w("b", 2)), diary = listOf(wk("1", "2026-12-03", "b")))
        assertEquals("a", d.suggestedWorkout()!!.workout.id)
    }

    @Test fun leAttivitaNonContanoPerIlSuggerimento() {
        val d = AppData(workouts = listOf(w("a", 1), w("b", 2)), diary = listOf(wk("1", "2026-12-01", "a"), ac("2", "2026-12-05")))
        assertEquals("b", d.suggestedWorkout()!!.workout.id)
    }

    @Test fun siSaltaUnAllenamentoNelCestino() {
        val d = AppData(workouts = listOf(w("a", 1), w("b", 2, deleted = true), w("c", 3)), diary = listOf(wk("1", "2026-12-01", "a")))
        assertEquals("c", d.suggestedWorkout()!!.workout.id)
    }

    @Test fun seLUltimoFattoERimossoSiGuardaIlPrecedente() {
        val d = AppData(workouts = listOf(w("a", 1), w("b", 2)), diary = listOf(wk("1", "2026-12-01", "a"), wk("2", "2026-12-03", "gone")))
        assertEquals("b", d.suggestedWorkout()!!.workout.id)
    }

    // ---- Statistiche
    private val today = LocalDate.of(2026, 12, 21)

    @Test fun statisticheContanoSoloLeVociScelte() {
        val d = AppData(diary = listOf(wk("1", "2026-12-20", "a", 4), wk("2", "2026-12-18", "a", 5), ac("3", "2026-12-19", 3)))
        val w = d.computeStats(StatsKinds(workouts = true, activities = false), today)
        assertEquals(2, w.inMonth)
        assertEquals(0.5, w.perWeek, 0.0001)
        assertEquals(4.5, w.avgStars!!, 0.0001)
        val both = d.computeStats(StatsKinds(true, true), today)
        assertEquals(3, both.inMonth)
        assertEquals(4.0, both.avgStars!!, 0.0001)
        val act = d.computeStats(StatsKinds(false, true), today)
        assertEquals(1, act.inMonth)
    }

    @Test fun lePerSettimanaSonoLeUltime4Settimane() {
        // 28 giorni: dal 24 novembre al 21 dicembre compresi
        val d = AppData(diary = listOf(wk("1", "2026-11-24", "a"), wk("2", "2026-11-23", "a"), wk("3", "2026-12-21", "a")))
        val s = d.computeStats(StatsKinds(), today)
        assertEquals(2, s.last4Weeks)
        assertEquals(0.5, s.perWeek, 0.0001)
        assertEquals(1, s.inMonth)
    }

    @Test fun leVociFutureNonContano() {
        val d = AppData(diary = listOf(wk("1", "2026-12-25", "a", 5)))
        val s = d.computeStats(StatsKinds(), today)
        assertEquals(0, s.inMonth)
        assertNull(s.avgStars)
    }

    @Test fun laMediaStelleGuardaSoloGliUltimi30Giorni() {
        val d = AppData(diary = listOf(wk("1", "2026-12-20", "a", 5), wk("2", "2026-11-22", "a", 1), wk("3", "2026-11-21", "a", 1)))
        // 30 giorni = dal 22 novembre: la voce del 21 resta fuori
        val s = d.computeStats(StatsKinds(), today)
        assertEquals(3.0, s.avgStars!!, 0.0001)
        assertEquals(2, s.ratedCount)
    }

    @Test fun nessunaStellinaNessunaMedia() {
        assertNull(AppData(diary = listOf(wk("1", "2026-12-20", "a"))).computeStats(StatsKinds(), today).avgStars)
    }

    // ---- Avviso backup (più di 30 giorni)
    private val now = Instant.parse("2026-12-21T12:00:00Z")
    private val someData = AppData(workouts = listOf(w("a", 1)))

    private fun withBackup(iso: String?) = someData.copy(settings = Settings(lastBackupAt = iso))

    @Test fun backupMaiFattoConDatiAvvisa() { assertTrue(withBackup(null).backupOverdue(now)) }

    @Test fun backupMaiFattoSenzaDatiNonAvvisa() { assertFalse(AppData().backupOverdue(now)) }

    @Test fun backupDi30GiorniNonAvvisa() {
        assertFalse(withBackup("2026-11-21T12:00:00Z").backupOverdue(now))
        assertEquals(30, daysSinceBackup("2026-11-21T12:00:00Z", now))
    }

    @Test fun backupDi31GiorniAvvisa() {
        assertTrue(withBackup("2026-11-20T11:00:00Z").backupOverdue(now))
        assertEquals(31, daysSinceBackup("2026-11-20T11:00:00Z", now))
    }

    @Test fun backupDiOggiNonAvvisa() {
        assertFalse(withBackup("2026-12-21T08:00:00Z").backupOverdue(now))
        assertTrue(withBackup("2026-12-21T08:00:00Z").backupStatusText(now).endsWith("(oggi)"))
    }

    // ---- Promemoria peso (più di 15 giorni)
    private fun m(day: String) = Measurement("m$day", day, 80.0, ts, ts)

    @Test fun nessunPesoPromemoria() {
        val s = AppData().weightStatus(today)
        assertTrue(s.due); assertNull(s.days)
    }

    @Test fun pesoDi15GiorniFaNonAvvisa() {
        val s = AppData(measurements = listOf(m("2026-12-06"))).weightStatus(today)
        assertEquals(15, s.days); assertFalse(s.due)
    }

    @Test fun pesoDi16GiorniFaAvvisa() {
        val s = AppData(measurements = listOf(m("2026-12-05"))).weightStatus(today)
        assertEquals(16, s.days); assertTrue(s.due)
    }

    @Test fun contaLaPesataPiuRecente() {
        val s = AppData(measurements = listOf(m("2026-10-01"), m("2026-12-20"))).weightStatus(today)
        assertEquals(1, s.days); assertFalse(s.due)
    }
}
