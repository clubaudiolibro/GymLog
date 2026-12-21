package it.clubaudiolibro.gymlog.timer

import org.junit.Assert.*
import org.junit.Test

class RestTimerTest {
    private var now = 1_000L
    private val timer = RestTimer { now }

    @Test fun parteEContaIlTempoDallOrarioDiFine() {
        timer.start(90)
        assertTrue(timer.state.value.running)
        assertEquals(90_000L, timer.remainingMs())
        now += 30_000
        assertEquals(60_000L, timer.remainingMs())
    }

    @Test fun piuTrentaAllungaIlTimerInCorso() {
        timer.start(60)
        now += 10_000
        timer.add(30)
        assertEquals(80_000L, timer.remainingMs())
        assertEquals(90_000L, timer.state.value.totalMs)
    }

    @Test fun piuTrentaSenzaTimerLoFaPartire() {
        timer.add(30)
        assertTrue(timer.state.value.running)
        assertEquals(30_000L, timer.remainingMs())
    }

    @Test fun finisceQuandoIlTempoESaduto() {
        timer.start(5)
        now += 4_000
        timer.finishIfDue()
        assertTrue(timer.state.value.running)
        now += 1_000
        timer.finishIfDue()
        assertTrue(timer.state.value.finished)
        assertFalse(timer.state.value.running)
        assertEquals(0L, timer.remainingMs())
    }

    @Test fun fermaAzzeraTutto() {
        timer.start(30)
        timer.stop()
        assertFalse(timer.state.value.running)
        assertEquals(0L, timer.remainingMs())
    }
}
