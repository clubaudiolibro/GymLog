package it.clubaudiolibro.gymlog.backup

import it.clubaudiolibro.gymlog.data.*
import it.clubaudiolibro.gymlog.domain.unitOf
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class BackupTest {
    private val ts = "2026-12-01T08:00:00Z"

    /** Dati con un po' di tutto: cestino, valori con virgola, caratteri speciali, riscaldamento, impostazioni. */
    private fun sample(): AppData {
        val m = Muscle("m1", "Dorso", 1)
        val e = Equipment("q1", "Cavi", 1)
        val ex1 = Exercise("e1", "Trazioni \"prone\"; è così", "q1", "alta", "Come si esegue\nsu due righe", "https://example.org/v", "Errori", null, ts, ts, "u1")
        val ex2 = Exercise("e2", "Vecchio", null, null, null, null, null, ts, ts, ts)
        val g = ExerciseGroup("g1", "Gambe", null, ts)
        val gi = GroupItem("gi1", "g1", "e1", 10, 4, 8, 22.5, 2, 10, 10.0, ts)
        val w = Workout("w1", "Pull", 1, null, ts)
        val wi1 = WorkoutItem("wi1", "w1", KIND_GROUP, "g1", null, 10, createdAt = ts)
        val wi2 = WorkoutItem("wi2", "w1", KIND_EXERCISE, null, "e2", 20, 3, 12, 35.0, createdAt = ts)
        val a = ActivityType("a1", "Corsa", null, ts)
        val d1 = DiaryEntry("d1", "2026-12-03", "w1", null, "Pull", 5, DIARY_WORKOUT, ts)
        val d2 = DiaryEntry("d2", "2026-12-04", null, "a1", "Corsa", null, DIARY_ACTIVITY, ts)
        val me = Measurement("me1", "2026-12-02", 81.4, ts, ts)
        return AppData(
            muscles = listOf(m), equipment = listOf(e), exercises = listOf(ex1, ex2), exerciseMuscles = listOf(ExerciseMuscle("e1", "m1")),
            groups = listOf(g), groupItems = listOf(gi), workouts = listOf(w), workoutItems = listOf(wi1, wi2), activityTypes = listOf(a),
            diary = listOf(d1, d2), measurements = listOf(me),
            settings = Settings(1, listOf(45, 75, 150), "2026-12-10T10:00:00Z"),
            units = listOf(WeightUnit("u1", "Peso", "PS", 1.0)),
        )
    }

    @Test fun esportaERipristinaSenzaPerdereNulla() {
        val original = sample()
        val text = BackupCodec.encode(original, "1.0.0", Instant.parse("2026-12-20T10:00:00Z"))
        val back = BackupCodec.toAppData(BackupCodec.decode(text).data, original.settings.lastBackupAt)
        assertEquals(original, back)
    }

    @Test fun ilCestinoEIPresetSiConservano() {
        val back = BackupCodec.toAppData(BackupCodec.decode(BackupCodec.encode(sample(), "1.0.0")).data, null)
        assertNotNull(back.exercises.first { it.id == "e2" }.deletedAt)
        assertEquals(listOf(45, 75, 150), back.settings.timerPresets)
    }

    @Test fun ilRipristinoNonCambiaLaDataDelBackupDelTelefono() {
        val text = BackupCodec.encode(sample(), "1.0.0")
        val back = BackupCodec.toAppData(BackupCodec.decode(text).data, "2026-12-18T00:00:00Z")
        assertEquals("2026-12-18T00:00:00Z", back.settings.lastBackupAt)
    }

    @Test fun ilFileHaIntestazioneEConteggi() {
        val f = BackupCodec.decode(BackupCodec.encode(sample(), "1.2.3"))
        assertEquals("gymlog", f.app)
        assertEquals("1.2.3", f.appVersion)
        assertEquals(2, f.counts["exercises"])
        assertEquals(1, f.counts["measurements"])
    }

    @Test fun unFileQualunqueNonVieneAccettato() {
        assertThrows(BackupException::class.java) { BackupCodec.decode("ciao, non sono un backup") }
        assertThrows(BackupException::class.java) { BackupCodec.decode("{\"altro\": 1}") }
    }

    @Test fun unFileTroncatoNonVieneAccettato() {
        val text = BackupCodec.encode(sample(), "1.0.0")
        assertThrows(BackupException::class.java) { BackupCodec.decode(text.take(text.length / 2)) }
    }

    @Test fun unaDataSbagliataNonVieneAccettata() {
        val text = BackupCodec.encode(sample(), "1.0.0").replace("2026-12-03", "non-una-data")
        assertThrows(BackupException::class.java) { BackupCodec.decode(text) }
    }

    @Test fun unBackupDiUnaVersioneFuturaVieneRifiutatoConMessaggio() {
        val text = BackupCodec.encode(sample(), "1.0.0").replace("\"format\": $BACKUP_FORMAT", "\"format\": 99")
        val e = assertThrows(BackupException::class.java) { BackupCodec.decode(text) }
        assertTrue(e.message!!.contains("più recente"))
    }

    @Test fun unBackupPrimaDelleUnitaSiLeggeInKg() {
        val old = """{"app":"gymlog","format":1,"created_at":"$ts","app_version":"1.1.2","schema_version":1,"data":{"exercises":[
            {"id":"e1","name":"Panca","created_at":"$ts","updated_at":"$ts"}]}}"""
        val back = BackupCodec.toAppData(BackupCodec.decode(old).data, null)
        assertEquals(KG, back.unitOf(back.exercises.single()))
        assertEquals(DEFAULT_UNITS, back.units)
    }

    @Test fun unUnitaInesistenteNonVieneAccettata() {
        val text = BackupCodec.encode(sample().copy(units = emptyList()), "1.2.0")
        assertThrows(BackupException::class.java) { BackupCodec.decode(text) }
    }

    @Test fun ilCsvScriveLUnitaDiOgniEsercizio() {
        val csv = CsvExport.build(sample())
        assertTrue(csv.contains(";4;8;22,5;PS;2;10;10;"))
        assertTrue(csv.contains("Pull;Vecchio;Esercizio;3;12;35;kg;"))
    }

    @Test fun ilCsvUsaPuntoEVirgolaVirgolaDecimaleEProtegge() {
        val csv = CsvExport.build(sample().copy(exercises = sample().exercises + Exercise("e3", "=SOMMA(A1)", null, null, null, null, null, null, ts, ts)))
        assertTrue(csv.contains("DIARIO"))
        assertTrue(csv.contains("22,5"))
        assertTrue(csv.contains("\"Trazioni \"\"prone\"\"; è così\""))
        assertTrue(csv.contains("'=SOMMA(A1)"))
    }
}
